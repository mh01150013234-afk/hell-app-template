package com.hellbuilder.app

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// One-shot JPEG capture with Camera2, no preview surface.
//
// Every way this can fail now records why in lastError, because the phone only
// ever showed "no photo" and that hid four different failures: the camera could
// not be opened, the session could not be configured, the capture request was
// rejected, or the frame never arrived. The output size is taken from what the
// camera actually supports instead of a hardcoded 1280x720, which some sensors
// do not offer.
object CameraStill {
    @Volatile var lastError: String = ""

    fun capture(context: Context, manager: CameraManager, cameraId: String): ByteArray? {
        lastError = ""
        val thread = HandlerThread("hell-camera")
        thread.start()
        val handler = Handler(thread.looper)
        val latch = CountDownLatch(1)
        var result: ByteArray? = null
        var device: CameraDevice? = null
        var reader: ImageReader? = null
        var stage = "open"
        try {
            val size = pickSize(manager, cameraId)
            reader = ImageReader.newInstance(size.first, size.second, ImageFormat.JPEG, 2)
            reader.setOnImageAvailableListener({ r ->
                try {
                    val image = r.acquireLatestImage()
                    val buf = image.planes[0].buffer
                    val arr = ByteArray(buf.remaining())
                    buf.get(arr)
                    result = arr
                    image.close()
                } catch (e: Exception) {
                    lastError = "read image: " + (e.message ?: "")
                } finally {
                    latch.countDown()
                }
            }, handler)
            val surface = reader.surface
            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    device = camera
                    stage = "session"
                    try {
                        camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(session: CameraCaptureSession) {
                                stage = "capture"
                                try {
                                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                    req.addTarget(surface)
                                    setQuietly(req, CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                    setQuietly(req, CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                    setQuietly(req, CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                    setQuietly(req, CaptureRequest.JPEG_ORIENTATION, 90)
                                    session.capture(req.build(), object : CameraCaptureSession.CaptureCallback() {
                                        override fun onCaptureFailed(session: CameraCaptureSession, request: CaptureRequest, failure: CaptureFailure) {
                                            lastError = "capture failed: " + failure.reason
                                            latch.countDown()
                                        }
                                    }, handler)
                                } catch (e: Exception) {
                                    lastError = "request: " + (e.message ?: "")
                                    latch.countDown()
                                }
                            }

                            override fun onConfigureFailed(session: CameraCaptureSession) {
                                lastError = "session configure failed"
                                latch.countDown()
                            }
                        }, handler)
                    } catch (e: Exception) {
                        lastError = "create session: " + (e.message ?: "")
                        latch.countDown()
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    lastError = "camera disconnected"
                    latch.countDown()
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    lastError = "open error " + error
                    latch.countDown()
                }
            }, handler)
            if (!latch.await(15, TimeUnit.SECONDS) && lastError.isEmpty()) {
                lastError = "timeout at " + stage
            }
        } catch (e: Exception) {
            lastError = "exception at " + stage + ": " + e.javaClass.simpleName + " " + (e.message ?: "")
            return null
        } finally {
            try { device?.close() } catch (e: Exception) {}
            try { reader?.close() } catch (e: Exception) {}
            thread.quitSafely()
        }
        return result
    }

    private fun setQuietly(req: CaptureRequest.Builder, key: CaptureRequest.Key<*>, value: Any) {
        try {
            @Suppress("UNCHECKED_CAST")
            (req as CaptureRequest.Builder).set(key as CaptureRequest.Key<Any>, value)
        } catch (e: Exception) {
            // The sensor does not support this control; leaving it out is fine.
        }
    }

    private fun pickSize(manager: CameraManager, id: String): Pair<Int, Int> {
        return try {
            val map = manager.getCameraCharacteristics(id).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(ImageFormat.JPEG)
            if (sizes == null || sizes.isEmpty()) {
                1280 to 720
            } else {
                val fit = sizes.filter { it.width <= 1920 && it.height <= 1080 }.maxByOrNull { it.width.toLong() * it.height }
                val pick = fit ?: sizes.minByOrNull { it.width.toLong() * it.height }!!
                pick.width to pick.height
            }
        } catch (e: Exception) {
            1280 to 720
        }
    }
}
