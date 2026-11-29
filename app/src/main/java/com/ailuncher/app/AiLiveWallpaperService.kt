package com.ailuncher.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.max
import kotlin.math.sin

/** خلفية حية: تعرض اللوحة المختارة في اللانشر بحركة سينمائية بطيئة وغبار ذهبي. */
class AiLiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = ArtEngine()

    private inner class ArtEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val matrix = Matrix()
        private val started = System.currentTimeMillis()
        private val rnd = java.util.Random(7)
        private val n = 36
        private val px = FloatArray(n) { rnd.nextFloat() }
        private val py = FloatArray(n) { rnd.nextFloat() }
        private val pr = FloatArray(n) { 0.8f + rnd.nextFloat() * 2.2f }
        private val ps = FloatArray(n) { 0.012f + rnd.nextFloat() * 0.03f }
        private val pp = FloatArray(n) { rnd.nextFloat() * 6.28f }
        private var bmp: Bitmap? = null
        private var loaded = -1
        private var w = 0
        private var h = 0
        private var visibleNow = false
        private val frame = object : Runnable {
            override fun run() {
                if (!visibleNow) return
                drawFrame()
                handler.postDelayed(this, 40L)
            }
        }

        private fun loadArt() {
            val idx = getSharedPreferences("ai_luncher_v3", MODE_PRIVATE).getInt("art", ARTS.lastIndex).coerceIn(0, ARTS.lastIndex)
            if (idx == loaded && bmp != null) return
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, ARTS[idx].res, bounds)
            var sample = 1
            while (w > 0 && bounds.outWidth / (sample * 2) >= w) sample *= 2
            bmp = BitmapFactory.decodeResource(resources, ARTS[idx].res, BitmapFactory.Options().apply { inSampleSize = sample })
            loaded = idx
        }

        override fun onVisibilityChanged(visible: Boolean) {
            visibleNow = visible
            handler.removeCallbacks(frame)
            if (visible) { loadArt(); handler.post(frame) }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            w = width; h = height
            loadArt()
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visibleNow = false
            handler.removeCallbacks(frame)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visibleNow = false
            handler.removeCallbacks(frame)
            bmp = null
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                val b = bmp ?: return
                val cw = canvas.width.toFloat(); val ch = canvas.height.toFloat()
                val t = (System.currentTimeMillis() - started) / 1000f
                val zoom = 1.10f + 0.05f * sin(t * 0.13f)
                val scale = max(cw / b.width, ch / b.height) * zoom
                val dx = (cw - b.width * scale) / 2f + sin(t * 0.21f) * cw * 0.015f
                val dy = (ch - b.height * scale) / 2f + sin(t * 0.17f + 1f) * ch * 0.012f
                canvas.drawColor(Color.BLACK)
                matrix.setScale(scale, scale); matrix.postTranslate(dx, dy)
                canvas.drawBitmap(b, matrix, paint)
                canvas.drawColor(Color.argb(60, 0, 0, 0))
                val density = resources.displayMetrics.density
                for (i in 0 until n) {
                    val y = (((py[i] - t * ps[i]) % 1f) + 1f) % 1f
                    val x = px[i] + 0.018f * sin(t * 0.6f + pp[i])
                    val a = 0.18f + 0.6f * (0.5f + 0.5f * sin(t * 1.3f + pp[i]))
                    dustPaint.color = Color.argb((a * 190).toInt(), 255, 224, 150)
                    canvas.drawCircle(x * cw, y * ch, pr[i] * density, dustPaint)
                }
            } catch (_: Exception) {
            } finally {
                if (canvas != null) try { holder.unlockCanvasAndPost(canvas) } catch (_: Exception) { }
            }
        }
    }
}
