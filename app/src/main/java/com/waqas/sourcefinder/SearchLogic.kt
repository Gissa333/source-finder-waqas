// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
// المطوّر: وقاص عباس جاويش — wjaweesh@gmail.com — تيك توك @7_upu
package com.waqas.sourcefinder

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64

/** منطق بحث نقي قابل للاختبار: عبارات، تحليل نتائج، تصنيف، حسابات، عدّادات، بصمة. */
object SearchLogic {

    data class Platform(val name: String, val domain: String, val icon: String, val color: String)
    data class SearchLink(val label: String, val query: String, val url: String)
    data class ResultItem(
        val title: String,
        val url: String,
        val snippet: String = "",
        val date: String = "",
        val source: String = ""
    ) {
        val platform: String get() = classifyPlatform(url)
        val account: String get() = extractAccount(url, title)
    }
    data class AccountCount(val account: String, val platform: String, val url: String, val count: Int)

    val platforms = listOf(
        Platform("فيسبوك", "facebook.com", "f", "#1877F2"),
        Platform("تيك توك", "tiktok.com", "♪", "#111111"),
        Platform("إنستغرام", "instagram.com", "◎", "#C13584"),
        Platform("ثريدز", "threads.net", "@", "#333333"),
        Platform("إكس", "x.com", "𝕏", "#000000"),
        Platform("يوتيوب", "youtube.com", "▶", "#FF0000"),
        Platform("تلجرام", "t.me", "✈", "#229ED9"),
        Platform("ريديت", "reddit.com", "⬆", "#FF4500")
    )

    fun platformStyle(name: String): Platform =
        platforms.firstOrNull { it.name == name } ?: Platform(name, "", "🌐", "#4C1D95")

    fun distinctivePhrase(text: String): String {
        val lines = text.lines().map { it.trim() }.filter { it.length >= 12 }
        val candidate = lines.maxByOrNull { it.length } ?: text.trim()
        val cleaned = candidate.replace(Regex("\\s+"), " ").trim()
        if (cleaned.length <= 120) return cleaned
        val cut = cleaned.substring(0, 120)
        val lastSpace = cut.lastIndexOf(' ')
        return if (lastSpace > 60) cut.substring(0, lastSpace).trim() else cut.trim()
    }

