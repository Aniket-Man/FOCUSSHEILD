package com.example.core.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.Response
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import kotlin.coroutines.resume
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class YouTubeChannelSearchResult(
    val channelId: String,
    val channelName: String,
    val handle: String,
    val avatarUrl: String = "",
    val subscriberCount: String = "",
    val videoCount: String = "",
    val description: String = "",
    val isVerified: Boolean = false,
    val category: String = "Educational"
)

object YouTubeChannelSearchEngine {
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    // Comprehensive curated catalog for instant category browsing and offline fallback
    val CURATED_CATALOG: List<YouTubeChannelSearchResult> = listOf(
        // Featured suggestions matching study mode
        YouTubeChannelSearchResult(
            channelId = "UCD16eo98AXl-9T61Xd711kQ",
            channelName = "Competition Wallah",
            handle = "@PW-NEETWallah",
            avatarUrl = "https://yt3.googleusercontent.com/eo2gV1DUVrRjox9djpfhgrZqJ6Ox79iM_LBFumVkXCRHdlRCFfVDaDVPQInzxd3_T9YYQS-v=s176-c-k-c0x00ffffff-no-rj",
            subscriberCount = "4.83M subscribers",
            description = "Complete preparation for NEET and Medical Entrance by Physics Wallah faculties.",
            isVerified = true,
            category = "JEE / NEET"
        ),
        YouTubeChannelSearchResult(
            channelId = "UCVJU_IChPMOe8RWkdVQjtfQ",
            channelName = "JEE Wallah",
            handle = "@PW-JEEWallah",
            avatarUrl = "https://yt3.googleusercontent.com/0n_bqAL5LETcyA30D3s8LaewaF42U5VKzgQmPxRH_s5gRCjH5Labq-zpFG9Y3tkANYI2F-yXkA=s176-c-k-c0x00ffffff-no-rj",
            subscriberCount = "3.36M subscribers",
            description = "Premier IIT JEE Main & Advanced lectures and problem solving.",
            isVerified = true,
            category = "JEE / NEET"
        ),
        YouTubeChannelSearchResult(
            channelId = "@MagnetBrainsEducation",
            channelName = "Magnet Brains",
            handle = "@MagnetBrainsEducation",
            avatarUrl = "https://yt3.googleusercontent.com/wU9D8106zYT1LX4uw60db8dK9S7kj3oBcdze6Qa-L6NF1rSrwZL72ChhoNYUWxfsTzeE1CvgIA=s176-c-k-c0x00ffffff-no-rj",
            subscriberCount = "14.5M subscribers",
            description = "100% free education from Kindergarten to 12th CBSE, NCERT, Olympiads.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "@ExpHub",
            channelName = "ExpHub - Prashant Kirad",
            handle = "@ExpHub",
            avatarUrl = "https://yt3.googleusercontent.com/LCXnXY0A69U56eqkmKkmdE_shtpyA6lNoxViNklDhVy1JNBf-9H6V1Pf8HokB7_Hd-5mEnqI=s176-c-k-c0x00ffffff-no-rj",
            subscriberCount = "12.2M subscribers",
            description = "Board exam strategy, notes, class 9th, 10th, 11th & 12th guidance.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "UCiGyWN6DEbnj2alu7iapuKQ",
            channelName = "Physics Wallah - Alakh Pandey",
            handle = "@PhysicsWallah",
            avatarUrl = "https://yt3.googleusercontent.com/0yuTL60JmgnwMzixAx9lhwLXlNKHjic3Q2bhiPuOj-b4qtUfoMbORdq0yKGEqix5Zo_DKXww=s176-c-k-c0x00ffffff-no-rj",
            subscriberCount = "14.3M subscribers",
            description = "India's top online education platform for JEE, NEET, and CBSE board exams.",
            isVerified = true,
            category = "JEE / NEET"
        ),
        YouTubeChannelSearchResult(
            channelId = "@UnacademyJEE",
            channelName = "Unacademy JEE",
            handle = "@UnacademyJEE",
            avatarUrl = "https://unavatar.io/youtube/@UnacademyJEE",
            subscriberCount = "2.4M subscribers",
            description = "Comprehensive JEE Main & Advanced lectures and mock tests.",
            isVerified = true,
            category = "JEE / NEET"
        ),
        YouTubeChannelSearchResult(
            channelId = "@VedantuJEE",
            channelName = "Vedantu JEE",
            handle = "@VedantuJEE",
            avatarUrl = "https://unavatar.io/youtube/@VedantuJEE",
            subscriberCount = "1.8M subscribers",
            description = "Live interactive masterclasses for JEE preparations.",
            isVerified = true,
            category = "JEE / NEET"
        ),
        YouTubeChannelSearchResult(
            channelId = "@MohitTyagi",
            channelName = "Mohit Tyagi (Competishun)",
            handle = "@MohitTyagi",
            avatarUrl = "https://unavatar.io/youtube/@MohitTyagi",
            subscriberCount = "1.1M subscribers",
            description = "Complete IIT-JEE Mathematics and Science foundational lectures.",
            isVerified = true,
            category = "JEE / NEET"
        ),
        YouTubeChannelSearchResult(
            channelId = "@MathonGo",
            channelName = "MathonGo",
            handle = "@MathonGo",
            avatarUrl = "https://unavatar.io/youtube/@MathonGo",
            subscriberCount = "750K subscribers",
            description = "JEE Main & Advanced Mathematics question breakdowns and PYQ analysis.",
            isVerified = true,
            category = "JEE / NEET"
        ),

        // Coding & Tech
        YouTubeChannelSearchResult(
            channelId = "@freecodecamp",
            channelName = "freeCodeCamp.org",
            handle = "@freecodecamp",
            avatarUrl = "https://unavatar.io/youtube/@freecodecamp",
            subscriberCount = "9.8M subscribers",
            description = "Full-length developer certification courses in Python, JS, SQL, Web, and AI.",
            isVerified = true,
            category = "Coding"
        ),
        YouTubeChannelSearchResult(
            channelId = "@chaiaurcode",
            channelName = "Chai aur Code",
            handle = "@chaiaurcode",
            avatarUrl = "https://unavatar.io/youtube/@chaiaurcode",
            subscriberCount = "750K subscribers",
            description = "Programming concepts, JavaScript, React, and Backend explained simply in Hindi.",
            isVerified = true,
            category = "Coding"
        ),
        YouTubeChannelSearchResult(
            channelId = "@CodeWithHarry",
            channelName = "CodeWithHarry",
            handle = "@CodeWithHarry",
            avatarUrl = "https://unavatar.io/youtube/@CodeWithHarry",
            subscriberCount = "5.5M subscribers",
            description = "Python, Web Development, DSA, and Android coding tutorials in Hindi.",
            isVerified = true,
            category = "Coding"
        ),
        YouTubeChannelSearchResult(
            channelId = "@ApnaCollegeOfficial",
            channelName = "Apna College",
            handle = "@ApnaCollegeOfficial",
            avatarUrl = "https://unavatar.io/youtube/@ApnaCollegeOfficial",
            subscriberCount = "5.2M subscribers",
            description = "Data Structures & Algorithms, Java, C++, and Full Stack Development.",
            isVerified = true,
            category = "Coding"
        ),
        YouTubeChannelSearchResult(
            channelId = "@TraversyMedia",
            channelName = "Traversy Media",
            handle = "@TraversyMedia",
            avatarUrl = "https://unavatar.io/youtube/@TraversyMedia",
            subscriberCount = "2.2M subscribers",
            description = "Practical web development crash courses, frameworks, and modern tooling.",
            isVerified = true,
            category = "Coding"
        ),
        YouTubeChannelSearchResult(
            channelId = "@Fireship",
            channelName = "Fireship",
            handle = "@Fireship",
            avatarUrl = "https://unavatar.io/youtube/@Fireship",
            subscriberCount = "3.4M subscribers",
            description = "High-intensity code tutorials and modern technology breakdowns.",
            isVerified = true,
            category = "Coding"
        ),
        YouTubeChannelSearchResult(
            channelId = "@ThePrimeTimeagen",
            channelName = "ThePrimeagen",
            handle = "@ThePrimeTimeagen",
            avatarUrl = "https://unavatar.io/youtube/@ThePrimeTimeagen",
            subscriberCount = "600K subscribers",
            description = "Algorithms, software engineering paradigms, and Vim mastery.",
            isVerified = true,
            category = "Coding"
        ),

        // Science & Math
        YouTubeChannelSearchResult(
            channelId = "@3blue1brown",
            channelName = "3Blue1Brown",
            handle = "@3blue1brown",
            avatarUrl = "https://unavatar.io/youtube/@3blue1brown",
            subscriberCount = "6.4M subscribers",
            description = "Visual mathematics, calculus, linear algebra, and neural networks with Grant Sanderson.",
            isVerified = true,
            category = "Math & Science"
        ),
        YouTubeChannelSearchResult(
            channelId = "@veritasium",
            channelName = "Veritasium",
            handle = "@veritasium",
            avatarUrl = "https://unavatar.io/youtube/@veritasium",
            subscriberCount = "16.5M subscribers",
            description = "An element of truth - videos about science, physics, education, and interesting phenomena.",
            isVerified = true,
            category = "Math & Science"
        ),
        YouTubeChannelSearchResult(
            channelId = "@kurzgesagt",
            channelName = "Kurzgesagt – In a Nutshell",
            handle = "@kurzgesagt",
            avatarUrl = "https://unavatar.io/youtube/@kurzgesagt",
            subscriberCount = "22.6M subscribers",
            description = "Beautiful animated scientific explanations of biology, astronomy, physics, and philosophy.",
            isVerified = true,
            category = "Math & Science"
        ),
        YouTubeChannelSearchResult(
            channelId = "@minutephysics",
            channelName = "MinutePhysics",
            handle = "@minutephysics",
            avatarUrl = "https://unavatar.io/youtube/@minutephysics",
            subscriberCount = "5.7M subscribers",
            description = "Simply explained physics and relativity concepts in quick, engaging hand-drawn sketches.",
            isVerified = true,
            category = "Math & Science"
        ),
        YouTubeChannelSearchResult(
            channelId = "@Numberphile",
            channelName = "Numberphile",
            handle = "@Numberphile",
            avatarUrl = "https://unavatar.io/youtube/@Numberphile",
            subscriberCount = "4.5M subscribers",
            description = "Deep dives into fascinating numbers, mathematical puzzles, and conjectures.",
            isVerified = true,
            category = "Math & Science"
        ),
        YouTubeChannelSearchResult(
            channelId = "@SteveMould",
            channelName = "Steve Mould",
            handle = "@SteveMould",
            avatarUrl = "https://unavatar.io/youtube/@SteveMould",
            subscriberCount = "3.2M subscribers",
            description = "Hands-on physics and chemistry experiments demonstrating strange science.",
            isVerified = true,
            category = "Math & Science"
        ),

        // Academics & Universities
        YouTubeChannelSearchResult(
            channelId = "UC4a-Gbdw7vOaccHmFo40b9g",
            channelName = "Khan Academy",
            handle = "@KhanAcademy",
            avatarUrl = "https://yt3.googleusercontent.com/ytc/AIdro_l3GggKOWViCBpDs9APIsK6MHB2Mu-ECo5dUEU-Vay2gg=s176-c-k-c0x00ffffff-no-rj",
            subscriberCount = "8.3M subscribers",
            description = "Free, world-class education for anyone, anywhere: Math, Science, Humanities, SAT.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "@mitocw",
            channelName = "MIT OpenCourseWare",
            handle = "@mitocw",
            avatarUrl = "https://unavatar.io/youtube/@mitocw",
            subscriberCount = "5.3M subscribers",
            description = "Complete undergraduate and graduate lecture series from MIT professors.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "@stanfordonline",
            channelName = "Stanford Online",
            handle = "@stanfordonline",
            avatarUrl = "https://unavatar.io/youtube/@stanfordonline",
            subscriberCount = "1.9M subscribers",
            description = "Full Stanford lectures on Computer Science, AI, and Engineering.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "@crashcourse",
            channelName = "CrashCourse",
            handle = "@crashcourse",
            avatarUrl = "https://unavatar.io/youtube/@crashcourse",
            subscriberCount = "15.4M subscribers",
            description = "High-energy educational courses in World History, Biology, Literature, Psychology, and Economics.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "@TEDEd",
            channelName = "TED-Ed",
            handle = "@TEDEd",
            avatarUrl = "https://unavatar.io/youtube/@TEDEd",
            subscriberCount = "19.5M subscribers",
            description = "Short, animated educational lessons crafted by world-class educators and animators.",
            isVerified = true,
            category = "Academics"
        ),
        YouTubeChannelSearchResult(
            channelId = "@nptelhrd",
            channelName = "NPTEL-NOC IITM",
            handle = "@nptelhrd",
            avatarUrl = "https://unavatar.io/youtube/@nptelhrd",
            subscriberCount = "2.8M subscribers",
            description = "Official national video courses across engineering, sciences, and humanities by IITs & IISc.",
            isVerified = true,
            category = "Academics"
        ),

        // UPSC & Civil Services
        YouTubeChannelSearchResult(
            channelId = "@StudyIQEducation",
            channelName = "StudyIQ Education",
            handle = "@StudyIQEducation",
            avatarUrl = "https://unavatar.io/youtube/@StudyIQEducation",
            subscriberCount = "16.1M subscribers",
            description = "Daily current affairs, international relations, and UPSC Civil Services exam preparation.",
            isVerified = true,
            category = "UPSC & Govt"
        ),
        YouTubeChannelSearchResult(
            channelId = "@DrishtiIASvideos",
            channelName = "Drishti IAS",
            handle = "@DrishtiIASvideos",
            avatarUrl = "https://unavatar.io/youtube/@DrishtiIASvideos",
            subscriberCount = "12.3M subscribers",
            description = "India's premier UPSC CSE preparation institute lectures and editorial analysis.",
            isVerified = true,
            category = "UPSC & Govt"
        ),
        YouTubeChannelSearchResult(
            channelId = "@VisionIAS_UPSC",
            channelName = "Vision IAS",
            handle = "@VisionIAS_UPSC",
            avatarUrl = "https://unavatar.io/youtube/@VisionIAS_UPSC",
            subscriberCount = "2.1M subscribers",
            description = "UPSC prelims and mains strategy, GS paper discussions, and topper talks.",
            isVerified = true,
            category = "UPSC & Govt"
        ),

        // Medical & Biology
        YouTubeChannelSearchResult(
            channelId = "@osmosis",
            channelName = "Osmosis from Elsevier",
            handle = "@osmosis",
            avatarUrl = "https://unavatar.io/youtube/@osmosis",
            subscriberCount = "3.2M subscribers",
            description = "Illustrated medical, pathology, pharmacology, and physiology videos for healthcare students.",
            isVerified = true,
            category = "Medical"
        ),
        YouTubeChannelSearchResult(
            channelId = "@NinjaNerdLectures",
            channelName = "Ninja Nerd",
            handle = "@NinjaNerdLectures",
            avatarUrl = "https://unavatar.io/youtube/@NinjaNerdLectures",
            subscriberCount = "3.1M subscribers",
            description = "In-depth whiteboard medical science and anatomy lectures by Zach Murphy.",
            isVerified = true,
            category = "Medical"
        ),
        YouTubeChannelSearchResult(
            channelId = "@ArmandoHasudungan",
            channelName = "Armando Hasudungan",
            handle = "@ArmandoHasudungan",
            avatarUrl = "https://unavatar.io/youtube/@ArmandoHasudungan",
            subscriberCount = "2.4M subscribers",
            description = "Hand-drawn biological systems, immunology, endocrinology, and cardiology tutorials.",
            isVerified = true,
            category = "Medical"
        ),

        // Productivity & Deep Learning
        YouTubeChannelSearchResult(
            channelId = "@hubermanlab",
            channelName = "Andrew Huberman",
            handle = "@hubermanlab",
            avatarUrl = "https://unavatar.io/youtube/@hubermanlab",
            subscriberCount = "5.9M subscribers",
            description = "Neuroscience protocols, focus, learning, memory, and cognitive performance.",
            isVerified = true,
            category = "Self-Improvement"
        ),
        YouTubeChannelSearchResult(
            channelId = "@aliabdaal",
            channelName = "Ali Abdaal",
            handle = "@aliabdaal",
            avatarUrl = "https://unavatar.io/youtube/@aliabdaal",
            subscriberCount = "5.6M subscribers",
            description = "Evidence-based study techniques, active recall, spaced repetition, and productivity.",
            isVerified = true,
            category = "Self-Improvement"
        )
    )

