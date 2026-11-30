package com.example.feature.notificationblocker.engine

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.core.accessibility.ProtectionPolicy
import com.example.data.local.entity.BlockedEventSource
import com.example.data.local.entity.BlockedEventType
import com.example.data.preferences.FocusPreferencesRepository
import com.example.data.repository.BlockedAttemptRepository
import com.example.feature.blocker.FocusBlockerManager
import com.example.feature.notificationblocker.domain.NotificationBlockMode
import com.example.feature.notificationblocker.domain.SilencedNotificationRecord
import com.example.feature.session.domain.SessionState
import com.example.feature.session.engine.FocusSessionManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Intelligent Real-time Notification Blocker Engine for FocusShield.
 * 
 * Capabilities:
 * - Session-Only Mode: Silences distracting notifications during active Focus Sessions, while allowing normal notifications when outside sessions.
 * - Always-Silent Mode: Permanently silences selected apps (24/7).
 * - Smart Session Sync: Automatically silences notifications for any app blocked in the current Focus Session or App Limit.
 * - Notification Vault: Intercepts and logs notification metadata (Title, Text, Timestamp, App Name) so user never permanently loses important context.
 * - Strict Safety & Whitelist: Never blocks incoming phone calls, dialer, alarms, emergency broadcasts, or FocusShield critical alerts.
 */
