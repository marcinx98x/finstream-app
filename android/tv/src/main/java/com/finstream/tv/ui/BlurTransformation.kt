package com.finstream.tv.ui

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.max
import kotlin.math.min

class BlurTransformation(
    private val radius: Float = 25f,
    private val sampling: Float = 2f,
) : Transformation() {
    override val cacheKey: String = "BlurTransformation(radius=$radius,sampling=$sampling)"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val scale = 1f / sampling.coerceAtLeast(1f)
        val width = max(1, (input.width * scale).toInt())
        val height = max(1, (input.height * scale).toInt())
        val scaled = Bitmap.createScaledBitmap(input, width, height, true)
        val blurred = stackBlur(scaled, radius.toInt().coerceIn(1, 50))
        if (scaled !== input && scaled !== blurred) {
            scaled.recycle()
        }
        return if (blurred.width == input.width && blurred.height == input.height) {
            blurred
        } else {
            Bitmap.createScaledBitmap(blurred, input.width, input.height, true).also {
                if (blurred !== input) blurred.recycle()
            }
        }
    }
}

private fun stackBlur(source: Bitmap, radius: Int): Bitmap {
    val bitmap = source.copy(Bitmap.Config.ARGB_8888, true)
    if (radius < 1) return bitmap

    val w = bitmap.width
    val h = bitmap.height
    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)

    val wm = w - 1
    val hm = h - 1
    val div = radius + radius + 1
    val r = IntArray(w * h)
    val g = IntArray(w * h)
    val b = IntArray(w * h)
    var rsum: Int
    var gsum: Int
    var bsum: Int
    var x: Int
    var y: Int
    var i: Int
    var p: Int
    var yp: Int
    var yi: Int
    val vmin = IntArray(max(w, h))

    val divsum = div + 1 shr 1
    val dv = IntArray(256 * divsum)
    i = 0
    while (i < 256 * divsum) {
        dv[i] = i / divsum
        i++
    }

    yi = 0
    y = 0
    while (y < h) {
        bsum = 0
        gsum = bsum
        rsum = gsum
        for (i in -radius..radius) {
            p = pix[yi + min(wm, max(i, 0))]
            rsum += p shr 16 and 0xFF
            gsum += p shr 8 and 0xFF
            bsum += p and 0xFF
        }
        x = 0
        while (x < w) {
            r[yi] = dv[rsum]
            g[yi] = dv[gsum]
            b[yi] = dv[bsum]
            if (y == 0) vmin[x] = min(x + radius + 1, wm)
            p = pix[yi + vmin[x]]
            rsum += (p shr 16 and 0xFF) - (pix[yi + max(x - radius, 0)] shr 16 and 0xFF)
            gsum += (p shr 8 and 0xFF) - (pix[yi + max(x - radius, 0)] shr 8 and 0xFF)
            bsum += (p and 0xFF) - (pix[yi + max(x - radius, 0)] and 0xFF)
            yi++
            x++
        }
        y++
    }

    yi = 0
    x = 0
    while (x < w) {
        rsum = 0
        gsum = 0
        bsum = 0
        yp = -radius * w
        for (i in -radius..radius) {
            yi = max(0, yp) + x
            rsum += r[yi]
            gsum += g[yi]
            bsum += b[yi]
            yp += w
        }
        yi = x
        y = 0
        while (y < h) {
            pix[yi] = -0x1000000 and pix[yi] or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
            if (x == 0) vmin[y] = min(y + radius + 1, hm) * w
            p = x + vmin[y]
            rsum += r[p] - r[x + max(y - radius, 0) * w]
            gsum += g[p] - g[x + max(y - radius, 0) * w]
            bsum += b[p] - b[x + max(y - radius, 0) * w]
            yi += w
            y++
        }
        x++
    }

    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    return bitmap
}
