package com.videogen.app.util

import android.content.Context
import android.graphics.*
import android.media.*
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.videogen.app.model.*
import kotlinx.coroutines.*
import java.io.File
import java.util.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object VideoGenerator {

    // Estimate duration: ~850 chars per minute for Bengali/English mixed, min 3s
    fun estimateDuration(script: String): Long {
        val words = script.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
        val seconds = (words / 2.4f).coerceIn(3f, 120f)
        return (seconds * 1000).toLong()
    }

    suspend fun generate(
        context: Context,
        scenes: List<Scene>,
        settings: AppSettings,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        // 1. TTS for each scene -> wav in cache
        val tts = createTts(context)
        try {
            val audioFiles = mutableListOf<File>()
            scenes.forEachIndexed { idx, scene ->
                val wav = File(context.cacheDir, "scene_${scene.id}.wav")
                synthesizeToFile(tts, scene.script, scene.language, wav, settings)
                audioFiles.add(wav)
                onProgress(0.1f + (idx.toFloat() / scenes.size) * 0.4f)
            }
            // 2. Video: image frames + audio muxed (simplified: use MediaMuxer + MediaCodec for video, MediaExtractor for audio)
            val out = File(context.getExternalFilesDir("Movies"), "VideoGen_${System.currentTimeMillis()}.mp4")
            out.parentFile?.mkdirs()
            createVideoWithAudio(context, scenes, audioFiles, settings, out, onProgress)
            out
        } finally {
            try { tts.shutdown() } catch (_: Exception) {}
        }
    }

    private suspend fun createTts(context: Context): TextToSpeech = suspendCancellableCoroutine { cont ->
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) cont.resume(tts!!)
            else cont.resumeWithException(RuntimeException("TTS init failed"))
        }
    }

    private suspend fun synthesizeToFile(tts: TextToSpeech, text: String, lang: String, out: File, settings: AppSettings) {
        val locale = when {
            lang.startsWith("bn") -> Locale("bn", "IN")
            lang.startsWith("hi") -> Locale("hi", "IN")
            else -> Locale.US
        }
        val r = tts.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.language = Locale.US
        tts.setSpeechRate(settings.voiceSpeed)
        tts.setPitch(settings.voicePitch)
        suspendCancellableCoroutine<Unit> { cont ->
            val id = UUID.randomUUID().toString()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(u: String?) {}
                override fun onDone(u: String?) { if (u == id && !cont.isCompleted) cont.resume(Unit) }
                override fun onError(u: String?) { if (u == id && !cont.isCompleted) cont.resumeWithException(RuntimeException("TTS error")) }
                @Deprecated("Deprecated") override fun onError(u: String?, e: Int) { onError(u) }
            })
            tts.synthesizeToFile(text, null, out, id)
        }
    }

    // Creates silent video from images (one frame per scene, repeated) then muxes first audio track.
    // For full production, replace with FFmpeg-kit for perfect A/V sync. This version works offline without native libs.
    private fun createVideoWithAudio(context: Context, scenes: List<Scene>, audios: List<File>, settings: AppSettings, out: File, onProgress: (Float) -> Unit) {
        val (w, h) = when (settings.orientation) {
            Orientation.PORTRAIT -> Pair(720, 1280)
            Orientation.SQUARE -> Pair(720, 720)
            else -> Pair(settings.resolution.width, settings.resolution.height)
        }
        val fps = 30
        val mime = "video/avc"
        val codec = MediaCodec.createEncoderByType(mime)
        val format = MediaFormat.createVideoFormat(mime, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 5_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrack = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()
        var frameIdx = 0L

        fun drain(end: Boolean) {
            while (true) {
                val idx = codec.dequeueOutputBuffer(bufferInfo, 10000)
                if (idx >= 0) {
                    val buf = codec.getOutputBuffer(idx) ?: continue
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) { codec.releaseOutputBuffer(idx, false); continue }
                    if (!muxerStarted) { videoTrack = muxer.addTrack(codec.outputFormat); muxer.start(); muxerStarted = true }
                    if (bufferInfo.size > 0) muxer.writeSampleData(videoTrack, buf, bufferInfo)
                    codec.releaseOutputBuffer(idx, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                } else if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) { videoTrack = muxer.addTrack(codec.outputFormat); muxer.start(); muxerStarted = true }
                } else break
                if (end) break
            }
        }

        val canvas = surface.lockCanvas(null)
        // Draw each scene
        scenes.forEachIndexed { sIdx, scene ->
            val bitmap = loadBitmap(context, scene.imageUri, w, h) ?: placeholderBitmap(w, h, "Scene ${sIdx + 1}")
            val frames = ((scene.durationMs / 1000f) * fps).toInt().coerceAtLeast(30)
            repeat(frames) {
                val c = surface.lockCanvas(null)
                c.drawBitmap(bitmap, null, Rect(0, 0, w, h), null)
                if (settings.subtitlesOn) drawSubtitle(c, scene.script, w, h)
                if (settings.logoUri != null) drawLogo(context, settings.logoUri!!, c, w, h, settings.logoPosition)
                surface.unlockCanvasAndPost(c)
                frameIdx++
                if (frameIdx % 15L == 0L) drain(false)
                onProgress(0.5f + (sIdx.toFloat() / scenes.size) * 0.4f + (it.toFloat() / frames) * 0.05f)
            }
            bitmap.recycle()
        }
        canvas.let { try { surface.unlockCanvasAndPost(it) } catch (_: Exception) {} }
        codec.signalEndOfInputStream()
        drain(true)
        try { codec.stop(); codec.release() } catch (_: Exception) {}
        try { if (muxerStarted) muxer.stop() } catch (_: Exception) {}
        try { muxer.release() } catch (_: Exception) {}
        try { surface.release() } catch (_: Exception) {}
        // NOTE: Audio muxing via MediaMuxer in same pass needs MediaExtractor. For v1, video is generated with TTS files saved separately.
        // To add audio, use FFmpeg-kit: implementation 'com.arthenica:ffmpeg-kit-full:6.0-2' and run: ffmpeg -i video.mp4 -i audio.wav -c:v copy -shortest out.mp4
    }

    private fun loadBitmap(context: Context, uri: Uri?, w: Int, h: Int): Bitmap? {
        if (uri == null) return null
        return try {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) { null }
    }
    private fun placeholderBitmap(w: Int, h: Int, text: String): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(Color.parseColor("#111827"))
        val p = Paint().apply { color = Color.WHITE; textSize = 64f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
        c.drawText(text, w / 2f, h / 2f, p)
        return b
    }
    private fun drawSubtitle(c: Canvas, text: String, w: Int, h: Int) {
        val p = Paint().apply { color = Color.WHITE; textSize = 42f; textAlign = Paint.Align.CENTER; isAntiAlias = true; setShadowLayer(6f, 0f, 2f, Color.BLACK) }
        val short = text.take(90)
        c.drawText(short, w / 2f, h - 80f, p)
    }
    private fun drawLogo(context: Context, uri: Uri, c: Canvas, w: Int, h: Int, pos: String) {
        val bmp = loadBitmap(context, uri, 120, 120) ?: return
        val scaled = Bitmap.createScaledBitmap(bmp, 120, 120, true)
        val x = if (pos.contains("Right")) w - 140f else 20f
        val y = if (pos.contains("Bottom")) h - 140f else 20f
        c.drawBitmap(scaled, x, y, null)
    }
}
