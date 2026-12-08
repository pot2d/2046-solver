package my.kcombo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Baca papan 4x4 K-Combo dari screenshot. Hasil: 0 kosong, 1..9 tahap, -1 tak pasti (sedang animasi). */
class BoardReader(ctx: Context) {
    class Result(val grid: IntArray, val x0: Int, val y0: Int, val w: Int)

    private val tpl: Array<IntArray>

    init {
        val sheet = ctx.assets.open("templates.png").use { BitmapFactory.decodeStream(it) }
        tpl = Array(11) { i ->
            val a = IntArray(24 * 24)
            sheet.getPixels(a, 0, 24, i * 24, 0, 24, 24)
            IntArray(24 * 24 * 3) { q ->
                val p = a[q / 3]
                when (q % 3) { 0 -> (p shr 16) and 255; 1 -> (p shr 8) and 255; else -> p and 255 }
            }
        }
    }

    private fun red(p: Int): Boolean {
        val r = (p shr 16) and 255
        val g = (p shr 8) and 255
        val b = p and 255
        return r > 215 && g < 110 && b < 110
    }

    private fun sample(px: IntArray, w: Int, h: Int, cx: Double, cy: Double, half: Double): IntArray {
        val out = IntArray(24 * 24 * 3)
        val sx = cx - half
        val sy = cy - half
        val step = 2 * half / 24
        for (j in 0 until 24) for (i in 0 until 24) {
            val xs = (sx + i * step).toInt().coerceIn(0, w - 1)
            val xe = maxOf(xs + 1, (sx + (i + 1) * step).toInt()).coerceAtMost(w)
            val ys = (sy + j * step).toInt().coerceIn(0, h - 1)
            val ye = maxOf(ys + 1, (sy + (j + 1) * step).toInt()).coerceAtMost(h)
            var sr = 0; var sg = 0; var sb = 0; var n = 0
            for (yy in ys until ye) for (xx in xs until xe) {
                val p = px[yy * w + xx]
                sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255; n++
            }
            val k = (j * 24 + i) * 3
            out[k] = sr / n; out[k + 1] = sg / n; out[k + 2] = sb / n
        }
        return out
    }

    fun read(bmp: Bitmap): Result? {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        var bestLen = 0
        var bestX = 0
        var y = 0
        while (y < h) {
            val o = y * w
            var x = 0
            while (x < w) {
                if (red(px[o + x])) {
                    val s = x
                    while (x < w && red(px[o + x])) x++
                    if (x - s > bestLen) { bestLen = x - s; bestX = s }
                } else x++
            }
            y += 2
        }
        if (bestLen < w / 3) return null
        var y0 = -1
        for (yy in 0 until h) {
            var c = 0
            val o = yy * w
            for (xx in bestX until bestX + bestLen) if (red(px[o + xx])) c++
            if (c > bestLen / 2) { y0 = yy; break }
        }
        if (y0 < 0 || y0 + bestLen > h) return null
        val grid = IntArray(16)
        val half = 0.075 * bestLen
        for (r in 0..3) for (c in 0..3) {
            val cx = (0.1515 + 0.2318 * c) * bestLen + bestX
            val cy = (0.1533 + 0.2263 * r) * bestLen + y0
            val s = sample(px, w, h, cx, cy, half)
            var mr = 0L; var mg = 0L; var mb = 0L
            for (q in 0 until 576) { mr += s[q * 3]; mg += s[q * 3 + 1]; mb += s[q * 3 + 2] }
            mr /= 576; mg /= 576; mb /= 576
            if (Math.abs(mr - 196) + Math.abs(mg - 45) + Math.abs(mb - 46) < 40) { grid[r * 4 + c] = 0; continue }
            var best = Double.MAX_VALUE
            var bi = -1
            for (t in 0..10) {
                var d = 0.0
                val tp = tpl[t]
                for (q in 0 until 1728) { val e = (s[q] - tp[q]).toDouble(); d += e * e }
                d /= 1728
                if (d < best) { best = d; bi = t }
            }
            grid[r * 4 + c] = if (best > 3500) -1 else bi + 1
        }
        return Result(grid, bestX, y0, bestLen)
    }
}
