package com.qian.jianyin

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.OutputStream

// Never expose signed playback URLs or local file paths.
internal fun Song.publicSongLink(): String? {
    if (isLocal || source == SongSource.LOCAL) return null
    val video = parentBvid.ifBlank { bvid }.ifBlank { id.substringBefore('_') }
    return when {
        video.matches(Regex("BV[0-9A-Za-z]{10}")) ->
            "https://www.bilibili.com/video/$video" + if (pageIndex > 0) "?p=$pageIndex" else ""
        source == SongSource.QQ && id.matches(Regex("[A-Za-z0-9]{14}")) ->
            "https://y.qq.com/n/ryqq/songDetail/$id"
        source == SongSource.NETEASE && !isBiliVideo && id.matches(Regex("[1-9][0-9]{0,18}")) ->
            "https://music.163.com/song?id=$id"
        else -> null
    }
}

internal data class CardColors(val name: String, val paper: Int, val ink: Int)

internal val cardThemes = listOf(
    CardColors("莓红", 0xff981c30.toInt(), 0xffffc1ca.toInt()),
    CardColors("蜜桃", 0xffffd7d3.toInt(), 0xff822d40.toInt()),
    CardColors("奶油", 0xfffff2d9.toInt(), 0xff664327.toInt()),
    CardColors("薄荷", 0xffccece0.toInt(), 0xff155349.toInt()),
    CardColors("雾蓝", 0xffdce7ff.toInt(), 0xff253e74.toInt()),
    CardColors("夜色", 0xff171922.toInt(), 0xffe6e5ff.toInt())
)

internal fun drawSongCard(
    song: Song, cover: Bitmap?, lyrics: String, colors: CardColors, link: String?
): Bitmap {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.ink
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    val poster = lyrics.isBlank() && cover != null
    val body = lyrics.ifBlank { song.name.take(240) }
    fun layout(size: Float): StaticLayout {
        paint.textSize = size
        return StaticLayout.Builder.obtain(body, 0, body.length, paint, 908)
            .setIncludePad(false).setLineSpacing(10f, 1f).build()
    }
    var size = 104f
    var lines = layout(size)
    while (lines.height > 770 && size > 44f) {
        size -= 4f
        lines = layout(size)
    }
    val height = if (poster) 1600 else maxOf(1372, lines.height + 650)
    val bitmap = Bitmap.createBitmap(1080, height, Bitmap.Config.ARGB_8888)
    with(Canvas(bitmap)) {
        drawColor(colors.paper)
        if (!poster) {
            save()
            translate(86f, 394f)
            lines.draw(this)
            restore()
        }
        val tile = if (poster) RectF(86f, 386f, 994f, 1294f) else RectF(86f, 86f, 230f, 230f)
        if (cover != null) {
            save()
            clipPath(Path().apply { addRoundRect(tile, 24f, 24f, Path.Direction.CW) })
            val x = (cover.width - minOf(cover.width, cover.height)) / 2
            val y = (cover.height - minOf(cover.width, cover.height)) / 2
            drawBitmap(cover, Rect(x, y, cover.width - x, cover.height - y), tile, Paint(Paint.FILTER_BITMAP_FLAG))
            restore()
        } else {
            paint.alpha = 36
            drawRoundRect(tile, 24f, 24f, paint)
            paint.alpha = 255
            paint.textSize = 74f
            drawText("♫", 120f, 184f, paint)
        }
        val titleX = if (poster) 86f else 260f
        val available = 994f - titleX
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 52f
        drawText(TextUtils.ellipsize(song.name, paint, available, TextUtils.TruncateAt.END).toString(), titleX, 144f, paint)
        paint.alpha = 185
        paint.textSize = 42f
        drawText(TextUtils.ellipsize(song.artist, paint, available, TextUtils.TruncateAt.END).toString(), titleX, 211f, paint)
        paint.alpha = 75
        paint.strokeWidth = 2f
        paint.pathEffect = DashPathEffect(floatArrayOf(6f, 7f), 0f)
        drawLine(86f, 314f, 994f, 314f, paint)
        paint.pathEffect = null
        paint.alpha = 185
        paint.typeface = Typeface.DEFAULT_BOLD
        drawText("♫  简音", 86f, height - 91f, paint)
        if (link != null) {
            val qr = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 0, 0)
            val unit = 180 / qr.width
            val side = qr.width * unit
            val left = 994f - side
            val top = height - 86f - side
            val dark = Color.luminance(colors.paper) < Color.luminance(colors.ink)
            paint.color = if (dark) colors.ink else colors.paper
            drawRect(left, top, 994f, height - 86f, paint)
            paint.color = if (dark) colors.paper else colors.ink
            for (y in 0 until qr.height) for (x in 0 until qr.width) {
                if (qr[x, y]) drawRect(left + x * unit, top + y * unit,
                    left + (x + 1) * unit, top + (y + 1) * unit, paint)
            }
        }
    }
    return bitmap
}

private fun Bitmap.writePng(stream: OutputStream) = stream.use {
    check(compress(Bitmap.CompressFormat.PNG, 100, it))
}

internal fun Context.saveCard(bitmap: Bitmap) {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "简音_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/简音")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
    try {
        bitmap.writePng(checkNotNull(contentResolver.openOutputStream(uri)))
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        check(contentResolver.update(uri, values, null, null) == 1)
    } catch (error: Exception) {
        contentResolver.delete(uri, null, null)
        throw error
    }
}

internal fun Context.cacheCard(bitmap: Bitmap): Uri {
    val dir = File(cacheDir, "song-cards").apply { mkdirs() }
    dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86400000L }
        ?.forEach { it.delete() }
    val file = File.createTempFile("jianyin-", ".png", dir)
    bitmap.writePng(file.outputStream())
    return FileProvider.getUriForFile(this, "$packageName.songcards", file)
}

internal fun Context.sendSong(text: String? = null, image: Uri? = null) {
    val send = Intent(Intent.ACTION_SEND).apply {
        if (image == null) {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        } else {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, image)
            clipData = ClipData.newRawUri("简音", image)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    startActivity(Intent.createChooser(send, "分享歌曲"))
}
