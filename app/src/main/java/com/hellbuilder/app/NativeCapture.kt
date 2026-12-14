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

    // Photos go out at sensor size otherwise, which is 4-8 MB per shot over a
    // mobile connection. Scale the long edge to 1600 px and re-encode at quality
    // 80, applying the EXIF orientation to the pixels first because re-encoding
    // drops the tag and the photo would arrive sideways.
    fun compressFile(file: File, maxEdge: Int = 1600, quality: Int = 80): Long {
        return try {
            val orientation = try {
                val exif = android.media.ExifInterface(file.absolutePath)
                exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
            } catch (e: Exception) {
                android.media.ExifInterface.ORIENTATION_NORMAL
            }
            val bounds = android.graphics.BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
            val opts = android.graphics.BitmapFactory.Options()
            opts.inSampleSize = sample
            var bmp = android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts) ?: return file.length()
            val longEdge = maxOf(bmp.width, bmp.height)
            if (longEdge > maxEdge) {
                val scale = maxEdge.toFloat() / longEdge.toFloat()
                bmp = android.graphics.Bitmap.createScaledBitmap(
                    bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true
                )
            }
            bmp = rotateFor(bmp, orientation)
            val out = java.io.ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            if (bytes.size in 1 until file.length()) {
                file.writeBytes(bytes)
            }
            file.length()
        } catch (e: Exception) {
            try {
                file.length()
            } catch (e2: Exception) {
                0L
            }
        }
    }

    private fun rotateFor(bmp: android.graphics.Bitmap, orientation: Int): android.graphics.Bitmap {
        val degrees = when (orientation) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bmp
        val m = android.graphics.Matrix()
        m.postRotate(degrees)
        return android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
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
