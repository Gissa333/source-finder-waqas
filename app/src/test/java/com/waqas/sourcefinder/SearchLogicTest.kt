// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.sourcefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {

    @Test fun distinctivePhrasePicksLongestLine() {
        val text = "سطر قصير\nهذه جملة مميزة طويلة بما يكفي للبحث الدقيق عنها\nآخر"
        assertEquals("هذه جملة مميزة طويلة بما يكفي للبحث الدقيق عنها", SearchLogic.distinctivePhrase(text))
    }

    @Test fun inAppQueriesCoverPlatforms() {
        val qs = SearchLogic.inAppQueries("نص مميز للبحث عنه في كل المنصات الاجتماعية")
        assertEquals(10, qs.size)
        assertTrue(qs.any { it.contains("site:facebook.com") })
        assertTrue(qs.any { it.contains("site:tiktok.com") })
        assertTrue(qs.any { it.contains("site:t.me") })
    }

    @Test fun parseBingDecodesRealUrls() {
        // u=a1 + base64url لـ https://www.tiktok.com/@7_upu/video/123
        val html = """
            <ol><li class="b_algo" data-id iid=SERP.1>
            <h2><a href="https://www.bing.com/ck/a?!&amp;&amp;p=xyz&amp;u=a1aHR0cHM6Ly93d3cudGlrdG9rLmNvbS9AN191cHUvdmlkZW8vMTIz&amp;ntb=1">كيف صنع الحديد | TikTok</a></h2>
            <div><p>Jan 2, 2026 · شرح كيف صنع الحديد من الخام</p></div></li>
            <li class="b_algo"><h2><a href="https://www.bing.com/ck/a?u=a1aHR0cHM6Ly93d3cuZmFjZWJvb2suY29tL3dhcWFzL3Bvc3RzLzQ1Ng">وقاص عباس جاويش</a></h2>
            <p>منشور عن كيف صنع الحديد</p></li></ol>
        """.trimIndent()
        val items = SearchLogic.parseBingResults(html)
        assertEquals(2, items.size)
        assertEquals("https://www.tiktok.com/@7_upu/video/123", items[0].url)
        assertEquals("تيك توك", items[0].platform)
        assertEquals("@7_upu", items[0].account)
        assertEquals("Jan 2, 2026", items[0].date)
        assertEquals("فيسبوك", items[1].platform)
        assertEquals("waqas", items[1].account)
    }

    @Test fun parseDuckResults() {
        val html = """
            <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.youtube.com%2F%40WaqasTech%2Fvideos&amp;rut=x">Waqas Tech - YouTube</a>
            <a class="result__snippet">كيف صنع الحديد حلقة جديدة</a>
        """.trimIndent()
        val items = SearchLogic.parseDuckResults(html)
        assertEquals(1, items.size)
        assertEquals("https://www.youtube.com/@WaqasTech/videos", items[0].url)
        assertEquals("يوتيوب", items[0].platform)
        assertEquals("@WaqasTech", items[0].account)
    }

    @Test fun extractAccounts() {
        assertEquals("@7_upu", SearchLogic.extractAccount("https://www.tiktok.com/@7_upu/video/1"))
        assertEquals("@4h4xz", SearchLogic.extractAccount("https://www.instagram.com/4h4xz/p/abc"))
        assertEquals("@someone", SearchLogic.extractAccount("https://x.com/someone/status/1"))
        assertEquals("@wqs_arwiqa", SearchLogic.extractAccount("https://t.me/wqs_arwiqa/55"))
        assertEquals("r/arabic", SearchLogic.extractAccount("https://www.reddit.com/r/arabic/comments/1"))
        assertEquals("example.com", SearchLogic.extractAccount("https://www.example.com/page"))
    }

    @Test fun countersAndAccountsGrouped() {
        val items = listOf(
            SearchLogic.ResultItem("أ", "https://www.tiktok.com/@7_upu/video/1"),
            SearchLogic.ResultItem("ب", "https://www.tiktok.com/@7_upu/video/2"),
            SearchLogic.ResultItem("ج", "https://www.facebook.com/waqas/posts/3"),
            SearchLogic.ResultItem("د", "https://example.com/x")
        )
        assertEquals(4, items.size)
        assertEquals(listOf("تيك توك" to 2, "فيسبوك" to 1, "موقع ويب" to 1),
            SearchLogic.countByPlatform(items))
        val accounts = SearchLogic.accountsOf(items)
        assertEquals(3, accounts.size)
        assertEquals("@7_upu", accounts[0].account)
        assertEquals(2, accounts[0].count)
    }

    @Test fun relevanceFiltersJunk() {
        val junk = SearchLogic.ResultItem("HATE Synonyms", "https://example.com/hate", "words")
        assertFalse(SearchLogic.isRelevant(junk, "وقاص عباس جاويش التوم", "\"وقاص عباس جاويش التوم\""))
        val good = SearchLogic.ResultItem("كيف صنع الحديد", "https://www.youtube.com/watch?v=1",
            "حلقة كيف صنع الحديد كاملة")
        assertTrue(SearchLogic.isRelevant(good, "كيف صنع الحديد من حجر أحمر", "\"كيف صنع الحديد من حجر أحمر\""))
    }

    @Test fun dedupeByNormalizedUrl() {
        val items = listOf(
            SearchLogic.ResultItem("أ", "https://www.tiktok.com/@7_upu/video/1?utm=x"),
            SearchLogic.ResultItem("أ2", "http://tiktok.com/@7_upu/video/1")
        )
        assertEquals(1, SearchLogic.dedupeResults(items).size)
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
    }

    @Test fun reportContainsCounterAccountsRights() {
        val items = listOf(
            SearchLogic.ResultItem("كيف صنع الحديد", "https://www.tiktok.com/@7_upu/video/1"),
            SearchLogic.ResultItem("كيف صنع الحديد ٢", "https://www.facebook.com/waqas/posts/2")
        )
        val report = SearchLogic.buildReport("نص", "كيف صنع الحديد", "abc123", items, "2026-12-27 16:40")
        assertTrue(report.contains("عدد مرات النشر المكتشفة علنًا والمفهرسة: 2"))
        assertTrue(report.contains("@7_upu"))
        assertTrue(report.contains("وقاص عباس جاويش"))
        assertTrue(report.contains("غير المفهرسة"))
    }
}
