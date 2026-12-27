// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.sourcefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {

    @Test fun distinctivePhrasePicksLongestLine() {
        val text = "سطر قصير\nهذه جملة مميزة طويلة بما يكفي للبحث الدقيق عنها\nآخر"
        assertEquals("هذه جملة مميزة طويلة بما يكفي للبحث الدقيق عنها", SearchLogic.distinctivePhrase(text))
    }

    @Test fun exactQueryIsQuoted() {
        val q = SearchLogic.exactQuery("نص مميز للبحث عنه في كل المنصات")
        assertTrue(q.startsWith("\"") && q.endsWith("\""))
    }

    @Test fun platformQueriesAreSiteRestricted() {
        val links = SearchLogic.textSearchLinks("نص مميز للبحث عنه في كل المنصات الاجتماعية")
        // 4 محركات عامة + 8 منصات
        assertEquals(12, links.size)
        assertTrue(links.any { it.query.contains("site:facebook.com") })
        assertTrue(links.any { it.query.contains("site:tiktok.com") })
        assertTrue(links.any { it.query.contains("site:t.me") })
        assertTrue(links.all { it.url.startsWith("https://") })
    }

    @Test fun imageUrlLinksPointToReverseEngines() {
        val links = SearchLogic.imageUrlSearchLinks("https://example.com/pic.jpg")
        assertEquals(3, links.size)
        assertTrue(links[0].url.startsWith("https://lens.google.com/uploadbyurl?url="))
        assertTrue(links[1].url.contains("yandex.com/images/search"))
        assertTrue(links[2].url.contains("bing.com/images/searchbyimage"))
    }

    @Test fun classifyPlatformByDomain() {
        assertEquals("فيسبوك", SearchLogic.classifyPlatform("https://www.facebook.com/post/1"))
        assertEquals("تيك توك", SearchLogic.classifyPlatform("https://www.tiktok.com/@7_upu/video/1"))
        assertEquals("إنستغرام", SearchLogic.classifyPlatform("https://instagram.com/p/abc"))
        assertEquals("ثريدز", SearchLogic.classifyPlatform("https://www.threads.net/@x/post/1"))
        assertEquals("إكس", SearchLogic.classifyPlatform("https://x.com/user/status/1"))
        assertEquals("يوتيوب", SearchLogic.classifyPlatform("https://youtu.be/abc"))
        assertEquals("تلجرام", SearchLogic.classifyPlatform("https://t.me/channel/1"))
        assertEquals("موقع ويب", SearchLogic.classifyPlatform("https://example.com/page"))
    }

    @Test fun sha256KnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            SearchLogic.sha256Hex("abc")
        )
        assertEquals(64, SearchLogic.sha256Hex(byteArrayOf(1, 2, 3)).length)
    }

    @Test fun reportContainsRightsAndHonesty() {
        val report = SearchLogic.buildReport(
            "نص", "ملخص", "abc123",
            SearchLogic.textSearchLinks("نص مميز للبحث عنه في كل المنصات"),
            "2026-12-27 11:00"
        )
        assertTrue(report.contains("وقاص عباس جاويش"))
        assertTrue(report.contains("غير المفهرسة"))
        assertTrue(report.contains("abc123"))
    }
}