    @Volatile private var liveSuggestionsCache: List<YouTubeChannelSearchResult>? = null
    private data class CacheEntry(val channels: List<YouTubeChannelSearchResult>, val savedAt: Long)
    private val searchCache = object : LinkedHashMap<String, CacheEntry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?) = size > 32
    }

    private val channelIdPattern = Regex("UC[A-Za-z0-9_-]{22}")
    private val handlePattern = Regex("@[\\p{L}\\p{M}\\p{N}._·-]{2,40}")
    private val legacyPattern = Regex("[\\p{L}\\p{M}\\p{N}._-]{1,100}")
    private val spaces = Regex("\\s+")
    private val dataAssignment = Regex("""(?:\bvar\s+ytInitialData|window\[["']ytInitialData["']])\s*=\s*""")

    // Path segments are reconstructed on youtube.com; a pasted host never controls the network target.
    internal fun channelPath(input: String): List<String>? {
        val value = input.trim()
        if (handlePattern.matches(value)) return listOf(value)
        if (channelIdPattern.matches(value)) return listOf("channel", value)
        val uri = try {
            java.net.URI(if (value.contains("://")) value else "https://$value")
        } catch (_: Exception) { return null }
        if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("https", "http") ||
            uri.host?.lowercase(Locale.ROOT) !in setOf("youtube.com", "www.youtube.com", "m.youtube.com") ||
            uri.rawUserInfo != null
        ) return null
        val path = uri.path.orEmpty().split('/').filter(String::isNotBlank)
        val head = path.firstOrNull() ?: return null
        val id = path.getOrNull(1)
        return when {
            handlePattern.matches(head) -> listOf(head)
            head == "channel" && id != null && channelIdPattern.matches(id) -> listOf(head, id)
            head in setOf("user", "c") && id != null && legacyPattern.matches(id) -> listOf(head, id)
            else -> null
        }
    }

    fun manualChannelReference(input: String): String? {
        val path = channelPath(input) ?: return null
        return when {
            path.size == 1 -> path.first()
            path.first() == "channel" -> path.last()
            else -> baseUrl().apply { path.forEach { addPathSegment(it) } }.build().toString()
        }
    }

    private fun normalized(value: String) = Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).trim().replace(spaces, " ")
    private fun compact(value: String) = normalized(value).filter { it.isLetterOrDigit() }

    private val physicsWallahFamily = mapOf(
        "UCiGyWN6DEbnj2alu7iapuKQ" to 550,
        "UCD16eo98AXl-9T61Xd711kQ" to 540,
        "UCVJU_IChPMOe8RWkdVQjtfQ" to 530
    )

    // At most one adjacent swap, substitution, insertion or omission in a longer word.
    // Avoid fuzzy matches on very short prefixes and never fuzzy-match a channel URL or ID.
    private fun nearWord(input: String, expected: String): Boolean {
        if (input == expected) return true
        if (minOf(input.length, expected.length) < 4 || kotlin.math.abs(input.length - expected.length) > 1)
            return false
        val first = input.zip(expected).indexOfFirst { (a, b) -> a != b }
            .let { if (it < 0) minOf(input.length, expected.length) else it }
        return when {
            input.length == expected.length -> input.drop(first + 1) == expected.drop(first + 1) ||
                (first + 1 < input.length && input[first] == expected[first + 1] &&
                    input[first + 1] == expected[first] && input.drop(first + 2) == expected.drop(first + 2))
            input.length > expected.length -> input.drop(first + 1) == expected.drop(first)
            else -> input.drop(first) == expected.drop(first + 1)
        }
    }

    internal fun normalizedNameQuery(query: String): String {
        val terms = normalized(query).split(" ")
        return if (terms.size == 2 && nearWord(terms[0], "physics") && nearWord(terms[1], "wallah"))
            "Physics Wallah"
        else query.trim()
    }

    private fun score(query: String, result: YouTubeChannelSearchResult): Int {
        val ref = channelPath(query)
        if (ref != null) {
            if (ref.first() == "channel") return if (ref.last() == result.channelId) 600 else 0
            if (ref.first().startsWith("@") && result.handle.equals(ref.first(), true)) return 600
        }
        val canonicalName = normalizedNameQuery(query)
        if (canonicalName == "Physics Wallah") {
            physicsWallahFamily[result.channelId]?.let { return it }
        }
        val rawTerm = normalized(canonicalName).removePrefix("@")
        val term = compact(rawTerm)
        if (term.isBlank()) return 0
        val name = normalized(result.channelName)
        val handle = compact(result.handle)
        if (rawTerm == name) return 500
        if (term == handle && handle.isNotEmpty()) return 490
        if (term == compact(name)) return 480
        if (name.startsWith("$rawTerm ") || handle.startsWith(term)) return 400
        if (name.startsWith(rawTerm)) return 350
        val terms = rawTerm.split(" ")
        if (terms.all { it.isNotBlank() && name.contains(it) }) return 260
        if (handle.contains(term)) return 220
        if (ref == null && terms.all { term -> name.split(" ").any { nearWord(term, it) } }) return 180
        return 0
    }

    fun searchLocalCatalog(query: String): List<YouTubeChannelSearchResult> =
        if (query.isBlank()) CURATED_CATALOG
        else CURATED_CATALOG.map { it to score(query, it) }
            .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }

    private fun cacheKey(query: String): String {
        val ref = channelPath(query) ?: return "query:" + normalized(query)
        return if (ref.first() == "channel") ref.joinToString("/")
            else ref.joinToString("/").lowercase(Locale.ROOT)
    }

    fun cachedOrLocal(query: String): List<YouTubeChannelSearchResult> =
        cached(query) ?: searchLocalCatalog(query)

    private fun cached(query: String): List<YouTubeChannelSearchResult>? = synchronized(searchCache) {
        val key = cacheKey(query)
        val entry = searchCache[key] ?: return@synchronized null
        if (System.nanoTime() - entry.savedAt < TimeUnit.MINUTES.toNanos(10)) entry.channels
        else { searchCache.remove(key); null }
    }

    internal fun mergeResults(
        query: String,
        remote: List<YouTubeChannelSearchResult>,
        local: List<YouTubeChannelSearchResult>
    ): List<YouTubeChannelSearchResult> {
        val ids = mutableSetOf<String>()
        val handles = mutableSetOf<String>()
        return (remote + local).filter { item ->
            val handle = item.handle.lowercase(Locale.ROOT)
            if (item.channelId in ids || (handle.isNotEmpty() && handle in handles)) false
            else {
                ids.add(item.channelId)
                if (handle.isNotEmpty()) handles.add(handle)
                true
            }
        }.sortedByDescending { score(query, it) }.take(20)
    }

    suspend fun fetchSuggestedChannelsFromInternet(): List<YouTubeChannelSearchResult> =
        withContext(Dispatchers.IO) {
            liveSuggestionsCache?.let { return@withContext it }
            val base = CURATED_CATALOG.take(5)
            val pairs = coroutineScope {
                base.map { item -> async { item to fetchChannelByHandle(item.handle) } }.awaitAll()
            }
            val suggestions = pairs.map { (local, live) -> live?.copy(category = local.category) ?: local }
            if (pairs.all { it.second != null }) liveSuggestionsCache = suggestions
            suggestions
        }

    suspend fun fetchChannelByHandle(handle: String): YouTubeChannelSearchResult? =
        channelPath(if (handle.startsWith("@")) handle else "@$handle")?.let { fetchChannelPage(it) }

    private suspend fun fetchChannelPage(ref: List<String>): YouTubeChannelSearchResult? {
        val url = baseUrl().apply { ref.forEach { addPathSegment(it) } }.build()
        val html = fetchHtml(url) ?: return null
        return parseChannelPage(html, ref)
    }

    internal fun parseChannelPage(html: String, ref: List<String>): YouTubeChannelSearchResult? {
        val root = parseInitialData(html) ?: return null
        val metadata = root.optJSONObject("metadata")?.optJSONObject("channelMetadataRenderer") ?: return null
        val id = metadata.optString("externalId").takeIf(channelIdPattern::matches) ?: return null
        if (ref.first() == "channel" && ref.getOrNull(1) != id) return null
        val title = metadata.optString("title").trim().takeIf { it.isNotBlank() } ?: return null
        val handle = metadata.optString("vanityChannelUrl").let(::channelPath)
            ?.firstOrNull()?.takeIf(handlePattern::matches).orEmpty()
        // Do not attach an unconfirmed handle to a redirected or malformed channel page.
        if (ref.first().startsWith("@") && handle.isNotEmpty() && !ref.first().equals(handle, true)) return null
        return YouTubeChannelSearchResult(
            channelId = id, channelName = title, handle = handle,
            avatarUrl = avatar(metadata.optJSONObject("avatar")),
            description = metadata.optString("description").take(260),
            category = "YouTube Search"
        )
    }

    suspend fun searchChannels(query: String, categoryFilter: String = "All"): List<YouTubeChannelSearchResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            fun entriesForCategory(items: List<YouTubeChannelSearchResult>) =
                if (categoryFilter.equals("All", ignoreCase = true)) items
                else items.filter { it.category.equals(categoryFilter, ignoreCase = true) }
            if (trimmed.length < 2) return@withContext entriesForCategory(searchLocalCatalog(trimmed))
            cached(trimmed)?.let { return@withContext entriesForCategory(it) }
            val ref = channelPath(trimmed)
            val remote = if (ref != null) {
                listOfNotNull(fetchChannelPage(ref))
            } else if (trimmed.contains("://") || trimmed.contains("youtube.com/", ignoreCase = true)) {
                // An unsupported pasted URL is not a channel name or a verified match.
                emptyList()
            } else {
                val url = baseUrl().addPathSegment("results")
                    .addQueryParameter("search_query", normalizedNameQuery(trimmed))
                    .addQueryParameter("sp", "EgIQAg==").build()
                fetchHtml(url)?.let(::parseSearchResults).orEmpty()
            }
            val merged = mergeResults(trimmed, remote, searchLocalCatalog(trimmed))
            if (remote.isNotEmpty()) synchronized(searchCache) {
                searchCache[cacheKey(trimmed)] = CacheEntry(merged, System.nanoTime())
            }
            entriesForCategory(merged)
        }

    private fun baseUrl() = HttpUrl.Builder().scheme("https").host("www.youtube.com")

    private suspend fun fetchHtml(url: HttpUrl): String? = suspendCancellableCoroutine { reply ->
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        val call = httpClient.newCall(request)
        reply.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { reply.resume(null) }
            override fun onResponse(call: Call, response: Response) {
                val html = try { response.use { if (it.isSuccessful) it.body?.string() else null } }
                    catch (_: IOException) { null }
                reply.resume(html)
            }
        })
    }

    private fun text(node: JSONObject?): String =
        node?.optString("simpleText").orEmpty().ifBlank {
            val runs = node?.optJSONArray("runs")
            (0 until (runs?.length() ?: 0)).joinToString("") { runs?.optJSONObject(it)?.optString("text").orEmpty() }
        }.trim()

    private fun avatar(node: JSONObject?): String {
        val thumbs = node?.optJSONArray("thumbnails") ?: return ""
        val url = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
        return if (url.startsWith("//")) "https:$url" else url
    }

    internal fun parseSearchResults(html: String): List<YouTubeChannelSearchResult> {
        val root = parseInitialData(html)?.optJSONObject("contents") ?: return emptyList()
        val queue = ArrayDeque<Any>()
        queue.addLast(root)
        val results = mutableListOf<YouTubeChannelSearchResult>()
        var visited = 0
        while (queue.isNotEmpty() && visited++ < 3000 && results.size < 20) {
            when (val item = queue.removeFirst()) {
                is JSONObject -> {
                    val renderer = item.optJSONObject("channelRenderer")
                    if (renderer != null) {
                        parseSearchChannel(renderer)?.let { results.add(it) }
                    } else item.keys().forEach { name ->
                        val child = item.opt(name)
                        if (child is JSONObject || child is JSONArray) queue.addLast(child)
                    }
                }
                is JSONArray -> for (i in 0 until item.length()) {
                    val child = item.opt(i)
                    if (child is JSONObject || child is JSONArray) queue.addLast(child)
                }
            }
        }
        return results.distinctBy { it.channelId }
    }

    private fun parseSearchChannel(item: JSONObject): YouTubeChannelSearchResult? {
        val id = item.optString("channelId").takeIf(channelIdPattern::matches) ?: return null
        val title = text(item.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val endpoint = item.optJSONObject("navigationEndpoint")
        val rawPath = endpoint?.optJSONObject("browseEndpoint")?.optString("canonicalBaseUrl").orEmpty()
            .ifBlank { endpoint?.optJSONObject("commandMetadata")?.optJSONObject("webCommandMetadata")?.optString("url").orEmpty() }
        val parsedPath = channelPath(if (rawPath.startsWith("/")) "https://www.youtube.com$rawPath" else rawPath)
        val subscriberText = text(item.optJSONObject("subscriberCountText"))
        val handle = parsedPath?.firstOrNull()?.takeIf(handlePattern::matches)
            ?: subscriberText.takeIf(handlePattern::matches).orEmpty()
        val count = listOf(subscriberText, text(item.optJSONObject("videoCountText")))
            .firstOrNull { it.contains("subscriber", ignoreCase = true) }.orEmpty()
        val badges = item.optJSONArray("ownerBadges")
        val verified = (0 until (badges?.length() ?: 0)).any {
            badges?.optJSONObject(it)?.optJSONObject("metadataBadgeRenderer")?.optString("style")
                ?.startsWith("BADGE_STYLE_TYPE_VERIFIED") == true
        }
        return YouTubeChannelSearchResult(
            channelId = id, channelName = title, handle = handle,
            avatarUrl = avatar(item.optJSONObject("thumbnail")), subscriberCount = count,
            description = text(item.optJSONObject("descriptionSnippet")),
            isVerified = verified, category = "YouTube Search"
        )
    }

    private fun parseInitialData(html: String): JSONObject? {
        val match = dataAssignment.find(html) ?: return null
        val start = match.range.last + 1
        if (html.getOrNull(start) != '{') return null
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in start until html.length) {
            val ch = html[i]
            if (quoted) {
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') quoted = false
            } else when (ch) {
                '"' -> quoted = true
                '{' -> depth++
                '}' -> if (--depth == 0) {
                    return try { JSONObject(html.substring(start, i + 1)) } catch (_: Exception) { null }
                }
            }
        }
        return null
    }
}
