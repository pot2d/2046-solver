package my.kcombo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class SwipeService : AccessibilityService() {
    companion object {
        @Volatile var instance: SwipeService? = null
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    /** dir: 0 atas, 1 kanan, 2 bawah, 3 kiri. Swipe berpusat di (x,y) sepanjang len piksel. */
    fun swipe(x: Float, y: Float, dir: Int, len: Float) {
        val h = len / 2
        val dx = when (dir) { 1 -> h; 3 -> -h; else -> 0f }
        val dy = when (dir) { 2 -> h; 0 -> -h; else -> 0f }
        val p = Path()
        p.moveTo(x - dx, y - dy)
        p.lineTo(x + dx, y + dy)
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, 140))
            .build()
        dispatchGesture(g, null, null)
    }
}
