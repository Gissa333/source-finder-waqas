// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
package com.waqas.sourcefinder

import java.net.URLEncoder
import java.security.MessageDigest

/** منطق بحث نقي قابل للاختبار: توليد عبارات البحث، تصنيف الروابط، البصمة. */
object SearchLogic {

    data class Platform(val name: String, val domain: String)
    data class SearchLink(val label: String, val query: String, val url: String)

    val platforms = listOf(
        Platform("فيسبوك", "facebook.com"),
        Platform("تيك توك", "tiktok.com"),
        Platform("إنستغرام", "instagram.com"),
        Platform("ثريدز", "threads.net"),
        Platform("إكس", "x.com"),
        Platform("يوتيوب", "youtube.com"),
        Platform("تلجرام", "t.me"),
        Platform("ريديت", "reddit.com")
    )

    /** جملة مميزة من النص: أطول سطر ذي معنى، مقصوصًا عند حد معقول للبحث. */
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

    fun googleUrl(query: String): String =
        "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8")

    fun bingUrl(query: String): String =
        "https://www.bing.com/search?q=" + URLEncoder.encode(query, "UTF-8")

    fun duckUrl(query: String): String =
        "https://duckduckgo.com/?q=" + URLEncoder.encode(query, "UTF-8")

    /** كل روابط بحث النص: دقيق، واسع، ومقيّد بكل منصة. */
    fun textSearchLinks(text: String): List<SearchLink> {
        val links = mutableListOf<SearchLink>()
        links += SearchLink("بحث دقيق بالجملة المميزة (Google)", exactQuery(text), googleUrl(exactQuery(text)))
        links += SearchLink("بحث واسع (Google)", looseQuery(text), googleUrl(looseQuery(text)))
        links += SearchLink("بحث دقيق (Bing)", exactQuery(text), bingUrl(exactQuery(text)))
        links += SearchLink("بحث دقيق (DuckDuckGo)", exactQuery(text), duckUrl(exactQuery(text)))
        for (p in platforms) {
            val q = platformQuery(text, p)
            links += SearchLink("على ${p.name}", q, googleUrl(q))
        }
        return links
    }

    /** روابط بحث عكسي عن صورة منشورة برابط عام. */
    fun imageUrlSearchLinks(imageUrl: String): List<SearchLink> {
        val enc = URLEncoder.encode(imageUrl.trim(), "UTF-8")
        return listOf(
            SearchLink("Google Lens", imageUrl, "https://lens.google.com/uploadbyurl?url=$enc"),
            SearchLink("Yandex Images", imageUrl, "https://yandex.com/images/search?rpt=imageview&url=$enc"),
            SearchLink("Bing Visual Search", imageUrl, "https://www.bing.com/images/searchbyimage/upload?imgurl=$enc")
        )
    }

    /** صفحات الرفع الرسمية للبحث العكسي بصورة محلية. */
    fun imageUploadPages(): List<SearchLink> = listOf(
        SearchLink("رفع إلى Google Lens", "", "https://lens.google.com/"),
        SearchLink("رفع إلى Yandex Images", "", "https://yandex.com/images/"),
        SearchLink("رفع إلى Bing Visual Search", "", "https://www.bing.com/images")
    )

    /** تصنيف رابط حسب المنصة من نطاقه. */
    fun classifyPlatform(url: String): String {
        val host = url.lowercase()
            .substringAfter("://", url.lowercase())
            .substringBefore("/")
            .substringBefore("?")
            .removePrefix("www.").removePrefix("m.").removePrefix("web.")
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

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    /** تقرير قابل للنسخ والمشاركة. */
    fun buildReport(
        kind: String,
        summary: String,
        fingerprint: String,
        links: List<SearchLink>,
        dateLabel: String
    ): String = buildString {
        appendLine("تقرير كاشف مصدر النص والصورة")
        appendLine("النوع: $kind")
        appendLine("التاريخ: $dateLabel")
        appendLine("الملخص: $summary")
        if (fingerprint.isNotBlank()) appendLine("البصمة الرقمية SHA-256: $fingerprint")
        appendLine()
        appendLine("روابط البحث عن أماكن النشر:")
        for (link in links) appendLine("- ${link.label}: ${link.url}")
        appendLine()
        appendLine("تنبيه: النتائج ما ظهر علنًا وفُهرس في محركات البحث، وقد لا تشمل المنشورات الخاصة أو غير المفهرسة.")
        appendLine("© 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.")
    }
}
