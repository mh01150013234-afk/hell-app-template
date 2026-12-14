package com.hellbuilder.app

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// One-shot JPEG capture with Camera2, no preview surface.
object CameraStill {
    fun capture(context: Context, manager: CameraManager, cameraId: String): ByteArray? {
        val thread = HandlerThread("hell-camera")
        thread.start()
        val handler = Handler(thread.looper)
        val latch = CountDownLatch(1)
        var result: ByteArray? = null
        var device: CameraDevice? = null
        var reader: ImageReader? = null
        try {
            reader = ImageReader.newInstance(1280, 720, ImageFormat.JPEG, 2)
            reader.setOnImageAvailableListener({ r ->
                try {
                    val image = r.acquireLatestImage()
                    val buf = image.planes[0].buffer
                    val arr = ByteArray(buf.remaining())
                    buf.get(arr)
                    result = arr
                    image.close()
                } catch (e: Exception) {
                } finally {
                    latch.countDown()
                }
            }, handler)
            val surface = reader.surface
            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    device = camera
                    try {
                        camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(session: CameraCaptureSession) {
                                try {
                                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                                    req.addTarget(surface)
                                    session.capture(req.build(), null, handler)
                                } catch (e: Exception) {
                                    latch.countDown()
                                }
                            }
                            override fun onConfigureFailed(session: CameraCaptureSession) {
                                latch.countDown()
                            }
                        }, handler)
                    } catch (e: Exception) {
                        latch.countDown()
                    }
                }
                override fun onDisconnected(camera: CameraDevice) {
                    latch.countDown()
                }
                override fun onError(camera: CameraDevice, error: Int) {
                    latch.countDown()
                }
            }, handler)
            latch.await(15, TimeUnit.SECONDS)
        } catch (e: Exception) {
            return null
        } finally {
            try { device?.close() } catch (e: Exception) {}
            try { reader?.close() } catch (e: Exception) {}
            thread.quitSafely()
        }
        return result
    }
}
