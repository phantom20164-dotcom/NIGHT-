package com.nightai.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager

class ScreenEyes(private val context: Context) {

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null

    fun start(resultCode: Int, data: Intent): Boolean {
        return try {
            val manager = context.getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = manager.getMediaProjection(resultCode, data)

            val metrics = context.resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels

            reader = ImageReader.newInstance(
                width,
                height,
                PixelFormat.RGBA_8888,
                2
            )

            projection?.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        stop()
                    }
                },
                null
            )

            display = projection?.createVirtualDisplay(
                "NIGHT_AI_SCREEN",
                width,
                height,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface,
                null,
                null
            )

            display != null
        } catch (e: Exception) {
            stop()
            false
        }
    }

    fun capture(): Bitmap? {
        return try {
            val image = reader?.acquireLatestImage() ?: return null

            image.use {
                val plane = it.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride *
                    it.width

                val fullBitmap = Bitmap.createBitmap(
                    it.width + rowPadding / pixelStride,
                    it.height,
                    Bitmap.Config.ARGB_8888
                )

                fullBitmap.copyPixelsFromBuffer(buffer)

                val result = Bitmap.createBitmap(
                    fullBitmap,
                    0,
                    0,
                    it.width,
                    it.height
                )

                fullBitmap.recycle()
                result
            }
        } catch (e: Exception) {
            null
        }
    }

    fun stop() {
        display?.release()
        display = null

        reader?.close()
        reader = null

        projection?.stop()
        projection = null
    }
}
