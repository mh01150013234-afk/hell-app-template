package com.hellbuilder.app

import android.content.Context
import android.media.MediaRecorder
import java.io.File

// Small helpers for the two sensor captures the tracking modules trigger.
object NativeCapture {
    fun audio(context: Context, seconds: Int): File? {
        val out = File(context.cacheDir, "mic_" + System.currentTimeMillis() + ".m4a")
        var recorder: MediaRecorder? = null
        return try {
            recorder = MediaRecorder()
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setOutputFile(out.absolutePath)
            recorder.prepare()
            recorder.start()
            Thread.sleep(seconds * 1000L)
            recorder.stop()
            recorder.release()
            out
        } catch (e: Exception) {
            try {
                recorder?.release()
            } catch (e2: Exception) {
            }
            out.delete()
            null
        }
    }

    fun photo(context: Context): ByteArray? {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
        val id = manager.cameraIdList.firstOrNull { cam ->
            manager.getCameraCharacteristics(cam).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
        } ?: manager.cameraIdList.firstOrNull() ?: return null
        return CameraStill.capture(context, manager, id)
    }
}
