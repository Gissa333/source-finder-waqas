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
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private lateinit var textInput: EditText
    private lateinit var imageUrlInput: EditText
    private lateinit var resultBox: LinearLayout
    private lateinit var imagePreview: ImageView
    private var imageUri: Uri? = null
    private var imageFingerprint: String = ""
    private var lastReport: String = ""

    private val purple = Color.parseColor("#4C1D95")
    private val pink = Color.parseColor("#DB2777")
    private val gold = Color.parseColor("#F59E0B")
    private val ink = Color.parseColor("#1F1633")
    private val muted = Color.parseColor("#5B5470")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun gradient(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(purple, pink)
    ).apply { cornerRadius = dp(16).toFloat() }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = dp(16).toFloat()
            setStroke(dp(1), Color.parseColor("#E7DEF5"))
        }
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) }
    }

    private fun label(text: String, size: Float = 15f, bold: Boolean = false, color: Int = ink): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun actionButton(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text; isAllCaps = false; textSize = 15f
            setTextColor(if (primary) Color.WHITE else purple)
            background = if (primary) gradient() else GradientDrawable().apply {
                setColor(Color.parseColor("#F3EFFF")); cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#D8C9F5"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
        }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#FAF7FF")) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(28))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(root)
        setContentView(scroll)

        // الترويسة
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = gradient()
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        header.addView(label("🔎 كاشف مصدر النص والصورة", 22f, true, Color.WHITE))
        header.addView(label("أعطِه نصًا أو صورة، فيجهّز لك بحثًا عن أماكن نشرهما ومصدرهما على الويب ومواقع التواصل.", 14f, false, Color.WHITE))
        root.addView(header)

        // حد الصدق
        val honesty = card()
        honesty.addView(label("⚠️ حدود البحث بصدق", 16f, true, pink))
        honesty.addView(label(
            "لا يوجد وصول شامل مغلق لكل منصات التواصل. البحث يجري عبر محركات بحث الويب العامة " +
            "وبحث الصور العكسي المتاح مجانًا دون مفاتيح مدفوعة، والنتائج ما ظهر علنًا وفُهرس، " +
            "وقد لا تشمل المنشورات الخاصة أو غير المفهرسة. لا تجاوز لجدران دخول المنصات ولا كشط محظور.",
            14f, false, muted))
        root.addView(honesty)

        // بحث النص
        val textCard = card()
        textCard.addView(label("١) بحث عن نص", 18f, true, purple))
        textCard.addView(label("الصق النص أو شاركه من أي تطبيق، وسنستخرج جملة مميزة ونبحث عنها بدقة وعلى كل منصة.", 14f, false, muted))
        textInput = EditText(this).apply {
            hint = "الصق النص هنا…"; minLines = 4; gravity = Gravity.TOP or Gravity.START
            textSize = 15f
        }
        textCard.addView(textInput)
        textCard.addView(actionButton("لصق من الحافظة") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)
            if (clip.isNullOrBlank()) toast("الحافظة فارغة") else textInput.setText(clip)
        })
        textCard.addView(actionButton("ابحث عن أماكن نشر هذا النص", primary = true) { searchText() })
        root.addView(textCard)

        // بحث الصورة
        val imageCard = card()
        imageCard.addView(label("٢) بحث عن صورة", 18f, true, purple))
        imageCard.addView(label("اختر صورة من المعرض لبصمتها وبياناتها، أو ضع رابط صورة منشورة للبحث العكسي المباشر في Google Lens وYandex وBing.", 14f, false, muted))
        imagePreview = ImageView(this).apply {
            adjustViewBounds = true; maxHeight = dp(260)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        imageCard.addView(imagePreview)
        imageCard.addView(actionButton("اختر صورة من المعرض") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            }, REQ_IMAGE)
        })
        imageUrlInput = EditText(this).apply {
            hint = "أو رابط صورة منشورة https://…"; textSize = 14f
        }
        imageCard.addView(imageUrlInput)
        imageCard.addView(actionButton("ابحث عكسيًا عن هذه الصورة", primary = true) { searchImage() })
        root.addView(imageCard)

        // النتائج
        resultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(resultBox)

        // السجل
        val historyCard = card()
        historyCard.addView(label("٣) سجل البحوث", 18f, true, purple))
        historyCard.addView(actionButton("عرض السجل وإعادة فتح بحث") { showHistory() })
        historyCard.addView(actionButton("مسح السجل") {
            prefs().edit().remove(KEY_HISTORY).apply(); toast("مُسح السجل")
        })
        root.addView(historyCard)

        // الحقوق
        val about = card()
        about.addView(label("٤) عن التطبيق / الحقوق", 18f, true, purple))
        about.addView(label("المطوّر: وقاص عباس جاويش", 15f, true))
        about.addView(actionButton("البريد: wjaweesh@gmail.com") {
            openUrl("mailto:wjaweesh@gmail.com")
        })
        about.addView(actionButton("تيك توك: @7_upu") {
            openUrl("https://www.tiktok.com/@7_upu")
        })
        about.addView(label("© 2026 وقاص عباس جاويش — جميع الحقوق محفوظة.", 14f, true, gold))
        root.addView(about)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                @Suppress("DEPRECATION")
                val sharedImage = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (!sharedText.isNullOrBlank()) {
                    textInput.setText(sharedText)
                    toast("وصل النص المشترك، اضغط بحث")
                }
                if (sharedImage != null) loadImage(sharedImage)
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val t = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                if (!t.isNullOrBlank()) textInput.setText(t)
            }
        }
    }

    @Deprecated("startActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) { }
                loadImage(uri)
            }
        }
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
                runOnUiThread {
                    if (bmp != null) imagePreview.setImageBitmap(bmp)
                    showResult(
                        title = "بيانات الصورة المختارة",
                        lines = listOf(
                            "الاسم: $name",
                            "الحجم: ${bytes.size} بايت",
                            if (bmp != null) "الأبعاد: ${bmp.width}×${bmp.height}" else "الأبعاد: غير مقروءة",
                            "البصمة الرقمية SHA-256:\n$imageFingerprint",
                            exif
                        ),
                        links = emptyList()
                    )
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

    private fun searchText() {
        val text = textInput.text.toString().trim()
        if (text.length < 8) { toast("أدخل نصًا أطول قليلًا ليكون البحث دقيقًا"); return }
        val links = SearchLogic.textSearchLinks(text)
        val fingerprint = SearchLogic.sha256Hex(text)
        lastReport = SearchLogic.buildReport(
            kind = "نص",
            summary = SearchLogic.distinctivePhrase(text),
            fingerprint = fingerprint,
            links = links,
            dateLabel = nowLabel()
        )
        saveHistory("نص", SearchLogic.distinctivePhrase(text), text)
        showResult(
            title = "أماكن نشر النص — افتح كل رابط للنتائج",
            lines = listOf(
                "الجملة المميزة المستخرجة:\n«${SearchLogic.distinctivePhrase(text)}»",
                "البصمة الرقمية SHA-256 للنص:\n$fingerprint"
            ),
            links = links
        )
    }

    private fun searchImage() {
        val url = imageUrlInput.text.toString().trim()
        if (url.startsWith("http")) {
            val links = SearchLogic.imageUrlSearchLinks(url)
            lastReport = SearchLogic.buildReport("صورة برابط", url, imageFingerprint, links, nowLabel())
            saveHistory("صورة برابط", url, url)
            showResult(
                title = "بحث عكسي مباشر عن الصورة",
                lines = listOf("يفتح كل زر محرك بحث عكسي على هذه الصورة ليعرض أماكن ظهورها ومصادرها المشابهة."),
                links = links
            )
            return
        }
        if (imageUri == null) { toast("اختر صورة من المعرض أو ضع رابط صورة منشورة"); return }
        val links = SearchLogic.imageUploadPages()
        lastReport = SearchLogic.buildReport(
            "صورة محلية", "بصمة الصورة المختارة من الجهاز", imageFingerprint, links, nowLabel()
        )
        saveHistory("صورة محلية", imageFingerprint.take(16) + "…", "")
        showResult(
            title = "بحث عكسي بصورة من جهازك",
            lines = listOf(
                "الصورة المحلية لا رابط عام لها، فافتح صفحة الرفع الرسمية واختر الصورة نفسها هناك، " +
                "أو شاركها من الزر أدناه. البصمة الرقمية:\n$imageFingerprint"
            ),
            links = links,
            extra = {
                actionButton("مشاركة الصورة إلى محرك بحث أو تطبيق آخر") {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "image/*"
                        putExtra(Intent.EXTRA_STREAM, imageUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(share, "شارك الصورة للبحث عن مصدرها"))
                }
            }
        )
    }

    private fun showResult(
        title: String,
        lines: List<String>,
        links: List<SearchLogic.SearchLink>,
        extra: (() -> Button)? = null
    ) {
        resultBox.removeAllViews()
        val card = card()
        card.addView(label(title, 18f, true, purple))
        for (line in lines) card.addView(label(line, 14f, false, muted))
        for (link in links) {
            card.addView(actionButton("🔗 ${link.label}") { openUrl(link.url) })
        }
        extra?.let { card.addView(it()) }
        if (lastReport.isNotBlank()) {
            card.addView(actionButton("نسخ تقرير النتائج") {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("تقرير كاشف المصدر", lastReport))
                toast("نُسخ التقرير")
            })
            card.addView(actionButton("مشاركة تقرير النتائج") {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "تقرير كاشف مصدر النص والصورة")
                    putExtra(Intent.EXTRA_TEXT, lastReport)
                }
                startActivity(Intent.createChooser(share, "شارك التقرير"))
            })
        }
        resultBox.addView(card)
        card.post { card.requestFocus() }
    }

    private fun prefs() = getSharedPreferences("source_finder", Context.MODE_PRIVATE)

    private fun saveHistory(kind: String, summary: String, payload: String) {
        val entry = listOf(nowLabel(), kind, summary.replace("\n", " "), payload.replace("\n", "\\n"))
            .joinToString("\t")
        val old = prefs().getString(KEY_HISTORY, "") ?: ""
        val entries = (listOf(entry) + old.lines().filter { it.isNotBlank() }).take(30)
        prefs().edit().putString(KEY_HISTORY, entries.joinToString("\n")).apply()
    }

    private fun showHistory() {
        val raw = prefs().getString(KEY_HISTORY, "") ?: ""
        val entries = raw.lines().filter { it.isNotBlank() }
        resultBox.removeAllViews()
        val card = card()
        card.addView(label("سجل البحوث (${entries.size})", 18f, true, purple))
        if (entries.isEmpty()) card.addView(label("لا بحوث محفوظة بعد.", 14f, false, muted))
        for (entry in entries) {
            val parts = entry.split("\t")
            val date = parts.getOrNull(0) ?: ""
            val kind = parts.getOrNull(1) ?: ""
            val summary = parts.getOrNull(2) ?: ""
            val payload = (parts.getOrNull(3) ?: "").replace("\\n", "\n")
            card.addView(actionButton("$date — $kind: ${summary.take(60)}") {
                when {
                    kind == "نص" && payload.isNotBlank() -> { textInput.setText(payload); searchText() }
                    kind == "صورة برابط" && payload.isNotBlank() -> { imageUrlInput.setText(payload); searchImage() }
                    else -> toast("هذا البحث صورة محلية، اختر الصورة مجددًا")
                }
            })
        }
        resultBox.addView(card)
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toast("لا يوجد تطبيق لفتح هذا الرابط")
        }
    }

    private fun nowLabel(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    companion object {
        private const val REQ_IMAGE = 41
        private const val KEY_HISTORY = "history"
    }
}
