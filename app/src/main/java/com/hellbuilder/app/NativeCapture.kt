package com.hellbuilder.app

import android.content.Context
import android.media.MediaRecorder
import java.io.File

// Small helpers for the two sensor captures the tracking modules trigger.
object NativeCapture {

    // Records to a file and returns it only when it holds real audio. A file with
    // a header and nothing else is what the phone produced when the microphone
    // was muted, so it is retried once with the most compatible encoder and then
    // reported as a failure instead of being sent as a 0:00 clip.
    fun audio(context: Context, seconds: Int): File? {
        val first = record(context, seconds, false)
        if (first != null && first.length() > 2000L) return first
        if (first != null) first.delete()
        val second = record(context, seconds, true)
        if (second != null && second.length() > 2000L) return second
        if (second != null) second.delete()
        return null
    }

    fun audioBytes(context: Context, seconds: Int): Long {
        val f = record(context, seconds, false)
        if (f == null) return -1
        val n = f.length()
        f.delete()
        return n
    }

    private fun record(context: Context, seconds: Int, compat: Boolean): File? {
        val ext = if (compat) ".3gp" else ".m4a"
        val out = File(context.cacheDir, "mic_" + System.currentTimeMillis() + ext)
        var recorder: MediaRecorder? = null
        return try {
            recorder = if (android.os.Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            if (compat) {
                recorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
            } else {
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioChannels(1)
                recorder.setAudioSamplingRate(44100)
                recorder.setAudioEncodingBitRate(64000)
            }
            recorder.setOutputFile(out.absolutePath)
            recorder.prepare()
            recorder.start()
            Thread.sleep(seconds * 1000L)
            recorder.stop()
            recorder.release()
            recorder = null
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