class NotificationBlockerEngine private constructor(
    private val appContext: Context,
    private val preferencesRepository: FocusPreferencesRepository,
    private val blockedAttemptRepository: BlockedAttemptRepository,
    private val sessionManager: FocusSessionManager = FocusSessionManager.instance
) {
    private val tag = "NotifBlockerEngine"
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Fast in-memory caches
    private val selectedPackages = ConcurrentHashMap.newKeySet<String>()
    private val alwaysBlockedPackages = ConcurrentHashMap.newKeySet<String>()
    private val silencedVaultItems = CopyOnWriteArrayList<SilencedNotificationRecord>()

    private val _silencedVaultFlow = MutableStateFlow<List<SilencedNotificationRecord>>(emptyList())
    val silencedVaultFlow: StateFlow<List<SilencedNotificationRecord>> = _silencedVaultFlow.asStateFlow()

    private val _isMasterEnabled = MutableStateFlow(false)
    val isMasterEnabled: StateFlow<Boolean> = _isMasterEnabled.asStateFlow()

    private val _blockMode = MutableStateFlow(NotificationBlockMode.SESSION_ONLY)
    val blockMode: StateFlow<NotificationBlockMode> = _blockMode.asStateFlow()

    private val _selectedPackagesFlow = MutableStateFlow<Set<String>>(emptySet())
    val selectedPackagesFlow: StateFlow<Set<String>> = _selectedPackagesFlow.asStateFlow()

    private val _alwaysBlockedPackagesFlow = MutableStateFlow<Set<String>>(emptySet())
    val alwaysBlockedPackagesFlow: StateFlow<Set<String>> = _alwaysBlockedPackagesFlow.asStateFlow()

    private val _silencedCountToday = MutableStateFlow(0)
    val silencedCountToday: StateFlow<Int> = _silencedCountToday.asStateFlow()

    private val _isSessionActive = MutableStateFlow(false)
    val isSessionActive: StateFlow<Boolean> = _isSessionActive.asStateFlow()

    /**
     * Completes once the caches below hold real preference values.
     *
     * Until the first DataStore emission arrives, `_isMasterEnabled` is `false` and both package
     * sets are empty, so every notification arriving in that window was judged against defaults and
     * let through — a silent leak on every cold start, exactly when a burst of queued notifications
     * is most likely (issue #30). Notifications are now held until this deferred completes instead
     * of being decided on empty caches.
     */
    private val cachesPrimed = CompletableDeferred<Unit>()

    init {
        loadVaultFromPrefs()

        // Observe preferences and sync fast cache
        engineScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                _isMasterEnabled.value = prefs.isBlockNotificationsEnabled
                _blockMode.value = try {
                    NotificationBlockMode.valueOf(prefs.notificationBlockMode)
                } catch (e: Exception) {
                    NotificationBlockMode.SESSION_ONLY
                }

                selectedPackages.clear()
                selectedPackages.addAll(prefs.blockedNotificationPackages)
                _selectedPackagesFlow.value = prefs.blockedNotificationPackages

                alwaysBlockedPackages.clear()
                alwaysBlockedPackages.addAll(prefs.alwaysBlockedNotificationPackages)
                _alwaysBlockedPackagesFlow.value = prefs.alwaysBlockedNotificationPackages

                cachesPrimed.complete(Unit)
            }
        }

        // Today's silenced count is derived from the event rows, not from a running counter, so it
        // resets at midnight on its own and is reconstructed correctly after a cloud restore.
        engineScope.launch {
            blockedAttemptRepository.getTodayEventCountFlow(BlockedEventType.NOTIFICATION_SILENCED)
                .collectLatest { _silencedCountToday.value = it }
        }

        // Observe session active state
        engineScope.launch {
            sessionManager.sessionState.collectLatest { state ->
                val active = (state == SessionState.RUNNING || state == SessionState.PAUSED)
                _isSessionActive.value = active
            }
        }
    }

    /**
     * Suspends until the preference caches hold real values, so a notification arriving during the
     * cold-start window is judged against the user's actual configuration rather than against the
     * empty defaults.
     *
     * Bounded: if DataStore is unreadable the wait gives up after [CACHE_PRIME_TIMEOUT_MILLIS] and
     * the decision falls back to the (permissive) current cache state — a delayed notification is
     * acceptable, a permanently stalled listener is not.
     */
    private suspend fun awaitCachesPrimed() {
        if (cachesPrimed.isCompleted) return
        val primed = withTimeoutOrNull(CACHE_PRIME_TIMEOUT_MILLIS) { cachesPrimed.await() } != null
        if (!primed) {
            Log.w(tag, "Preference caches were not primed within ${CACHE_PRIME_TIMEOUT_MILLIS}ms")
        }
    }

    /**
     * Determines whether an incoming notification should be intercepted and cancelled.
     *
     * The rule set itself lives in [NotificationBlockDecision]; this function only resolves the
     * inputs. Note in particular that the 24/7 list is evaluated *before* the master toggle, so
     * turning "Block notifications" off no longer silently un-silences permanently muted apps.
     */
    fun shouldBlockNotification(packageName: String): Boolean {
        val currentSession = sessionManager.activeSession.value
        return NotificationBlockDecision.shouldBlock(
            NotificationBlockDecision.Inputs(
                isProtected = isProtectedPackage(packageName),
                isAlwaysSilenced = alwaysBlockedPackages.contains(packageName),
                masterEnabled = _isMasterEnabled.value,
                sessionRequestsBlocking = currentSession?.blockNotifications == true,
                sessionActive = _isSessionActive.value,
                mode = _blockMode.value,
                isExplicitlySelected = selectedPackages.contains(packageName),
                isBlockedInActiveSession = isPackageBlockedInActiveSession(packageName)
            )
        )
    }

    /**
     * Intercepts, cancels, and safely vaults an incoming notification.
     */
    suspend fun processIncomingNotification(
        sbn: StatusBarNotification,
        cancelAction: () -> Unit
    ): Boolean {
        val rawPkg = sbn.packageName ?: return false
        awaitCachesPrimed()
        if (!shouldBlockNotification(rawPkg)) {
            return false
        }

        try {
            // Cancel notification immediately from status bar
            cancelAction()

            val extras = sbn.notification?.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
                ?: "Notification"
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
                ?: ""

            val conversationTitle = extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            val senderPerson = extras?.getCharSequence("android.messagingUser")?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()

            val appName = getAppName(rawPkg)

            // For messaging apps like WhatsApp, Telegram, Signal, Messages: title is usually sender name or group name
            val senderName = when {
                !conversationTitle.isNullOrBlank() -> conversationTitle
                !senderPerson.isNullOrBlank() -> senderPerson
                rawPkg.contains("whatsapp", ignoreCase = true) -> title.ifBlank { "WhatsApp Contact" }
                rawPkg.contains("telegram", ignoreCase = true) -> title.ifBlank { "Telegram Contact" }
                rawPkg.contains("messaging", ignoreCase = true) || rawPkg.contains("mms", ignoreCase = true) -> title.ifBlank { "Sender" }
                rawPkg.contains("instagram", ignoreCase = true) -> title.ifBlank { "Instagram Direct" }
                else -> if (title.isNotBlank() && title != appName) title else null
            }

            val sessionActive = _isSessionActive.value
            val currentSession = sessionManager.activeSession.value

            val record = SilencedNotificationRecord(
                id = UUID.randomUUID().toString(),
                packageName = rawPkg,
                appName = appName,
                title = title,
                text = text,
                senderName = senderName,
                timestamp = System.currentTimeMillis(),
                wasDuringSession = sessionActive,
                sessionId = currentSession?.id
            )

            // Add to vault (capped at 150 items) and persist
            silencedVaultItems.add(0, record)
            if (silencedVaultItems.size > 150) {
                silencedVaultItems.removeAt(silencedVaultItems.size - 1)
            }
            _silencedVaultFlow.value = silencedVaultItems.toList()
            engineScope.launch { persistVaultToPrefs() }

            // Update stats. The counter is only a local cache for the "today" chip; the durable
            // record is the NOTIFICATION_SILENCED event, which is what syncs and what a restore
            // rebuilds the figure from. Only the fact of silencing is recorded — never the title,
            // text or sender of the notification itself.
            engineScope.launch {
                preferencesRepository.incrementBlockedNotificationsCount()
                try {
                    blockedAttemptRepository.recordAttempt(
                        packageName = rawPkg,
                        appName = appName,
                        eventType = BlockedEventType.NOTIFICATION_SILENCED,
                        source = BlockedEventSource.NOTIFICATION_ENGINE,
                        sessionId = currentSession?.id
                    )
                } catch (e: Exception) {
                    Log.w(tag, "Failed to record blocked attempt: ${e.message}")
                }
            }

            Log.i(tag, "Silenced notification from $appName ($rawPkg): '$title' -> '$text'")
            return true
        } catch (e: Exception) {
            Log.e(tag, "Error intercepting notification: ${e.message}", e)
            return false
        }
    }

    /**
     * Checks if an app is protected from notification blocking.
     */
    private fun isProtectedPackage(pkg: String): Boolean {
        if (pkg.isBlank()) return true
        if (pkg == appContext.packageName ||
            pkg.startsWith("com.example") ||
            pkg.startsWith("com.aistudio.focusshield")
        ) {
            return true
        }
        if (pkg == "android" || pkg == "com.android.systemui") {
            return true
        }
        if (ProtectionPolicy.SAFE_SYSTEM_PACKAGES.contains(pkg)) {
            return true
        }
        // Telecom / Dialers / Emergency alerts (avoid loose substring matches like "phone" matching third-party apps)
        if (pkg == "com.android.phone" ||
            pkg == "com.android.server.telecom" ||
            pkg == "com.android.dialer" ||
            pkg == "com.google.android.dialer" ||
            pkg == "com.samsung.android.dialer" ||
            pkg == "com.android.cellbroadcastreceiver" ||
            pkg == "com.google.android.cellbroadcastreceiver" ||
            pkg.contains("emergency", ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    /**
     * Checks if the package is in the active Focus Session's blocked apps list.
     */
    private fun isPackageBlockedInActiveSession(pkg: String): Boolean {
        return try {
            val protectionState = FocusBlockerManager.instance.getCurrentProtectionState()
            protectionState.isSessionActive && protectionState.blockedPackages.contains(pkg)
        } catch (e: Exception) {
            false
        }
    }

    private fun getAppName(packageName: String): String {
        return try {
            val pm = appContext.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    // Public Management API for UI & ViewModels

    fun setMasterEnabled(enabled: Boolean) {
        engineScope.launch {
            preferencesRepository.updateBlockNotifications(enabled)
        }
    }

    fun setBlockMode(mode: NotificationBlockMode) {
        engineScope.launch {
            preferencesRepository.updateNotificationBlockMode(mode.name)
        }
    }

    fun toggleApp(packageName: String, blocked: Boolean) {
        engineScope.launch {
            preferencesRepository.toggleBlockedNotificationPackage(packageName, blocked)
        }
    }

    fun toggleAlwaysSilent(packageName: String, alwaysSilent: Boolean) {
        engineScope.launch {
            preferencesRepository.toggleAlwaysBlockedNotificationPackage(packageName, alwaysSilent)
        }
    }

    fun setBlockedPackages(packages: Set<String>) {
        engineScope.launch {
            preferencesRepository.updateBlockedNotificationPackages(packages)
        }
    }

    fun setAlwaysBlockedPackages(packages: Set<String>) {
        engineScope.launch {
            preferencesRepository.updateAlwaysBlockedNotificationPackages(packages)
        }
    }

    /**
     * Clears the in-memory vault of silenced notification *contents* (title / text / sender).
     *
     * This deliberately no longer resets the "silenced today" figure: that figure counts events
     * that really happened and now comes from the event rows, which are the durable record. A
     * privacy clear of message contents does not make the silencing not have occurred.
     */
    fun clearVault() {
        silencedVaultItems.clear()
        _silencedVaultFlow.value = emptyList()
        engineScope.launch { persistVaultToPrefs() }
    }

    fun deleteVaultItem(id: String) {
        silencedVaultItems.removeAll { it.id == id }
        _silencedVaultFlow.value = silencedVaultItems.toList()
        engineScope.launch { persistVaultToPrefs() }
    }

    /**
     * Simulates a test silenced notification to verify engine and vault UI.
     */
    fun simulateTestNotification(
        packageName: String = "com.whatsapp",
        appName: String = "WhatsApp",
        senderName: String = "Alex Rivera",
        messageText: String = "Hey, let's review the chapter notes together when you finish your study session!"
    ) {
        val record = SilencedNotificationRecord(
            id = UUID.randomUUID().toString(),
            packageName = packageName,
            appName = appName,
            title = senderName,
            text = messageText,
            senderName = senderName,
            timestamp = System.currentTimeMillis(),
            wasDuringSession = _isSessionActive.value,
            sessionId = sessionManager.activeSession.value?.id
        )
        silencedVaultItems.add(0, record)
        if (silencedVaultItems.size > 150) {
            silencedVaultItems.removeAt(silencedVaultItems.size - 1)
        }
        _silencedVaultFlow.value = silencedVaultItems.toList()
        engineScope.launch {
            persistVaultToPrefs()
            preferencesRepository.incrementBlockedNotificationsCount()
        }
    }

    private fun loadVaultFromPrefs() {
        try {
            val raw = appContext.getSharedPreferences(VAULT_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(VAULT_PREFS_KEY, null) ?: return
            val arr = JSONArray(raw)
            val loaded = mutableListOf<SilencedNotificationRecord>()
            for (i in 0 until minOf(arr.length(), 150)) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val pkg = obj.optString("packageName").takeIf { it.isNotBlank() } ?: continue
                loaded.add(
                    SilencedNotificationRecord(
                        id = id,
                        packageName = pkg,
                        appName = obj.optString("appName", pkg),
                        title = obj.optString("title", ""),
                        text = obj.optString("text", ""),
                        senderName = obj.optString("senderName").takeIf { it.isNotBlank() },
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        wasDuringSession = obj.optBoolean("wasDuringSession", false),
                        sessionId = obj.optString("sessionId").takeIf { it.isNotBlank() }
                    )
                )
            }
            silencedVaultItems.clear()
            silencedVaultItems.addAll(loaded)
            _silencedVaultFlow.value = silencedVaultItems.toList()
        } catch (e: Exception) {
            Log.w(tag, "Failed to load notification vault: ${e.message}")
        }
    }

    private fun persistVaultToPrefs() {
        try {
            val arr = JSONArray()
            silencedVaultItems.take(150).forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("packageName", r.packageName)
                        put("appName", r.appName)
                        put("title", r.title)
                        put("text", r.text)
                        put("senderName", r.senderName ?: "")
                        put("timestamp", r.timestamp)
                        put("wasDuringSession", r.wasDuringSession)
                        put("sessionId", r.sessionId ?: "")
                    }
                )
            }
            appContext.getSharedPreferences(VAULT_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(VAULT_PREFS_KEY, arr.toString())
                .apply()
        } catch (e: Exception) {
            Log.w(tag, "Failed to persist notification vault: ${e.message}")
        }
    }

    companion object {

        private const val VAULT_PREFS_NAME = "notification_blocker_vault_prefs"
        private const val VAULT_PREFS_KEY = "silenced_vault_json"

        /** Upper bound on how long an incoming notification waits for the caches to be primed. */
        private const val CACHE_PRIME_TIMEOUT_MILLIS = 2_000L

        @Volatile
        private var INSTANCE: NotificationBlockerEngine? = null

        val instance: NotificationBlockerEngine
            get() = INSTANCE ?: throw IllegalStateException("NotificationBlockerEngine is not initialized!")

        fun initialize(
            appContext: Context,
            preferencesRepository: FocusPreferencesRepository,
            blockedAttemptRepository: BlockedAttemptRepository,
            sessionManager: FocusSessionManager = FocusSessionManager.instance
        ): NotificationBlockerEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: NotificationBlockerEngine(
                    appContext = appContext.applicationContext,
                    preferencesRepository = preferencesRepository,
                    blockedAttemptRepository = blockedAttemptRepository,
                    sessionManager = sessionManager
                ).also { INSTANCE = it }
            }
        }
    }
}
