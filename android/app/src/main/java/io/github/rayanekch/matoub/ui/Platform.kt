package io.github.rayanekch.matoub.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import java.io.ByteArrayOutputStream

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareText(context: Context, chooserTitle: String, text: String, subject: String? = null) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        if (!subject.isNullOrBlank()) {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TITLE, subject)
        }
    }
    try {
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        copyToClipboard(context, chooserTitle, text)
    }
}

fun shareUrl(context: Context, chooserTitle: String, url: String, title: String? = null, prefix: String = "") {
    val text = if (prefix.isBlank()) url else "$prefix\n$url"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
    }
    try {
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        copyToClipboard(context, chooserTitle, url)
    }
}

fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        // No browser installed; nothing sensible to do.
    }
}

fun safeShareName(name: String): String {
    val cleaned = name.replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-', '.', '_')
    return cleaned.ifBlank { "matoub-lounes" }
}

/** Writes [bytes] to the app cache and shares it as a real file attachment (quote cards, PNG exports). */
fun shareBytesFile(
    context: Context,
    chooserTitle: String,
    filename: String,
    mime: String,
    bytes: ByteArray,
    text: String? = null,
    subject: String? = null,
): Boolean {
    return try {
        val dir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
        val file = java.io.File(dir, safeShareName(filename))
        file.writeBytes(bytes)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!text.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, text)
            if (!subject.isNullOrBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TITLE, subject)
            }
            clipData = ClipData.newUri(context.contentResolver, safeShareName(filename), uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        if (!text.isNullOrBlank()) {
            shareText(context, chooserTitle, text, subject)
            true
        } else {
            false
        }
    }
}

/** Site card text: « quote » / — attribution / link. */
fun quotePlainText(songTitle: String, albumTitle: String, albumYear: Int, text: String, url: String): String {
    val album = albumTitle + (if (albumYear > 0) ", $albumYear" else "")
    return "« $text »\n— Matoub Lounès — $songTitle ($album)\n$url"
}

/**
 * Reproduces the site's 1080×1080 quote card so PNG download/share works offline on Android.
 */
fun renderQuoteBitmap(
    songTitle: String,
    albumTitle: String,
    albumYear: Int,
    text: String,
    timeSec: Int,
    palette: AppColors,
    host: String = "rayanekch.github.io/matoub-player",
): Bitmap {
    val w = 1080
    val h = 1080
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bg = palette.bg.toArgb()
    val fg = palette.fg.toArgb()
    val accent = palette.accent.toArgb()
    val muted = palette.muted.toArgb()
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted }
    val bgPaint = Paint().apply { color = bg }
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
    accentPaint.alpha = (0.18f * 255).toInt()
    c.drawCircle(w * 0.86f, h * 0.1f, 430f, accentPaint)
    accentPaint.alpha = (0.10f * 255).toInt()
    c.drawCircle(w * 0.05f, h * 0.95f, 360f, accentPaint)
    accentPaint.alpha = 255

    c.drawRect(96f, 128f, 192f, 136f, accentPaint)
    fgPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
    fgPaint.textSize = 30f
    c.drawText("MATOUB LOUNÈS", 96f, 186f, fgPaint)
    accentPaint.typeface = Typeface.create("serif", Typeface.BOLD)
    accentPaint.textSize = 160f
    c.drawText("«", 74f, 348f, accentPaint)

    val maxW = w - 192f - 12f
    val sources = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text.trim()) }
    val weightFace = Typeface.create("sans-serif", Typeface.BOLD)

    fun wrap(paint: Paint, str: String, maxWidth: Float): List<String> {
        val words = str.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val lines = ArrayList<String>()
        var cur = ""
        for (word in words) {
            val test = if (cur.isEmpty()) word else "$cur $word"
            if (cur.isNotEmpty() && paint.measureText(test) > maxWidth) {
                lines.add(cur)
                cur = word
            } else {
                cur = test
            }
        }
        if (cur.isNotEmpty()) lines.add(cur)
        return lines
    }

    data class DrawLine(val text: String, val gapBefore: Boolean)
    var size = 76f
    var laidOut = emptyList<DrawLine>()
    var totalH = 0f
    fun layout(s: Float) {
        fgPaint.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL).takeIf { it != null } ?: weightFace
        fgPaint.textSize = s
        val lines = ArrayList<DrawLine>()
        sources.forEachIndexed { idx, src ->
            var str = src
            if (idx == 0) str = "« $str"
            if (idx == sources.lastIndex) str = "$str »"
            wrap(fgPaint, str, maxW).forEachIndexed { j, ln ->
                lines.add(DrawLine(ln, j == 0 && idx > 0))
            }
        }
        laidOut = lines
        totalH = lines.sumOf { (s * 1.26f).toDouble() + (if (it.gapBefore) s * 0.3f else 0f).toDouble() }.toFloat()
    }
    while (size > 20f) {
        layout(size)
        if (totalH <= 500f) break
        size -= 4f
    }
    layout(size)
    if (totalH > 500f) {
        var used = 0f
        val kept = ArrayList<DrawLine>()
        for (ln in laidOut) {
            val lh = size * 1.26f + (if (ln.gapBefore) size * 0.3f else 0f)
            if (used + lh > 500f) break
            kept.add(ln)
            used += lh
        }
        if (kept.isNotEmpty()) {
            val last = kept.last()
            kept[kept.lastIndex] = last.copy(text = last.text.replace(Regex("\\s+$"), "") + " …")
            laidOut = kept
            totalH = kept.sumOf { (size * 1.26f).toDouble() + (if (it.gapBefore) size * 0.3f else 0f).toDouble() }.toFloat()
        }
    }
    fgPaint.color = fg
    fgPaint.textSize = size
    fgPaint.typeface = weightFace
    val lineH = size * 1.26f
    var y = maxOf(326f, 320f + (500f - totalH) / 2f)
    val baselineInitial = y + size * 0.82f
    var baseline = baselineInitial
    for (ln in laidOut) {
        if (ln.gapBefore) {
            y += lineH * 0.3f
            baseline += lineH * 0.3f
        }
        c.drawText(ln.text, 96f, baseline, fgPaint)
        y += lineH
        baseline += lineH
    }
    c.drawRect(96f, h - 246f, w - 96f, h - 244f, accentPaint)
    fgPaint.color = fg
    fgPaint.typeface = weightFace
    fgPaint.textSize = 36f
    val albumMeta = albumTitle + (if (albumYear > 0) " · $albumYear" else "")
    val attr = "$songTitle · $albumMeta"
    c.drawText(fitText(fgPaint, attr, w - 192f), 96f, h - 184f, fgPaint)
    mutedPaint.typeface = weightFace
    mutedPaint.textSize = 28f
    val hostLine = (if (timeSec > 0) "${fmtTimeSec(timeSec)}  ·  " else "") + host
    c.drawText(fitText(mutedPaint, hostLine, w - 192f), 96f, h - 134f, mutedPaint)
    return bmp
}

private fun fitText(paint: Paint, text: String, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var s = text
    while (s.length > 2 && paint.measureText(s) > maxWidth) {
        s = s.dropLast(2).trimEnd() + "…"
    }
    return s
}

fun Bitmap.toPngBytes(): ByteArray {
    val out = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.PNG, 100, out)
    return out.toByteArray()
}
