package my.kcombo

/** Expectimax untuk game gaya 2048. Tile = tahap 1..N (0 = kosong). Arah: 0 atas, 1 kanan, 2 bawah, 3 kiri. */
object Solver {
    private val L = Array(4) { d ->
        Array(4) { k ->
            IntArray(4) { j ->
                when (d) {
                    3 -> k * 4 + j
                    1 -> k * 4 + (3 - j)
                    0 -> j * 4 + k
                    else -> (3 - j) * 4 + k
                }
            }
        }
    }
    private val W = DoubleArray(16)
    private val rk = arrayOf(
        intArrayOf(15, 14, 13, 12), intArrayOf(8, 9, 10, 11),
        intArrayOf(7, 6, 5, 4), intArrayOf(0, 1, 2, 3)
    )

    init { setCorner(3) }

    /** 0 kiri-atas, 1 kanan-atas, 2 kiri-bawah, 3 kanan-bawah */
    fun setCorner(c: Int) {
        val bottom = c >= 2
        val right = c % 2 == 1
        for (r in 0..3) for (k in 0..3) {
            val rr = if (bottom) 3 - r else r
            val cc = if (right) 3 - k else k
            W[r * 4 + k] = Math.pow(1.7, (rk[rr][cc] - 15).toDouble())
        }
    }

    fun move(b: IntArray, d: Int): IntArray? {
        val o = b.copyOf()
        var mv = false
        val tmp = IntArray(4)
        for (l in L[d]) {
            var n = 0
            for (i in l) if (b[i] != 0) tmp[n++] = b[i]
            val r = IntArray(4)
            var m = 0
            var k = 0
            while (k < n) {
                if (k + 1 < n && tmp[k] == tmp[k + 1]) { r[m++] = tmp[k] + 1; k += 2 } else { r[m++] = tmp[k]; k++ }
            }
            for (q in 0..3) {
                if (o[l[q]] != r[q]) mv = true
                o[l[q]] = r[q]
            }
        }
        return if (mv) o else null
    }

    private fun heur(b: IntArray): Double {
        var s = 0.0
        var e = 0
        var mx = 0
        for (i in 0..15) {
            val v = b[i]
            if (v != 0) { s += (1 shl v) * W[i]; if (v > mx) mx = v } else e++
        }
        var m = 0.0
        for (r in 0..3) for (c in 0..3) {
            val i = r * 4 + c
            val v = b[i]
            if (v == 0) continue
            if (c < 3 && b[i + 1] == v) m += (1 shl v)
            if (r < 3 && b[i + 4] == v) m += (1 shl v)
        }
        return s + e * (1 shl mx) * 0.12 + m * 0.15
    }

    private fun node(b: IntArray, dep: Int): Double {
        if (dep <= 0) return heur(b)
        var best = -1e7
        for (d in 0..3) {
            val m = move(b, d) ?: continue
            val v = chance(m, dep)
            if (v > best) best = v
        }
        return best
    }

    private fun chance(b: IntArray, dep: Int): Double {
        val em = ArrayList<Int>()
        for (i in 0..15) if (b[i] == 0) em.add(i)
        if (em.isEmpty()) return node(b, dep - 1)
        val step = maxOf(1, (em.size + 5) / 6)
        var sum = 0.0
        var n = 0
        var k = 0
        while (k < em.size) {
            val i = em[k]
            n++
            for (t in 1..2) {
                val p = if (t == 1) 0.85 else 0.15
                val nb = b.copyOf()
                nb[i] = t
                sum += p * node(nb, dep - 1)
            }
            k += step
        }
        return sum / n
    }

    /** Arah sah disusun dari terbaik ke terburuk. */
    fun ranked(b: IntArray): List<Int> {
        val e = b.count { it == 0 }
        val dep = if (e >= 7) 2 else if (e >= 4) 3 else 4
        val sc = ArrayList<Pair<Int, Double>>()
        for (d in 0..3) {
            val m = move(b, d) ?: continue
            sc.add(Pair(d, chance(m, dep)))
        }
        return sc.sortedByDescending { it.second }.map { it.first }
    }
}
