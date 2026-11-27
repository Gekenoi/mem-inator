package com.example.memoinator_final_build

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

fun renderMeme(source: Bitmap, draft: Draft): Bitmap {
    val width = 1024
    val height = (width * source.height.toDouble() / source.width).toInt().coerceIn(512, 1536)
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawColor(Color.BLACK)
    val scale = minOf(width.toFloat()/source.width, height.toFloat()/source.height)
    val x = (width - source.width * scale)/2
    val y = (height - source.height * scale)/2
    canvas.drawBitmap(source, null, RectF(x, y, width-x, height-y), Paint(Paint.FILTER_BITMAP_FLAG))
    val pad = 38
    fun caption(text: String, bottom: Boolean) {
        if (text.isBlank()) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = width * draft.size / 100
            strokeJoin = Paint.Join.ROUND
        }
        fun layout() = StaticLayout.Builder.obtain(text, 0, text.length, paint, width - 2*pad)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build()
        var lines = layout()
        while (lines.height > height * .40 && paint.textSize > 2f) {
            paint.textSize *= .92f
            lines = layout()
        }
        canvas.save()
        canvas.translate(pad.toFloat(), if (bottom) (height-pad-lines.height).toFloat() else pad.toFloat())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = paint.textSize * .10f
        paint.color = Color.BLACK
        lines.draw(canvas)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        lines.draw(canvas)
        canvas.restore()
    }
    caption(draft.top, false)
    caption(draft.bottom, true)
    return output
}
@Composable
fun MemePreview(
    bitmap: Bitmap,
    modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height),
) {
    Image(bitmap.asImageBitmap(), "Предпросмотр мема", modifier, contentScale = ContentScale.Fit)
}
