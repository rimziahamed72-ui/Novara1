package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScreenCaptureState(
    val isCapturing: Boolean = false,
    val statusText: String = "Stopped",
    val frameCount: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val samplingIntervalMs: Long = 2000L,
    val lastCapturedAt: Long = 0L,
    val lastFrame: Bitmap? = null,
    val errorMessage: String? = null
)

object ScreenCaptureManager {
    private const val TAG = "ScreenCaptureManager"

    private val _state = MutableStateFlow(ScreenCaptureState())
    val state: StateFlow<ScreenCaptureState> = _state.asStateFlow()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null
    private var lastSampledTime = 0L
    private var forceNextFrame = false

    fun updateSamplingInterval(intervalMs: Long) {
        val clamped = intervalMs.coerceIn(500L, 15_000L)
        _state.value = _state.value.copy(samplingIntervalMs = clamped)
    }

    fun requestImmediateCapture() {
        forceNextFrame = true
    }

    private val lock = Any()

    @SuppressLint("WrongConstant")
    fun startProjection(context: Context, resultCode: Int, data: Intent) {
        synchronized(lock) {
        stopProjection()
        try {
            val projectionManager = context.getSystemService(MediaProjectionManager::class.java)
            val projection = projectionManager.getMediaProjection(resultCode, data)
            if (projection == null) {
                _state.value = _state.value.copy(
                    isCapturing = false,
                    statusText = "Authorization failed",
                    errorMessage = "MediaProjection returned null."
                )
                return@synchronized
            }

            val displayManager = context.getSystemService(DisplayManager::class.java)
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display?.getRealMetrics(metrics)
            val rawW = if (metrics.widthPixels > 0) metrics.widthPixels else 720
            val rawH = if (metrics.heightPixels > 0) metrics.heightPixels else 1280
            val scale = if (rawW > 720) 720f / rawW else 1f
            val captureW = (rawW * scale).toInt().coerceAtLeast(360)
            val captureH = (rawH * scale).toInt().coerceAtLeast(640)
            val density = metrics.densityDpi.coerceAtLeast(160)

            val thread = HandlerThread("NovaraScreenCapture").apply { start() }
            val bgHandler = Handler(thread.looper)
            handlerThread = thread
            handler = bgHandler

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.d(TAG, "MediaProjection stopped by system")
                    stopProjection()
                }
            }, bgHandler)

            val reader = ImageReader.newInstance(captureW, captureH, PixelFormat.RGBA_8888, 2)
            reader.setOnImageAvailableListener({ ir ->
                val image = try {
                    ir.acquireLatestImage()
                } catch (e: Exception) {
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    val now = System.currentTimeMillis()
                    val interval = _state.value.samplingIntervalMs
                    if (!forceNextFrame && now - lastSampledTime < interval) {
                        return@setOnImageAvailableListener
                    }
                    forceNextFrame = false
                    lastSampledTime = now

                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    if (pixelStride <= 0 || image.width <= 0 || image.height <= 0) {
                        return@setOnImageAvailableListener
                    }
                    val rowPadding = (rowStride - pixelStride * image.width).coerceAtLeast(0)

                    val fullBitmap = Bitmap.createBitmap(
                        image.width + rowPadding / pixelStride,
                        image.height,
                        Bitmap.Config.ARGB_8888
                    )
                    fullBitmap.copyPixelsFromBuffer(buffer)
                    val cropped = if (rowPadding > 0) {
                        Bitmap.createBitmap(fullBitmap, 0, 0, image.width, image.height).also {
                            fullBitmap.recycle()
                        }
                    } else {
                        fullBitmap
                    }

                    _state.value = _state.value.copy(
                        isCapturing = true,
                        statusText = "Live capture active",
                        frameCount = _state.value.frameCount + 1,
                        width = image.width,
                        height = image.height,
                        lastCapturedAt = now,
                        lastFrame = cropped,
                        errorMessage = null
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Frame processing failed", e)
                } finally {
                    image.close()
                }
            }, bgHandler)

            val vd = projection.createVirtualDisplay(
                "NovaraScreenAwareness",
                captureW,
                captureH,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                bgHandler
            )

            mediaProjection = projection
            imageReader = reader
            virtualDisplay = vd
            _state.value = ScreenCaptureState(
                isCapturing = true,
                statusText = "Live capture active",
                width = captureW,
                height = captureH,
                samplingIntervalMs = _state.value.samplingIntervalMs
            )
            Log.d(TAG, "Screen capture started: ${captureW}x${captureH}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            _state.value = _state.value.copy(
                isCapturing = false,
                statusText = "Failed to start",
                errorMessage = e.localizedMessage ?: "Screen capture failed."
            )
        }
        }
    }

    fun stopProjection() {
        synchronized(lock) {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {}
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) {}
        imageReader = null

        try {
            mediaProjection?.stop()
        } catch (_: Exception) {}
        mediaProjection = null

        try {
            handlerThread?.quitSafely()
        } catch (_: Exception) {}
        handlerThread = null
        handler = null

        val prev = _state.value
        _state.value = prev.copy(
            isCapturing = false,
            statusText = "Stopped",
            errorMessage = null
        )
        }
    }
}
