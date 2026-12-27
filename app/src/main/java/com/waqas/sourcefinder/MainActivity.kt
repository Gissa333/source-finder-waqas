// © 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.
// المطوّر: وقاص عباس جاويش — wjaweesh@gmail.com — تيك توك @7_upu
package com.waqas.sourcefinder

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val purple = Color.parseColor("#4C1D95")
    private val pink = Color.parseColor("#DB2777")
    private val gold = Color.parseColor("#F59E0B")
    private val ink = Color.parseColor("#1F1633")
    private val muted = Color.parseColor("#5B5470")
    private val bg = Color.parseColor("#FAF7FF")

    private lateinit var contentBox: LinearLayout
    private lateinit var tabBar: LinearLayout
    private lateinit var viewerBox: FrameLayout
    private lateinit var webView: WebView
    private lateinit var viewerTitle: TextView
    private lateinit var viewerProgress: ProgressBar

    private var currentTab = TAB_TEXT
    private var textInput: EditText? = null
    private var imageUrlInput: EditText? = null
    private var imagePreview: ImageView? = null
    private var imageInfoBox: LinearLayout? = null
    private var imageUri: Uri? = null
    private var imageFingerprint: String = ""
    private var imageInfoText: String = ""

    private var results: List<SearchLogic.ResultItem> = emptyList()
    private var resultsTitle: String = ""
    private var resultsSummary: String = ""
    private var resultsFingerprint: String = ""
    private var filterPlatform: String? = null
    private var searching = false
    private var searchStatus: String = ""
    private var lastReport: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        showTab(TAB_TEXT)
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    @Deprecated("onBackPressed")
    override fun onBackPressed() {
        when {
            viewerBox.visibility == View.VISIBLE -> {
                if (webView.canGoBack()) webView.goBack() else closeViewer()
            }
            currentTab != TAB_TEXT -> showTab(TAB_TEXT)
            else -> super.onBackPressed()
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun gradient(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(purple, pink)
    ).apply { cornerRadius = dp(16).toFloat() }

    private fun rounded(color: Int, radius: Int = 14, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Color.WHITE, 18, Color.parseColor("#E7DEF5"))
        elevation = dp(2).toFloat()
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) }
    }

    private fun label(text: String, size: Float = 15f, bold: Boolean = false, color: Int = ink): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
            setLineSpacing(0f, 1.15f)
        }

    private fun actionButton(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text; isAllCaps = false; textSize = 15f
            setTextColor(if (primary) Color.WHITE else purple)
            background = if (primary) gradient()
            else rounded(Color.parseColor("#F3EFFF"), 14, Color.parseColor("#D8C9F5"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
        }

    private fun chip(text: String, selected: Boolean, color: Int = purple, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text; isAllCaps = false; textSize = 13f
            setTextColor(if (selected) Color.WHITE else color)
            background = if (selected) rounded(color, 20)
            else rounded(Color.WHITE, 20, Color.parseColor("#D8C9F5"))
            minHeight = 0; minimumHeight = 0
            setPadding(dp(14), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8); topMargin = dp(6) }
            setOnClickListener { onClick() }
        }

    private fun buildUi() {
        val frame = FrameLayout(this).apply { setBackgroundColor(bg) }
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        // الترويسة
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = gradient()
            setPadding(dp(18), dp(16), dp(18), dp(14))
        }
        header.addView(label("🔎 كاشف مصدر النص والصورة", 21f, true, Color.WHITE))
        header.addView(label(
            "كل شيء داخل التطبيق: النتائج وعدّاد مرات النشر والحسابات التي نشرته، دون خروج إلى متصفح.",
            13f, false, Color.WHITE))
        main.addView(header)

        // شريط التبويبات
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(10), dp(8), dp(10), dp(2))
        }
        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            addView(tabBar)
        }
        main.addView(tabScroll)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(contentBox)
        main.addView(scroll)
        frame.addView(main)

        // العارض الداخلي
        viewerBox = FrameLayout(this).apply {
            visibility = View.GONE; setBackgroundColor(Color.WHITE)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val viewerLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val viewerBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; background = gradient()
            setPadding(dp(10), dp(8), dp(10), dp(8)); gravity = Gravity.CENTER_VERTICAL
        }
        val closeBtn = Button(this).apply {
            text = "✕ إغلاق"; isAllCaps = false; textSize = 14f
            setTextColor(Color.WHITE); background = rounded(Color.parseColor("#33FFFFFF"), 12)
            setOnClickListener { closeViewer() }
        }
        viewerTitle = label("", 14f, true, Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            maxLines = 1
        }
        viewerBar.addView(viewerTitle)
        viewerBar.addView(closeBtn)
        viewerLayout.addView(viewerBar)
        viewerProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; visibility = View.GONE
        }
        viewerLayout.addView(viewerProgress)
        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.userAgentString = UA
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                    // كل التنقل يبقى داخل العارض الداخلي
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        view.loadUrl(url); return true
                    }
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    viewerProgress.progress = newProgress
                    viewerProgress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                }
                override fun onReceivedTitle(view: WebView, title: String?) {
                    if (!title.isNullOrBlank()) viewerTitle.text = title
                }
            }
        }
        viewerLayout.addView(webView)
        viewerBox.addView(viewerLayout)
        frame.addView(viewerBox)

        setContentView(frame)
    }

    private fun openViewer(url: String, title: String) {
        viewerTitle.text = title
        viewerBox.visibility = View.VISIBLE
        webView.loadUrl(url)
    }

    private fun closeViewer() {
        webView.stopLoading()
        viewerBox.visibility = View.GONE
    }

    private val tabs = listOf(
        TAB_TEXT to "بحث نص", TAB_IMAGE to "بحث صورة", TAB_RESULTS to "النتائج",
        TAB_HISTORY to "السجل", TAB_ABOUT to "الحقوق"
    )

    private fun showTab(tab: Int) {
        currentTab = tab
        tabBar.removeAllViews()
        for ((id, name) in tabs) {
            val labelText = if (id == TAB_RESULTS && results.isNotEmpty())
                "$name (${results.size})" else name
            tabBar.addView(chip(labelText, id == tab) { showTab(id) })
        }
        contentBox.removeAllViews()
        when (tab) {
            TAB_TEXT -> buildTextTab()
            TAB_IMAGE -> buildImageTab()
            TAB_RESULTS -> buildResultsTab()
            TAB_HISTORY -> buildHistoryTab()
            TAB_ABOUT -> buildAboutTab()
        }
    }

    private fun honestyCard(): LinearLayout {
        val c = card()
        c.addView(label("⚠️ حدود البحث بصدق", 15f, true, pink))
        c.addView(label(
            "النتائج والعدد ما نُشر علنًا وفُهرس في محركات البحث العامة، وقد لا تشمل " +
            "المنشورات الخاصة أو غير المفهرسة. لا تجاوز لجدران دخول المنصات.",
            13f, false, muted))
        return c
    }

    private fun buildTextTab() {
        val c = card()
        c.addView(label("ابحث عن أماكن نشر نص", 18f, true, purple))
        c.addView(label(
            "الصق النص أو شاركه من أي تطبيق. نستخرج جملة مميزة ونبحث داخل التطبيق " +
            "بدقة وعلى كل منصة، ثم نعرض النتائج وعدد مرات النشر والحسابات التي نشرته.",
            13f, false, muted))
        val input = EditText(this).apply {
            hint = "الصق النص هنا…"; minLines = 5
            gravity = Gravity.TOP or Gravity.START; textSize = 15f
            background = rounded(Color.parseColor("#FBF9FF"), 14, Color.parseColor("#D8C9F5"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            textInput?.text?.let { setText(it) }
        }
        textInput = input
        c.addView(input)
        c.addView(actionButton("لصق من الحافظة") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)
            if (clip.isNullOrBlank()) toast("الحافظة فارغة") else input.setText(clip)
        })
        c.addView(actionButton("🔎 ابحث داخل التطبيق", primary = true) { startTextSearch() })
        contentBox.addView(c)
        contentBox.addView(honestyCard())
    }

    private fun buildImageTab() {
        val c = card()
        c.addView(label("ابحث عن مصدر صورة", 18f, true, purple))
        c.addView(label(
            "اختر صورة لبصمتها وبياناتها، أو ضع رابط صورة منشورة. البحث العكسي يفتح " +
            "داخل عارض التطبيق في Google Lens وYandex وBing دون خروج منه.",
            13f, false, muted))
        val preview = ImageView(this).apply {
            adjustViewBounds = true; maxHeight = dp(260)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        imagePreview = preview
        c.addView(preview)
        imageInfoBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(imageInfoBox)
        if (imageInfoText.isNotBlank()) imageInfoBox?.addView(label(imageInfoText, 13f, false, muted))
        c.addView(actionButton("اختر صورة من المعرض") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            }, REQ_IMAGE)
        })
        val urlInput = EditText(this).apply {
            hint = "أو رابط صورة منشورة https://…"; textSize = 14f
            background = rounded(Color.parseColor("#FBF9FF"), 14, Color.parseColor("#D8C9F5"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            imageUrlInput?.text?.let { setText(it) }
        }
        imageUrlInput = urlInput
        c.addView(urlInput)
        c.addView(actionButton("🔎 ابحث عكسيًا داخل التطبيق", primary = true) { startImageSearch() })
        contentBox.addView(c)
        contentBox.addView(honestyCard())
    }

    // ---------- بحث النص داخل التطبيق ----------

    private fun startTextSearch() {
        val text = textInput?.text?.toString()?.trim().orEmpty()
        if (text.length < 8) { toast("أدخل نصًا أطول قليلًا ليكون البحث دقيقًا"); return }
        if (searching) { toast("البحث جارٍ…"); return }
        searching = true
        results = emptyList(); filterPlatform = null
        resultsTitle = "أماكن نشر النص"
        resultsSummary = SearchLogic.distinctivePhrase(text)
        resultsFingerprint = SearchLogic.sha256Hex(text)
        searchStatus = "جارٍ البحث داخل التطبيق…"
        showTab(TAB_RESULTS)
        Thread {
            val queries = SearchLogic.inAppQueries(text)
            val found = mutableListOf<SearchLogic.ResultItem>()
            var okSources = 0
            var done = 0
            for (q in queries) {
                val items = fetchQuery(q)
                if (items != null) {
                    okSources++
                    found += items.filter { SearchLogic.isRelevant(it, text, q) }
                }
                done++
                val snapshot = SearchLogic.dedupeResults(found)
                runOnUiThread {
                    results = snapshot
                    searchStatus = "بُحث في $done من ${queries.size} استعلامات… وُجد حتى الآن ${snapshot.size}"
                    if (currentTab == TAB_RESULTS) showTab(TAB_RESULTS)
                }
            }
            val finalResults = SearchLogic.dedupeResults(found)
                .sortedWith(compareBy({ it.platform == "موقع ويب" }, { it.platform }))
            runOnUiThread {
                searching = false
                results = finalResults
                searchStatus = when {
                    okSources == 0 -> "تعذّر الوصول إلى محركات البحث الآن. تحقق من الاتصال وحاول مجددًا."
                    finalResults.isEmpty() ->
                        "لم تظهر نتائج مفهرسة مطابقة لهذا النص علنًا. جرّب جملة أخرى منه."
                    else -> "اكتمل البحث داخل التطبيق."
                }
                lastReport = SearchLogic.buildReport(
                    "نص", resultsSummary, resultsFingerprint, finalResults, nowLabel())
                saveHistory("نص", resultsSummary, text, finalResults.size)
                if (currentTab == TAB_RESULTS) showTab(TAB_RESULTS)
            }
        }.start()
    }

    /** يجلب نتائج استعلام واحد من DuckDuckGo وBing معًا ويدمجهما. null إن تعذّرا. */
    private fun fetchQuery(query: String): List<SearchLogic.ResultItem>? {
        val all = mutableListOf<SearchLogic.ResultItem>()
        var reachable = false
        fetchUrl(SearchLogic.duckHtmlUrl(query))?.let {
            reachable = true; all += SearchLogic.parseDuckResults(it)
        }
        fetchUrl(SearchLogic.bingSearchUrl(query))?.let {
            reachable = true; all += SearchLogic.parseBingResults(it)
        }
        if (all.isEmpty()) fetchUrl(SearchLogic.duckLiteUrl(query))?.let {
            reachable = true; all += SearchLogic.parseDuckResults(it)
        }
        return if (!reachable) null else SearchLogic.dedupeResults(all)
    }

    private fun fetchUrl(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", FETCH_UA)
                setRequestProperty("Accept-Language", "ar-SA,ar;q=0.9,en;q=0.7")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // ---------- بحث الصورة ----------

    private fun startImageSearch() {
        val url = imageUrlInput?.text?.toString()?.trim().orEmpty()
        if (url.startsWith("http")) {
            resultsTitle = "بحث عكسي عن الصورة"
            resultsSummary = url
            saveHistory("صورة برابط", url, url, -1)
            showReverseEngines(SearchLogic.imageUrlSearchLinks(url),
                "اختر محركًا؛ تفتح نتائجه داخل عارض التطبيق.")
            return
        }
        val uri = imageUri
        if (uri == null) { toast("اختر صورة من المعرض أو ضع رابط صورة منشورة"); return }
        // الصورة المحلية تُرفع برمجيًا من داخل التطبيق نفسه إلى Google Lens،
        // وتُعرض النتائج في عارض التطبيق. لا صفحة رفع خارجية ولا زر تحويل.
        resultsTitle = "بحث عكسي عن صورة من جهازك"
        resultsSummary = "صورة محلية · بصمة ${imageFingerprint.take(16)}…"
        results = emptyList(); filterPlatform = null
        searchStatus = "جارٍ رفع الصورة من داخل التطبيق والبحث عنها عكسيًا…"
        searching = true
        showTab(TAB_RESULTS)
        Thread {
            val bytes = runCatching {
                contentResolver.openInputStream(uri)?.readBytes()
            }.getOrNull()
            val resultUrl = bytes?.let { uploadToLens(it) }
            runOnUiThread {
                searching = false
                if (resultUrl != null) {
                    searchStatus = "اكتمل البحث العكسي. النتائج معروضة داخل التطبيق."
                    saveHistory("صورة محلية", imageFingerprint.take(16) + "…", "", -1)
                    showTab(TAB_RESULTS)
                    openViewer(resultUrl, "نتائج البحث العكسي — Google Lens")
                } else {
                    // حدّ صريح داخل التطبيق دون ادّعاء بحث عكسي لم يحدث
                    searchStatus = "تعذّر الرفع البرمجي للبحث العكسي الآن. " +
                        "هذا تحليل صورتك داخل التطبيق، ولم يحدث بحث عكسي."
                    saveHistory("صورة محلية", imageFingerprint.take(16) + "…", "", -1)
                    showTab(TAB_RESULTS)
                    val c = card()
                    c.addView(label("تحليل الصورة داخل التطبيق", 16f, true, purple))
                    c.addView(label(imageInfoText, 13f, false, muted))
                    val nameQuery = queryName(uri).substringBeforeLast('.')
                        .replace(Regex("[_\\-]+"), " ").trim()
                    if (nameQuery.length >= 4) {
                        c.addView(actionButton("بحث نصي داخل التطبيق عن اسم الصورة: $nameQuery", primary = true) {
                            showTab(TAB_TEXT); textInput?.setText(nameQuery); startTextSearch()
                        })
                    }
                    contentBox.addView(c)
                }
            }
        }.start()
    }

    /** رفع مباشر برمجي إلى Google Lens من داخل التطبيق؛ يعيد رابط النتائج. */
    private fun uploadToLens(bytes: ByteArray): String? {
        var conn: HttpURLConnection? = null
        return try {
            val boundary = "----WaqasSourceFinder" + System.currentTimeMillis()
            val endpoint = "https://lens.google.com/v3/upload?stcs=" + System.currentTimeMillis()
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000; readTimeout = 30000
                instanceFollowRedirects = false
                doOutput = true
                setRequestProperty("User-Agent", FETCH_UA)
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            conn.outputStream.use { out ->
                out.write(("--$boundary\r\n").toByteArray())
                out.write(("Content-Disposition: form-data; name=\"encoded_image\"; " +
                    "filename=\"image.jpg\"\r\n").toByteArray())
                out.write("Content-Type: image/jpeg\r\n\r\n".toByteArray())
                out.write(bytes)
                out.write(("\r\n--$boundary--\r\n").toByteArray())
            }
            val code = conn.responseCode
            val location = conn.getHeaderField("Location")
            if (code in 300..399 && !location.isNullOrBlank()) {
                if (location.startsWith("http")) location else "https://lens.google.com$location"
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun showReverseEngines(links: List<SearchLogic.SearchLink>, note: String) {
        results = emptyList(); filterPlatform = null
        searchStatus = note
        showTab(TAB_RESULTS)
        val c = card()
        c.addView(label("محركات البحث العكسي — داخل التطبيق", 16f, true, purple))
        for (link in links) {
            c.addView(actionButton("🔎 ${link.label}", primary = true) {
                openViewer(link.url, link.label)
            })
        }
        contentBox.addView(c, 0)
    }

    private fun loadImage(uri: Uri) {
        imageUri = uri
        Thread {
            try {
                val bytes = contentResolver.openInputStream(uri)?.readBytes() ?: ByteArray(0)
                imageFingerprint = SearchLogic.sha256Hex(bytes)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val exif = readExif(uri)
                val name = queryName(uri)
                imageInfoText = buildString {
                    appendLine("الاسم: $name")
                    appendLine("الحجم: ${bytes.size} بايت")
                    appendLine(if (bmp != null) "الأبعاد: ${bmp.width}×${bmp.height}" else "الأبعاد: غير مقروءة")
                    appendLine("البصمة الرقمية SHA-256:\n$imageFingerprint")
                    append(exif)
                }
                runOnUiThread {
                    if (currentTab != TAB_IMAGE) showTab(TAB_IMAGE)
                    if (bmp != null) imagePreview?.setImageBitmap(bmp)
                    imageInfoBox?.removeAllViews()
                    imageInfoBox?.addView(label(imageInfoText, 13f, false, muted))
                }
            } catch (e: Exception) {
                runOnUiThread { toast("تعذّرت قراءة الصورة: ${e.message}") }
            }
        }.start()
    }

    private fun readExif(uri: Uri): String {
        return try {
            val input = contentResolver.openInputStream(uri) ?: return "بيانات EXIF: غير متاحة"
            input.use {
                val exif = ExifInterface(it)
                val parts = mutableListOf<String>()
                exif.getAttribute(ExifInterface.TAG_DATETIME)?.let { v -> parts += "تاريخ الالتقاط: $v" }
                exif.getAttribute(ExifInterface.TAG_MAKE)?.let { v -> parts += "الجهاز: $v" }
                exif.getAttribute(ExifInterface.TAG_MODEL)?.let { v -> parts += "الطراز: $v" }
                exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.let { v -> parts += "البرنامج: $v" }
                exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION)?.let { v -> parts += "الوصف: $v" }
                if (parts.isEmpty()) "بيانات EXIF: لا توجد بيانات وصفية في هذه الصورة"
                else "بيانات EXIF:\n" + parts.joinToString("\n")
            }
        } catch (_: Exception) {
            "بيانات EXIF: غير متاحة لهذه الصورة"
        }
    }

    private fun queryName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "صورة"
        try {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
        } catch (_: Exception) { }
        return name
    }

    // ---------- شاشة النتائج: العدّاد والحسابات والبطاقات ----------

    private fun buildResultsTab() {
        if (resultsTitle.isBlank() && !searching) {
            val c = card()
            c.addView(label("لا نتائج بعد", 17f, true, purple))
            c.addView(label("ابحث عن نص أو صورة أولًا، وستظهر النتائج هنا داخل التطبيق.", 13f, false, muted))
            contentBox.addView(c)
            return
        }
        // العدّاد البارز
        val counter = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = gradient()
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        counter.addView(label(resultsTitle, 15f, true, Color.WHITE))
        if (resultsSummary.isNotBlank())
            counter.addView(label("«${resultsSummary.take(120)}»", 13f, false, Color.WHITE))
        val bigRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        bigRow.addView(label("${results.size}", 44f, true, Color.parseColor("#FFD166")))
        bigRow.addView(label(
            "  مرة نُشر مكتشفة علنًا ومفهرسة\n  في ${SearchLogic.accountsOf(results).size} حسابًا/صفحة",
            14f, true, Color.WHITE))
        counter.addView(bigRow)
        if (searching) {
            counter.addView(ProgressBar(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            })
        }
        if (searchStatus.isNotBlank())
            counter.addView(label(searchStatus, 13f, false, Color.WHITE))
        contentBox.addView(counter)

        if (results.isEmpty()) {
            if (!searching) contentBox.addView(honestyCard())
            return
        }

        // عدّاد كل منصة + فلترة
        val byPlatform = SearchLogic.countByPlatform(results)
        val filterCard = card()
        filterCard.addView(label("حسب المنصة — اضغط للفلترة", 15f, true, purple))
        val chipsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chipsRow.addView(chip("الكل (${results.size})", filterPlatform == null) {
            filterPlatform = null; showTab(TAB_RESULTS)
        })
        for ((platform, count) in byPlatform) {
            val style = SearchLogic.platformStyle(platform)
            chipsRow.addView(chip(
                "${style.icon} $platform ($count)",
                filterPlatform == platform,
                Color.parseColor(style.color)
            ) {
                filterPlatform = if (filterPlatform == platform) null else platform
                showTab(TAB_RESULTS)
            })
        }
        filterCard.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; addView(chipsRow)
        })
        contentBox.addView(filterCard)

        // الحسابات التي نشرته
        val accounts = SearchLogic.accountsOf(results)
            .filter { filterPlatform == null || it.platform == filterPlatform }
        val accCard = card()
        accCard.addView(label("الحسابات/الصفحات التي نشرته (${accounts.size})", 16f, true, purple))
        for (a in accounts) {
            val style = SearchLogic.platformStyle(a.platform)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                isClickable = true
                setOnClickListener { openViewer(a.url, "${a.account} — ${a.platform}") }
            }
            row.addView(TextView(this).apply {
                text = style.icon; textSize = 15f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
                background = rounded(Color.parseColor(style.color), 12)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            })
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginStart = dp(10) }
            }
            texts.addView(label(a.account, 15f, true))
            texts.addView(label("${a.platform} · نُشر ${a.count} مرة مكتشفة", 12f, false, muted))
            row.addView(texts)
            row.addView(label("‹", 20f, true, muted))
            accCard.addView(row)
        }
        contentBox.addView(accCard)

        // بطاقات النتائج
        val shown = results.filter { filterPlatform == null || it.platform == filterPlatform }
        val head = card()
        head.addView(label(
            "كل النتائج (${shown.size}) — اضغط أي نتيجة لفتحها داخل التطبيق",
            15f, true, purple))
        contentBox.addView(head)
        for (r in shown) contentBox.addView(resultCard(r))

        // التقرير
        val rep = card()
        rep.addView(label("تقرير النتائج والعدّاد والحسابات", 15f, true, purple))
        rep.addView(actionButton("نسخ التقرير") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("تقرير كاشف المصدر", lastReport))
            toast("نُسخ التقرير")
        })
        rep.addView(actionButton("مشاركة التقرير") {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "تقرير كاشف مصدر النص والصورة")
                putExtra(Intent.EXTRA_TEXT, lastReport)
            }
            startActivity(Intent.createChooser(share, "شارك التقرير"))
        })
        contentBox.addView(rep)
        contentBox.addView(honestyCard())
    }

    private fun resultCard(r: SearchLogic.ResultItem): LinearLayout {
        val style = SearchLogic.platformStyle(r.platform)
        val c = card()
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(this).apply {
            text = style.icon; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
            background = rounded(Color.parseColor(style.color), 10)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        })
        top.addView(label(
            "  ${r.platform} · ${r.account}" + if (r.date.isNotBlank()) " · ${r.date}" else "",
            12f, true, Color.parseColor(style.color)))
        c.addView(top)
        c.addView(label(r.title, 15f, true))
        if (r.snippet.isNotBlank()) c.addView(label(r.snippet.take(220), 13f, false, muted))
        c.addView(label(r.url, 11f, false, Color.parseColor("#7C6AAE")))
        c.isClickable = true
        c.setOnClickListener { openViewer(r.url, r.title) }
        return c
    }

    // ---------- السجل والحقوق ----------

    private fun buildHistoryTab() {
        val raw = prefs().getString(KEY_HISTORY, "") ?: ""
        val entries = raw.lines().filter { it.isNotBlank() }
        val c = card()
        c.addView(label("سجل البحوث (${entries.size})", 17f, true, purple))
        if (entries.isEmpty()) c.addView(label("لا بحوث محفوظة بعد.", 13f, false, muted))
        for (entry in entries) {
            val parts = entry.split("\t")
            val date = parts.getOrNull(0) ?: ""
            val kind = parts.getOrNull(1) ?: ""
            val summary = parts.getOrNull(2) ?: ""
            val payload = (parts.getOrNull(3) ?: "").replace("\\n", "\n")
            val count = parts.getOrNull(4)?.toIntOrNull() ?: -1
            val countLabel = if (count >= 0) " · نُشر $count مرة مكتشفة" else ""
            c.addView(actionButton("$date — $kind$countLabel\n${summary.take(70)}") {
                when {
                    kind == "نص" && payload.isNotBlank() -> {
                        showTab(TAB_TEXT); textInput?.setText(payload); startTextSearch()
                    }
                    kind == "صورة برابط" && payload.isNotBlank() -> {
                        showTab(TAB_IMAGE); imageUrlInput?.setText(payload); startImageSearch()
                    }
                    else -> toast("هذا البحث صورة محلية، اختر الصورة مجددًا")
                }
            })
        }
        if (entries.isNotEmpty()) c.addView(actionButton("مسح السجل") {
            prefs().edit().remove(KEY_HISTORY).apply(); showTab(TAB_HISTORY)
        })
        contentBox.addView(c)
    }

    private fun buildAboutTab() {
        val c = card()
        c.addView(label("عن التطبيق / الحقوق", 18f, true, purple))
        c.addView(label(
            "كاشف مصدر النص والصورة 1.1.0 — كل النتائج وعدّاد مرات النشر والحسابات " +
            "داخل التطبيق، وفتح أي نتيجة داخل عارضه الداخلي.", 13f, false, muted))
        c.addView(label("المطوّر: وقاص عباس جاويش", 16f, true))
        c.addView(actionButton("نسخ البريد: wjaweesh@gmail.com") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("بريد المطوّر", "wjaweesh@gmail.com"))
            toast("نُسخ البريد")
        })
        c.addView(actionButton("تيك توك: @7_upu") {
            openViewer("https://www.tiktok.com/@7_upu", "تيك توك @7_upu")
        })
        c.addView(label("© 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.", 14f, true, gold))
        contentBox.addView(c)
        contentBox.addView(honestyCard())
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                @Suppress("DEPRECATION")
                val sharedImage = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (!sharedText.isNullOrBlank()) {
                    showTab(TAB_TEXT)
                    textInput?.setText(sharedText)
                    toast("وصل النص المشترك، اضغط بحث")
                }
                if (sharedImage != null) loadImage(sharedImage)
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val t = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                if (!t.isNullOrBlank()) { showTab(TAB_TEXT); textInput?.setText(t) }
            }
        }
    }

    @Deprecated("startActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) { }
                loadImage(uri)
            }
        }
    }

    private fun prefs() = getSharedPreferences("source_finder", Context.MODE_PRIVATE)

    private fun saveHistory(kind: String, summary: String, payload: String, count: Int) {
        val entry = listOf(
            nowLabel(), kind, summary.replace("\n", " ").replace("\t", " "),
            payload.replace("\n", "\\n").replace("\t", " "), count.toString()
        ).joinToString("\t")
        val old = prefs().getString(KEY_HISTORY, "") ?: ""
        val entries = (listOf(entry) + old.lines().filter { it.isNotBlank() }).take(30)
        prefs().edit().putString(KEY_HISTORY, entries.joinToString("\n")).apply()
    }

    private fun nowLabel(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    companion object {
        private const val REQ_IMAGE = 41
        private const val KEY_HISTORY = "history"
        private const val TAB_TEXT = 0
        private const val TAB_IMAGE = 1
        private const val TAB_RESULTS = 2
        private const val TAB_HISTORY = 3
        private const val TAB_ABOUT = 4
        private const val FETCH_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0 Safari/537.36"
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    }
}
