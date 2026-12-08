package my.kcombo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager

class PlayService : Service() {
    companion object {
        @Volatile var running = false
        @Volatile var status = "Belum mula"
        const val STOP = "my.kcombo.STOP"
    }

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var proj: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var ir: ImageReader? = null
    private var br: BoardReader? = null
    private var last: IntArray? = null
    private var lastRes: BoardReader.Result? = null
    private var acted: IntArray? = null
    private var actedDir = -1
    private var actedAt = 0L
    private var stable = 0
    private var fails = 0
    private var noBoard = 0
    private var unknownTicks = 0
    private val banned = HashSet<Int>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { stopSelf(); return START_NOT_STICKY }
        if (running) return START_NOT_STICKY
        startFg()
        val code = intent?.getIntExtra("code", 0) ?: 0
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        thread = HandlerThread("kcombo").also { it.start() }
        val hd = Handler(thread!!.looper)
        handler = hd
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mp = mpm.getMediaProjection(code, data)
        proj = mp
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, hd)
        val dm = DisplayMetrics()
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(dm)
        val reader = ImageReader.newInstance(dm.widthPixels, dm.heightPixels, PixelFormat.RGBA_8888, 2)
        ir = reader
        vd = mp.createVirtualDisplay(
            "kcombo", dm.widthPixels, dm.heightPixels, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, hd
        )
        br = BoardReader(this)
        running = true
        status = "Berjalan. Buka game K-Combo."
        hd.postDelayed({ tick() }, 800)
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("kc", "K-Combo Auto", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, PlayService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE
        )
        @Suppress("DEPRECATION")
        val n = Notification.Builder(this, "kc")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("K-Combo Auto berjalan")
            .setContentText("Tekan Henti untuk berhenti")
            .addAction(Notification.Action.Builder(android.R.drawable.ic_delete, "Henti", stop).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, n)
    }

    private fun grab(): Bitmap? {
        val img = ir?.acquireLatestImage() ?: return null
        try {
            val pl = img.planes[0]
            val full = Bitmap.createBitmap(pl.rowStride / pl.pixelStride, img.height, Bitmap.Config.ARGB_8888)
            full.copyPixelsFromBuffer(pl.buffer)
            if (full.width == img.width) return full
            val cut = Bitmap.createBitmap(full, 0, 0, img.width, img.height)
            full.recycle()
            return cut
        } finally {
            img.close()
        }
    }

    private fun tick() {
        if (!running) return
        try { step() } catch (e: Exception) { status = "Ralat: " + e.message }
        handler?.postDelayed({ tick() }, 300)
    }

    private fun step() {
      val bmp = grab()
val res = if (bmp != null) {
    val r = try { br!!.read(bmp) } finally { bmp.recycle() }
    lastRes = r
    r
} else lastRes ?: return
        if (res == null) {
            last = null
            noBoard++
            status = "Papan tak jumpa. Buka game K-Combo."
            return
        }
        noBoard = 0
        var g = res.grid
        if (g.any { it < 0 }) {
            unknownTicks++
            stable = 0
            last = null
            status = "Menunggu animasi..."
            if (unknownTicks < 10) return
            g = IntArray(16) { if (res.grid[it] < 0) 11 else res.grid[it] }
        } else unknownTicks = 0
        status = "Papan: " + g.toList().chunked(4).joinToString(" / ") { it.joinToString(",") }
        val l = last
        if (l != null && l.contentEquals(g)) stable++ else stable = 0
        last = g
        if (stable < 1 || System.currentTimeMillis() - actedAt < 700) return

        val a = acted
        if (a != null && a.contentEquals(g)) { banned.add(actedDir); fails++ } else { banned.clear(); fails = 0 }
       if (fails > 12) { status = "Swipe tak berfungsi atau ada popup. Tutup popup jika ada."; fails = 0; acted = null; banned.clear(); actedAt = System.currentTimeMillis() + 3000; return }

        var mi = 0
        for (i in 1..15) if (g[i] > g[mi]) mi = i
        when (mi) { 0 -> Solver.setCorner(0); 3 -> Solver.setCorner(1); 12 -> Solver.setCorner(2); 15 -> Solver.setCorner(3) }

        val all = Solver.ranked(g)
        if (all.isEmpty()) { status = "Tiada langkah lagi. Mulakan game baharu, app akan sambung."; return }
        val ranked = all.filter { it !in banned }
        if (ranked.isEmpty()) { banned.clear(); return }
        val sv = SwipeService.instance
        if (sv == null) { status = "Accessibility belum aktif."; return }
        val d = ranked[0]
        sv.swipe(res.x0 + res.w / 2f, res.y0 + res.w / 2f, d, res.w * 0.4f)
        acted = g; actedDir = d; actedAt = System.currentTimeMillis(); stable = 0
    }

    override fun onDestroy() {
        running = false
        status = "Dihentikan"
        try { vd?.release() } catch (_: Exception) {}
        try { ir?.close() } catch (_: Exception) {}
        try { proj?.stop() } catch (_: Exception) {}
        thread?.quitSafely()
        super.onDestroy()
    }
}