    fun exactQuery(text: String): String = "\"${distinctivePhrase(text).replace("\"", "")}\""
    fun looseQuery(text: String): String = distinctivePhrase(text)
    fun platformQuery(text: String, platform: Platform): String =
        "site:${platform.domain} ${exactQuery(text)}"

    /** استعلامات البحث داخل التطبيق: دقيق، واسع، ومقيّد بكل منصة. */
    fun inAppQueries(text: String): List<String> {
        val qs = mutableListOf(exactQuery(text), looseQuery(text))
        for (p in platforms) qs += platformQuery(text, p)
        return qs.distinct()
    }

    fun bingSearchUrl(query: String): String =
        "https://www.bing.com/search?q=" + URLEncoder.encode(query, "UTF-8")
    fun duckHtmlUrl(query: String): String =
        "https://duckduckgo.com/html/?q=" + URLEncoder.encode(query, "UTF-8")
    fun duckLiteUrl(query: String): String =
        "https://lite.duckduckgo.com/lite/?q=" + URLEncoder.encode(query, "UTF-8")
    fun googleUrl(query: String): String =
        "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8")

    fun textSearchLinks(text: String): List<SearchLink> {
        val links = mutableListOf<SearchLink>()
        links += SearchLink("بحث دقيق (Google)", exactQuery(text), googleUrl(exactQuery(text)))
        links += SearchLink("بحث دقيق (Bing)", exactQuery(text), bingSearchUrl(exactQuery(text)))
        for (p in platforms) {
            val q = platformQuery(text, p)
            links += SearchLink("على ${p.name}", q, googleUrl(q))
        }
        return links
    }

    fun imageUrlSearchLinks(imageUrl: String): List<SearchLink> {
        val enc = URLEncoder.encode(imageUrl.trim(), "UTF-8")
        return listOf(
            SearchLink("Google Lens", imageUrl, "https://lens.google.com/uploadbyurl?url=$enc"),
            SearchLink("Yandex Images", imageUrl, "https://yandex.com/images/search?rpt=imageview&url=$enc"),
            SearchLink("Bing Visual Search", imageUrl, "https://www.bing.com/images/searchbyimage/upload?imgurl=$enc")
        )
    }


    fun classifyPlatform(url: String): String {
        val host = hostOf(url)
        return when {
            host.endsWith("facebook.com") || host == "fb.watch" -> "فيسبوك"
            host.endsWith("tiktok.com") -> "تيك توك"
            host.endsWith("instagram.com") -> "إنستغرام"
            host.endsWith("threads.net") || host.endsWith("threads.com") -> "ثريدز"
            host == "x.com" || host.endsWith("twitter.com") -> "إكس"
            host.endsWith("youtube.com") || host == "youtu.be" -> "يوتيوب"
            host == "t.me" || host.endsWith("telegram.me") || host.endsWith("telegram.org") -> "تلجرام"
            host.endsWith("reddit.com") -> "ريديت"
            host.endsWith("pinterest.com") || host.contains("pinterest.") -> "بينترست"
            host.endsWith("snapchat.com") -> "سناب شات"
            host.endsWith("linkedin.com") -> "لينكدإن"
            else -> "موقع ويب"
        }
    }

    fun hostOf(url: String): String = url.lowercase()
        .substringAfter("://", url.lowercase())
        .substringBefore("/").substringBefore("?").substringBefore("#")
        .removePrefix("www.").removePrefix("m.").removePrefix("web.").removePrefix("l.")

    private fun pathSegments(url: String): List<String> {
        val afterHost = url.substringAfter("://", url).substringAfter("/", "")
        val path = afterHost.substringBefore("?").substringBefore("#")
        return path.split("/").map { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            .filter { it.isNotBlank() }
    }

    /** اسم الحساب/الصفحة من رابط النتيجة، وإلا من عنوانها، وإلا النطاق. */
    fun extractAccount(url: String, title: String = ""): String {
        val segs = pathSegments(url)
        val platform = classifyPlatform(url)
        val fromPath: String? = when (platform) {
            "تيك توك" -> segs.firstOrNull { it.startsWith("@") }
            "إنستغرام", "ثريدز" -> segs.firstOrNull()
                ?.takeIf { it !in setOf("p", "reel", "reels", "explore", "stories", "tv") }
                ?.let { if (it.startsWith("@")) it else "@$it" }
            "إكس" -> segs.firstOrNull()
                ?.takeIf { it !in setOf("i", "home", "explore", "search", "hashtag") }
                ?.let { "@$it" }
            "يوتيوب" -> segs.firstOrNull { it.startsWith("@") }
                ?: if (segs.size >= 2 && segs[0] in setOf("channel", "c", "user")) segs[1] else null
            "تلجرام" -> segs.firstOrNull()?.takeIf { it != "s" }?.let { "@$it" }
            "ريديت" -> if (segs.size >= 2 && segs[0] in setOf("r", "u", "user")) "${segs[0]}/${segs[1]}" else null
            "فيسبوك" -> when {
                segs.size >= 2 && segs[0] == "groups" -> "مجموعة: ${segs[1]}"
                segs.firstOrNull() == "profile.php" ->
                    Regex("[?&]id=(\\d+)").find(url)?.groupValues?.get(1)?.let { "profile.php?id=$it" }
                else -> segs.firstOrNull()
                    ?.takeIf { it !in setOf("watch", "reel", "photo", "photos", "posts", "share", "login.php") }
            }
            else -> null
        }
        if (!fromPath.isNullOrBlank()) return fromPath
        if (platform != "موقع ويب" && title.isNotBlank()) {
            val name = title.split("|", " - ", " – ", " · ", " on ").first().trim()
            if (name.length in 2..60) return name
        }
        return hostOf(url).ifBlank { "غير معروف" }
    }

    // ---------- تحليل HTML نتائج البحث ----------

    fun stripTags(html: String): String = html
        .replace(Regex("(?is)<script.*?</script>"), " ")
        .replace(Regex("(?is)<style.*?</style>"), " ")
        .replace(Regex("<[^>]+>"), " ")
        .let { unescapeHtml(it) }
        .replace(Regex("\\s+"), " ").trim()

    fun unescapeHtml(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#34;", "\"")
        .replace("&#39;", "'").replace("&apos;", "'").replace("&lt;", "<")
        .replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m ->
            m.groupValues[1].toIntOrNull()?.let { it.toChar().toString() } ?: m.value
        }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { it.toChar().toString() } ?: m.value
        }

    /** فك رابط Bing الوسيط /ck/a?...&u=a1<base64url> إلى الرابط الحقيقي. */
    fun decodeBingUrl(url: String): String {
        val clean = unescapeHtml(url)
        val u = Regex("[?&]u=([^&]+)").find(clean)?.groupValues?.get(1) ?: return clean
        val decoded = runCatching { URLDecoder.decode(u, "UTF-8") }.getOrDefault(u)
        if (!decoded.startsWith("a1")) return clean
        val b64 = decoded.substring(2)
        val padded = b64 + "=".repeat((4 - b64.length % 4) % 4)
        return runCatching {
            String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
        }.getOrDefault(clean)
    }

    fun parseBingResults(html: String): List<ResultItem> {
        val out = mutableListOf<ResultItem>()
        val blocks = Regex("(?is)<li class=\"b_algo\".*?</li>").findAll(html)
        for (b in blocks) {
            val block = b.value
            val a = Regex("(?is)<h2[^>]*>\\s*<a[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>")
                .find(block) ?: continue
            val url = decodeBingUrl(a.groupValues[1])
            if (!url.startsWith("http")) continue
            val title = stripTags(a.groupValues[2])
            if (title.isBlank()) continue
            val snippet = Regex("(?is)<p[^>]*>(.*?)</p>").find(block)
                ?.let { stripTags(it.groupValues[1]) } ?: ""
            out += ResultItem(title, url, snippet, extractDate(snippet), "Bing")
        }
        return out
    }

    fun parseDuckResults(html: String): List<ResultItem> {
        val out = mutableListOf<ResultItem>()
        val anchors = Regex(
            "(?is)<a[^>]*class=\"[^\"]*result__a[^\"]*\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>"
        ).findAll(html).toList()
        val snippets = Regex(
            "(?is)<a[^>]*class=\"[^\"]*result__snippet[^\"]*\"[^>]*>(.*?)</a>"
        ).findAll(html).map { stripTags(it.groupValues[1]) }.toList()
        anchors.forEachIndexed { i, a ->
            var url = unescapeHtml(a.groupValues[1])
            val uddg = Regex("[?&]uddg=([^&]+)").find(url)?.groupValues?.get(1)
            if (uddg != null) url = runCatching { URLDecoder.decode(uddg, "UTF-8") }.getOrDefault(url)
            if (url.startsWith("//")) url = "https:$url"
            if (!url.startsWith("http")) return@forEachIndexed
            val title = stripTags(a.groupValues[2])
            if (title.isBlank()) return@forEachIndexed
            val snippet = snippets.getOrNull(i) ?: ""
            out += ResultItem(title, url, snippet, extractDate(snippet), "DuckDuckGo")
        }
        // نسخة lite: روابط result-link
        if (out.isEmpty()) {
            val lite = Regex(
                "(?is)<a[^>]*class=\"[^\"]*result-link[^\"]*\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>"
            ).findAll(html)
            for (a in lite) {
                var url = unescapeHtml(a.groupValues[1])
                val uddg = Regex("[?&]uddg=([^&]+)").find(url)?.groupValues?.get(1)
                if (uddg != null) url = runCatching { URLDecoder.decode(uddg, "UTF-8") }.getOrDefault(url)
                if (url.startsWith("//")) url = "https:$url"
                val title = stripTags(a.groupValues[2])
                if (url.startsWith("http") && title.isNotBlank())
                    out += ResultItem(title, url, "", "", "DuckDuckGo")
            }
        }
        return out
    }

    fun extractDate(snippet: String): String {
        val m = Regex(
            "(\\d{1,2}\\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{4})" +
            "|((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},\\s+\\d{4})" +
            "|(\\d{4}-\\d{2}-\\d{2})|(\\d{1,2}/\\d{1,2}/\\d{4})"
        ).find(snippet)
        return m?.value ?: ""
    }

    /** صلة النتيجة بالنص: تمنع نتائج المحرك الاحتياطية غير ذات الصلة من العدّ. */
    fun isRelevant(item: ResultItem, text: String, query: String): Boolean {
        val phrase = distinctivePhrase(text).lowercase()
        val hay = (item.title + " " + item.snippet + " " + item.url).lowercase()
        if (phrase.length >= 8 && hay.contains(phrase)) return true
        val siteDomain = Regex("site:([a-z0-9.]+)").find(query)?.groupValues?.get(1)
        if (siteDomain != null && hostOf(item.url).endsWith(siteDomain.removePrefix("www."))) {
            // نتيجة من المنصة المطلوبة: يكفي تطابق كلمتين مميزتين أو كلمة طويلة
            val words = significantWords(phrase)
            val hits = words.count { hay.contains(it) }
            return hits >= 2 || words.any { it.length >= 6 && hay.contains(it) }
        }
        val words = significantWords(phrase)
        if (words.isEmpty()) return false
        val hits = words.count { hay.contains(it) }
        return hits >= minOf(3, words.size) && hits * 2 >= words.size
    }

    fun significantWords(phrase: String): List<String> =
        phrase.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 }
            .distinct()

    fun normalizeUrl(url: String): String = url.lowercase()
        .removePrefix("https://").removePrefix("http://").removePrefix("www.")
        .substringBefore("?").substringBefore("#").trimEnd('/')

    fun dedupeResults(items: List<ResultItem>): List<ResultItem> {
        val seen = mutableSetOf<String>()
        return items.filter { seen.add(normalizeUrl(it.url)) }
    }

    /** عدّاد مرات النشر المكتشفة لكل منصة. */
    fun countByPlatform(items: List<ResultItem>): List<Pair<String, Int>> =
        items.groupingBy { it.platform }.eachCount().entries
            .sortedByDescending { it.value }.map { it.key to it.value }

    /** الحسابات التي نشرته مجمّعة دون تكرار مع عدد مرات ظهور كل حساب. */
    fun accountsOf(items: List<ResultItem>): List<AccountCount> =
        items.groupBy { it.platform to it.account.lowercase() }
            .map { (_, group) ->
                AccountCount(group.first().account, group.first().platform, group.first().url, group.size)
            }
            .sortedWith(compareByDescending<AccountCount> { it.count }.thenBy { it.platform })

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun buildReport(
        kind: String,
        summary: String,
        fingerprint: String,
        results: List<ResultItem>,
        dateLabel: String
    ): String = buildString {
        appendLine("تقرير كاشف مصدر النص والصورة")
        appendLine("النوع: $kind")
        appendLine("التاريخ: $dateLabel")
        appendLine("الملخص: $summary")
        if (fingerprint.isNotBlank()) appendLine("البصمة الرقمية SHA-256: $fingerprint")
        appendLine()
        appendLine("عدد مرات النشر المكتشفة علنًا والمفهرسة: ${results.size}")
        for ((platform, count) in countByPlatform(results))
            appendLine("- $platform: $count")
        appendLine()
        appendLine("الحسابات/الصفحات التي نشرته (${accountsOf(results).size}):")
        for (a in accountsOf(results))
            appendLine("- ${a.account} (${a.platform}) ×${a.count}: ${a.url}")
        appendLine()
        appendLine("كل النتائج:")
        for (r in results) {
            appendLine("- [${r.platform}] ${r.title}")
            appendLine("  ${r.url}")
            if (r.snippet.isNotBlank()) appendLine("  ${r.snippet.take(200)}")
        }
        appendLine()
        appendLine("تنبيه: العدد والنتائج ما ظهر علنًا وفُهرس في محركات البحث، وقد لا تشمل المنشورات الخاصة أو غير المفهرسة.")
        appendLine("© 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.")
    }
}
