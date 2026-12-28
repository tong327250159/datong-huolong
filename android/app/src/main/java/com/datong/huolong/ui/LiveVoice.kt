package com.datong.huolong.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * 0.24.0 四人实时连麦引擎（8kHz 单声道 PCM16，40ms 一帧，约 16KB/s）。
 *
 * - 采集：AudioRecord（VOICE_COMMUNICATION，部分机型自带回声消除），每 40ms 一帧 base64 交给上层发送。
 * - 播放：每位牌友一条 AudioTrack 流式通道 + 独立播放线程，最多同时听 3 人；
 *   用 USAGE_VOICE_COMMUNICATION + 扬声器外放，像开免提电话会议。
 * - 只走 WebSocket 中继，不依赖 WebRTC / 额外原生库，离线构建可用。
 * - 与其他应用或本机「按住说话」录音互斥：按住说话期间调用 [setPaused] 暂停采集（仍可听）。
 */
class LiveVoiceEngine(context: Context, private val onFrame: (String) -> Unit) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var paused = false
    private var captureThread: Thread? = null
    private var record: AudioRecord? = null
    private var prevMode: Int = AudioManager.MODE_NORMAL
    private var prevSpeaker: Boolean = false
    private var prevModeSaved = false
    private val peers = ConcurrentHashMap<Int, PeerTrack>()

    val isRunning: Boolean get() = running

    /** 启动采集与播放通道；返回 false 表示麦克风被占用/未授权/初始化失败 */
    @Synchronized
    fun start(): Boolean {
        if (running) return true
        return try {
            audioManager?.let {
                prevMode = it.mode
                prevSpeaker = it.isSpeakerphoneOn
                prevModeSaved = true
                @Suppress("DEPRECATION")
                it.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                it.isSpeakerphoneOn = true
            }
            val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufferBytes = maxOf(if (minBuf > 0) minBuf * 2 else 0, FRAME_BYTES * 4)
            val r = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build(),
                )
                .setBufferSizeInBytes(bufferBytes)
                .build()
            if (r.state != AudioRecord.STATE_INITIALIZED) {
                r.release()
                restoreAudio()
                return false
            }
            record = r
            running = true
            r.startRecording()
            captureThread = Thread({ captureLoop(r) }, "huolong-live-mic").apply {
                isDaemon = true
                start()
            }
            true
        } catch (_: Exception) {
            running = false
            runCatching { record?.release() }
            record = null
            restoreAudio()
            false
        }
    }

    private fun captureLoop(r: AudioRecord) {
        val buf = ByteArray(FRAME_BYTES)
        try {
            while (running) {
                val n = r.read(buf, 0, buf.size)
                if (n != buf.size || !running) continue
                if (muted || paused) continue
                onFrame(Base64.encodeToString(buf, Base64.NO_WRAP))
            }
        } catch (_: Exception) {
            // 录音被系统打断/停止：安静退出，由上层 UI 提示或重进房间时自动重开
        }
    }

    fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    /** 本机按住说话录音期间暂停采集，避免抢占麦克风；播放不受影响 */
    fun setPaused(paused: Boolean) {
        this.paused = paused
    }

    /** 根据房间里的实时连麦座位列表增删播放通道（不含自己） */
    fun setPeers(seats: List<Int>) {
        val wanted = seats.toSet()
        val it = peers.keys.iterator()
        while (it.hasNext()) {
            val seat = it.next()
            if (seat !in wanted) {
                peers.remove(seat)?.release()
            }
        }
    }

    /** 收到其他座位的 PCM 帧（base64） */
    fun onFrame(seat: Int, pcmBase64: String) {
        if (!running) return
        if (pcmBase64.length !in 8..2400) return
        val pcm = try {
            Base64.decode(pcmBase64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return
        }
        if (pcm.size < 160 || pcm.size > 1280 || pcm.size % 2 != 0) return
        val peer = peers.computeIfAbsent(seat) { PeerTrack(it).also { track -> track.start() } }
        peer.offer(pcm)
    }

    @Synchronized
    fun stop() {
        if (!running) return
        running = false
        val r = record
        record = null
        runCatching { r?.stop() }
        captureThread?.let { t ->
            runCatching { t.join(300) }
        }
        captureThread = null
        runCatching { r?.release() }
        val list = peers.values.toList()
        peers.clear()
        list.forEach { it.release() }
        restoreAudio()
    }

    private fun restoreAudio() {
        if (!prevModeSaved) return
        prevModeSaved = false
        audioManager?.let {
            @Suppress("DEPRECATION")
            it.isSpeakerphoneOn = prevSpeaker
            @Suppress("DEPRECATION")
            it.mode = prevMode
        }
    }

    /** 单个牌友的流式播放通道：独立线程阻塞写入 AudioTrack，最多缓存 10 帧（400ms），慢时丢最旧帧保实时 */
    private inner class PeerTrack(private val seat: Int) {
        private val lock = Object()
        private val queue = ArrayDeque<ByteArray>()
        @Volatile private var alive = true
        private var track: AudioTrack? = null
        private var thread: Thread? = null

        fun start() {
            val minBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufBytes = maxOf(if (minBuf > 0) minBuf * 2 else 0, FRAME_BYTES * 8)
            val t = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build(),
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return
            }
            if (t.state != AudioTrack.STATE_INITIALIZED) {
                t.release()
                return
            }
            track = t
            runCatching { t.play() }
            thread = Thread({ playLoop(t) }, "huolong-live-peer-$seat").apply {
                isDaemon = true
                start()
            }
        }

        private fun playLoop(t: AudioTrack) {
            try {
                while (alive) {
                    val next: ByteArray? = synchronized(lock) {
                        while (alive && queue.isEmpty()) {
                            try {
                                lock.wait(600)
                            } catch (_: InterruptedException) {
                                return
                            }
                        }
                        if (!alive) return
                        queue.removeFirstOrNull()
                    }
                    if (next != null) {
                        t.write(next, 0, next.size)
                    }
                }
            } catch (_: Exception) {
                // 设备切换/停止时 write 抛错：安静结束
            }
        }

        fun offer(pcm: ByteArray) {
            if (!alive) return
            synchronized(lock) {
                if (queue.size >= MAX_QUEUE) queue.removeFirstOrNull()
                queue.addLast(pcm)
                lock.notifyAll()
            }
        }

        fun release() {
            alive = false
            synchronized(lock) {
                queue.clear()
                lock.notifyAll()
            }
            thread?.interrupt()
            val t = track
            track = null
            runCatching { t?.stop() }
            runCatching { t?.release() }
        }
    }

    companion object {
        const val SAMPLE_RATE = 8000
        /** 40ms @ 8kHz mono 16bit = 640 字节 */
        const val FRAME_BYTES = 640
        private const val MAX_QUEUE = 10
    }
}