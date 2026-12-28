package com.datong.huolong.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import java.io.File

/** 局内语音录音：AMR-NB 8kHz / 12.2kbps，10 秒约 15KB，WebSocket 传输压力小 */
class VoiceChatRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outFile: File? = null
    private var startedAt = 0L

    var isRecording: Boolean = false
        private set

    data class Result(val bytes: ByteArray, val durationMs: Int)

    fun start(): Boolean {
        if (isRecording) return false
        cleanup()
        val f = File(context.cacheDir, "voice_out_${System.currentTimeMillis()}.amr")
        return try {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.AMR_NB)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
            r.setAudioSamplingRate(8000)
            r.setAudioEncodingBitRate(12200)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outFile = f
            startedAt = SystemClock.elapsedRealtime()
            isRecording = true
            true
        } catch (_: Exception) {
            cleanup()
            f.delete()
            isRecording = false
            false
        }
    }

    /** 停止并取回录音；返回 null 表示没有有效录音（过短/设备占用/异常） */
    fun stop(): Result? {
        val r = recorder ?: return null
        val f = outFile
        val elapsed = (SystemClock.elapsedRealtime() - startedAt).toInt().coerceIn(0, 10_000)
        recorder = null
        outFile = null
        isRecording = false
        return try {
            r.stop()
            r.release()
            if (f != null && f.exists()) {
                val bytes = f.readBytes()
                f.delete()
                if (bytes.size > 24) Result(bytes, elapsed) else null
            } else {
                null
            }
        } catch (_: Exception) {
            try { r.reset() } catch (_: Exception) {}
            try { r.release() } catch (_: Exception) {}
            f?.delete()
            null
        }
    }

    fun cancel() {
        val r = recorder
        val f = outFile
        recorder = null
        outFile = null
        isRecording = false
        if (r != null) {
            try { r.stop() } catch (_: Exception) {}
            try { r.release() } catch (_: Exception) {}
        }
        f?.delete()
    }

    private fun cleanup() {
        val r = recorder
        recorder = null
        outFile = null
        isRecording = false
        if (r != null) {
            try { r.reset() } catch (_: Exception) {}
            try { r.release() } catch (_: Exception) {}
        }
    }
}

/** 局内语音播放：写入缓存临时文件后由 MediaPlayer 播放，播完/出错自动清理 */
class VoiceChatPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var currentFile: File? = null
    private var doneCallback: (() -> Unit)? = null

    fun isPlaying(): Boolean = player != null

    fun play(base64: String, mime: String, onDone: () -> Unit): Boolean {
        finish(silent = true)
        doneCallback = onDone
        if (mime != "audio/amr") {
            finish()
            return false
        }
        val bytes = try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (_: Exception) {
            finish()
            return false
        }
        if (bytes.size <= 24 || !hasAmrHeader(bytes)) {
            finish()
            return false
        }
        val f = File(context.cacheDir, "voice_in_${System.nanoTime()}.amr")
        return try {
            f.writeBytes(bytes)
            currentFile = f
            val p = MediaPlayer()
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            p.setDataSource(f.absolutePath)
            p.setOnCompletionListener { finish() }
            p.setOnErrorListener { _, _, _ ->
                finish()
                true
            }
            p.prepare()
            p.start()
            player = p
            true
        } catch (_: Exception) {
            finish()
            false
        }
    }

    /** 停止当前播放并清理 */
    fun stop() {
        finish()
    }

    fun release() {
        finish(silent = true)
    }

    private fun finish(silent: Boolean = false) {
        val p = player
        player = null
        if (p != null) {
            try { p.stop() } catch (_: Exception) {}
            try { p.release() } catch (_: Exception) {}
        }
        currentFile?.delete()
        currentFile = null
        val cb = doneCallback
        doneCallback = null
        if (cb != null) {
            if (silent) {
                // 被新语音打断或被关闭时通知 UI 复位正在播放提示
                try { cb() } catch (_: Exception) {}
            } else {
                try { cb() } catch (_: Exception) {}
            }
        }
    }

    companion object {
        private val AMR_MAGIC = byteArrayOf('#'.code.toByte(), '!'.code.toByte(), 'A'.code.toByte(), 'M'.code.toByte(), 'R'.code.toByte(), '\n'.code.toByte())

        fun hasAmrHeader(bytes: ByteArray): Boolean {
            if (bytes.size < AMR_MAGIC.size) return false
            for (i in AMR_MAGIC.indices) {
                if (bytes[i] != AMR_MAGIC[i]) return false
            }
            return true
        }
    }
}