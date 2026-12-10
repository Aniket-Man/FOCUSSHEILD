package com.example.core.util

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YouTubeChannelSearchEngineTest {
    private val engine = YouTubeChannelSearchEngine
    private val mathId = "UCYO_jab_esuFRV4b17AJtAw"
    private val wallahId = "UCD16eo98AXl-9T61Xd711kQ"

    @Test fun ranksRealCatalogNamesAndHandlesAndIgnoresDescriptionOnlyText() {
        assertEquals("@KhanAcademy", engine.searchLocalCatalog(" KHAN   academy ").first().handle)
        assertEquals("@3blue1brown", engine.searchLocalCatalog("@3Blue1Brown").first().handle)
        assertEquals("@PhysicsWallah", engine.searchLocalCatalog("physics wallah").first().handle)
        assertEquals("@PW-NEETWallah", engine.searchLocalCatalog("competition wallah").first().handle)
        assertTrue(engine.searchLocalCatalog("neural networks").isEmpty())
    }

    @Test fun phisicsWallahTypoShowsMainChannelThenRelatedOfficialChannelsOffline() {
        assertEquals("Physics Wallah", engine.normalizedNameQuery("phisics wallah"))
        assertEquals("Physics Wallah", engine.normalizedNameQuery("phyiscs wallah"))
        val local = engine.searchLocalCatalog("phisics wallah")
        assertEquals("UCiGyWN6DEbnj2alu7iapuKQ", local.first().channelId)
        assertTrue(local.any { it.channelId == "UCD16eo98AXl-9T61Xd711kQ" })
        assertTrue(local.any { it.channelId == "UCVJU_IChPMOe8RWkdVQjtfQ" })
        assertEquals("wallah physics coaching", engine.normalizedNameQuery("wallah physics coaching"))
        val lookalike = YouTubeChannelSearchResult("UC1234567890123456789012", "Physics Wallah", "@Unofficial")
        val merged = engine.mergeResults("phisics wallah", listOf(lookalike), local)
        assertEquals(local.take(3), merged.take(3))
        assertEquals(lookalike, merged.last())
    }

    @Test fun canonicalizesPastedChannelLinksButNotWatchLinksOrNames() {
        assertEquals("@3blue1brown", engine.manualChannelReference("youtube.com/@3blue1brown/videos?si=foo"))
        assertEquals(mathId, engine.manualChannelReference("https://www.youtube.com/channel/$mathId/videos"))
        assertEquals("@বাংলা", engine.manualChannelReference("https://www.youtube.com/@%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE"))
        assertNull(engine.manualChannelReference("https://www.youtube.com/watch?v=fNk_zzaMoSs"))
        assertNull(engine.manualChannelReference("https://www.youtube.com.evil.example/@3blue1brown"))
        assertNull(engine.manualChannelReference("Khan Academy"))
    }

    @Test fun doesNotInventHandleOrVerificationFromRendererTitle() {
        val html = """
            <script>var ytInitialData = {"contents":{"wrapper":{"rows":[{"channelRenderer":{
              "channelId":"$mathId","title":{"runs":[{"text":"3Blue1Brown"}]},
              "descriptionSnippet":{"runs":[{"text":"A lesson with } in the title"}]},
              "navigationEndpoint":{"browseEndpoint":{"canonicalBaseUrl":"/channel/$mathId"}}
            }}]}}}; </script>
        """.trimIndent()
        val result = engine.parseSearchResults(html).single()
        assertEquals(mathId, result.channelId)
        assertEquals("3Blue1Brown", result.channelName)
        assertEquals("", result.handle)
        assertFalse(result.isVerified)
        assertTrue(engine.parseSearchResults("<p>Service unavailable</p>").isEmpty())
    }

    @Test fun directPageRequiresCanonicalMetadataAndRejectsMismatchedIdentity() {
        val html = """
            <script>window["ytInitialData"] = {"metadata":{"channelMetadataRenderer":{
              "externalId":"$wallahId","title":"Competition Wallah",
              "vanityChannelUrl":"https://www.youtube.com/@PW-NEETWallah"
            }}}; </script>
        """.trimIndent()
        val result = engine.parseChannelPage(html, listOf("@PW-NEETWallah"))!!
        assertEquals(wallahId, result.channelId)
        assertEquals("@PW-NEETWallah", result.handle)
        assertNull(engine.parseChannelPage(html, listOf("@different")))
        assertNull(engine.parseChannelPage(html, listOf("channel", mathId)))
    }

    @Test fun mergesByActualIdentityAndKeepsDifferentChannelsWithTheSameName() {
        val catalog = engine.searchLocalCatalog("3Blue1Brown")
        val live = YouTubeChannelSearchResult(mathId, "3Blue1Brown", "@3blue1brown", isVerified = true)
        val unrelated = YouTubeChannelSearchResult(wallahId, "3Blue1Brown", "@OtherChannel")
        val merged = engine.mergeResults("3Blue1Brown", listOf(live, unrelated), catalog)
        assertEquals(listOf(live, unrelated), merged)
        assertEquals(live, engine.mergeResults("@3blue1brown", listOf(unrelated, live), catalog).first())
    }

    @Test fun rejectsUnsupportedWatchLinksWithoutMakingSuggestions() = runBlocking {
        assertTrue(engine.searchChannels("https://www.youtube.com/watch?v=fNk_zzaMoSs").isEmpty())
    }
}
