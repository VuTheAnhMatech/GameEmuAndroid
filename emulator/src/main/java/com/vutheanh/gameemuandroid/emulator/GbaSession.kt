package com.vutheanh.gameemuandroid.emulator

import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.view.SurfaceHolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

enum class Key(val id: Int) {
    B(0), Y(1), SELECT(2), START(3), UP(4), DOWN(5), LEFT(6), RIGHT(7),
    A(8), X(9), L(10), R(11), C_LEFT(12), C_RIGHT(13)
}

enum class Result { OPENED, INVALID, SAVED, LOADED, SAVE_ERROR, LOAD_ERROR, AUDIO_ERROR, RESTORE_ERROR, CHEAT_ERROR }

class GameSession(private val directory: File, private val notify: (Result) -> Unit) {
    // All native engines own process-wide state, including during activity teardown.
    private companion object {
        val worker = Executors.newSingleThreadScheduledExecutor()
        var owner: GameSession? = null
    }

    @Volatile var console = Console.GBA
        private set
    private var bitmap: Bitmap? = null
    private val video = ByteBuffer.allocateDirect(640 * 576 * 2)
    private val pcm = ShortArray(8192)
    private val keys = AtomicInteger()
    private val held = AtomicInteger()
    private val physical = AtomicInteger()
    private var muted = false

    fun setGamepad(mask: Int) = physical.set(mask)

    fun setMuted(value: Boolean) = worker.execute {
        if (muted != value) {
            muted = value
            if (running) updateAudio()
        }
    }
    private var codes = emptyArray<String>()
    private val stylus = AtomicInteger(-1)
    private val bounds = Rect()
    private var surface: SurfaceHolder? = null
    private var lowerSurface: SurfaceHolder? = null
    private var splitScreens = false
    private val source = Rect()
    private var audio: AudioTrack? = null
    private var active = false
    private var running = false
    private var generation = 0
    private var frames = 0
    private var period = 0L
    private var speed = 1
    private var saveBase: File? = null
    private var dirty = false

    // 0 runs without the frame limiter. Do not queue stale PCM at high speed.
    fun setSpeed(multiplier: Int) {
        require(multiplier in 0..4)
        worker.execute {
            speed = multiplier
            if (running) updateAudio()
        }
    }

    fun key(key: Key, down: Boolean) {
        val bit = 1 shl key.id
        keys.updateAndGet { if (down) it or bit else it and bit.inv() }
    }

    // Keep latched buttons separate so releasing a finger never releases a held key.
    fun hold(buttons: Set<Key>) {
        held.set(buttons.fold(0) { mask, key -> mask or (1 shl key.id) })
    }

    suspend fun setCodes(lines: List<String>): Boolean = suspendCoroutine { result ->
        val next = lines.toTypedArray()
        worker.execute {
            val ok = owner === this && NativeGba.cheats(next)
            if (ok) codes = next
            result.resume(ok)
        }
    }

    suspend fun capture(): ByteArray? = suspendCoroutine { result ->
        worker.execute {
            val frame = bitmap
            val data = if (owner !== this || frame == null) null else try {
                val buffer = ByteArrayOutputStream()
                if (frame.compress(Bitmap.CompressFormat.PNG, 100, buffer)) buffer.toByteArray() else null
            } catch (_: RuntimeException) { null }
            result.resume(data)
        }
    }

    fun stick(x: Float, y: Float) {
        val horizontal = (x.coerceIn(-1f, 1f) * 80).toInt() and 255
        val vertical = (y.coerceIn(-1f, 1f) * 80).toInt() and 255
        keys.updateAndGet { (it and 0xffff) or (horizontal shl 16) or (vertical shl 24) }
    }

    fun touch(x: Int = -1, y: Int = -1) {
        stylus.set(if (x in 0..255 && y in 0..191) y * 256 + x else -1)
    }

    fun attach(holder: SurfaceHolder, split: Boolean = false, lower: Boolean = false) = worker.execute {
        if (lower) lowerSurface = holder else {
            surface = holder
            splitScreens = split
        }
        draw()
        reconcile()
    }

    fun detach(holder: SurfaceHolder) = worker.execute {
        if (lowerSurface === holder) lowerSurface = null
        if (surface === holder) {
            surface = null
            reconcile()
        }
    }

    fun setActive(value: Boolean, done: () -> Unit = {}) = worker.execute {
        active = value
        reconcile()
        done()
    }

    fun open(file: File, digest: String, restore: Long? = null, cheats: List<String> = emptyList(),
             screenPort: Int = 0, padPort: Int = 0, accepted: () -> Unit = {}) = worker.execute {
        owner?.finish()
        val system = Console.forExtension(file.extension)
        val base = File(directory, digest)
        if (system == null || !digest.matches(Regex("[0-9a-f]{64}")) ||
            (!directory.isDirectory && !directory.mkdirs()) ||
            !NativeGba.open(system.id, file.absolutePath, base.absolutePath, screenPort, padPort)) {
            notify(Result.INVALID)
            return@execute
        }
        owner = this
        codes = cheats.toTypedArray()
        console = system
        period = (1_000_000_000.0 / NativeGba.fps()).toLong()
        frames = 0
        dirty = false
        saveBase = base
        if (restore != null && !NativeGba.state(false, restore)) {
            finish()
            notify(Result.RESTORE_ERROR)
            return@execute
        }
        if (!NativeGba.cheats(codes)) {
            codes = emptyArray()
            notify(Result.CHEAT_ERROR)
        }
        try {
            accepted()
        } catch (_: java.io.IOException) {
            notify(Result.SAVE_ERROR)
        }
        notify(Result.OPENED)
        reconcile()
    }

    fun save(slot: Long = -1) = worker.execute {
        if (owner === this) notify(if (checkpoint(slot)) Result.SAVED else Result.SAVE_ERROR)
    }

    fun load(slot: Long = -1) = worker.execute {
        if (owner !== this) return@execute
        val loaded = NativeGba.state(false, slot)
        if (loaded) {
            dirty = false
            if (!NativeGba.cheats(codes)) notify(Result.CHEAT_ERROR)
        }
        notify(if (loaded) Result.LOADED else Result.LOAD_ERROR)
    }

    private fun checkpoint(slot: Long): Boolean {
        if (!NativeGba.state(true, slot)) return false
        val frame = bitmap ?: return true
        val image = File(saveBase.toString() + (if (slot == -1L) "" else ".$slot") + ".jpg")
        val temp = File(image.path + ".tmp")
        // A thumbnail is optional. Failure must never invalidate the engine state.
        try {
            val ok = temp.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (ok) temp.renameTo(image)
        } catch (_: IOException) {
            // Keep the previous artwork if space is limited.
        } finally {
            temp.delete()
        }
        return true
    }

    fun close(done: () -> Unit = {}) = worker.execute {
        if (owner === this) finish()
        done()
    }

    private fun finish() {
        stop()
        NativeGba.close()
        held.set(0)
        codes = emptyArray()
        owner = null
        bitmap = null
    }

    private fun reconcile() {
        val shouldRun = owner === this && active && surface != null
        if (running == shouldRun) return
        if (!shouldRun) return stop()
        running = true
        updateAudio()
        tick(++generation, System.nanoTime())
    }

    private fun updateAudio() {
        audio?.release()
        audio = if (muted || speed != 1) null else try {
            createAudio(NativeGba.sampleRate())
        } catch (_: RuntimeException) {
            notify(Result.AUDIO_ERROR)
            null
        }
    }

    private fun stop() {
        running = false
        generation++
        keys.set(0)
        physical.set(0)
        touch()
        audio?.release()
        audio = null
        if (owner === this) {
            if (dirty && saveBase != null) {
                if (checkpoint(0)) dirty = false else notify(Result.SAVE_ERROR)
            }
            if (!NativeGba.flush()) notify(Result.SAVE_ERROR)
        }
    }

    private fun tick(token: Int, target: Long) {
        if (!running || generation != token) return
        val packed = NativeGba.step(keys.get() or held.get(), stylus.get(), physical.get(), video, pcm)
        val width = (packed ushr 32).toInt()
        val height = (packed ushr 16).toInt() and 0xffff
        val count = packed.toInt() and 0xffff
        if (packed < 0 || (width == 0 && (console == Console.N64 || frames > 180))) {
            dirty = false
            finish()
            notify(Result.INVALID)
            return
        }
        dirty = true
        // Limit screen copies while running extra emulation frames.
        if (width > 0 && height > 0 && frames % (if (speed == 0) 4 else speed) == 0) {
            if (bitmap?.width != width || bitmap?.height != height) {
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            }
            video.rewind()
            bitmap?.copyPixelsFromBuffer(video)
            draw()
        }
        if (count > 0) audio?.write(pcm, 0, count, AudioTrack.WRITE_NON_BLOCKING)
        if (++frames % 600 == 0 && !NativeGba.flush()) notify(Result.SAVE_ERROR)
        val now = System.nanoTime()
        val next = if (speed == 0) now else maxOf(now, target + period / speed)
        worker.schedule({ tick(token, next) }, next - now, TimeUnit.NANOSECONDS)
    }

    private fun draw() {
        val holder = surface ?: return
        val current = bitmap ?: return
        if (splitScreens && console == Console.DS) {
            drawScreen(holder, current, 0, current.height / 2)
            lowerSurface?.let { drawScreen(it, current, current.height / 2, current.height) }
        } else drawScreen(holder, current, 0, current.height)
    }

    private fun drawScreen(holder: SurfaceHolder, current: Bitmap, top: Int, bottom: Int) {
        if (holder.surface?.isValid != true) return
        val canvas = holder.lockCanvas() ?: return
        try {
            bounds.set(0, 0, canvas.width, canvas.height)
            source.set(0, top, current.width, bottom)
            canvas.drawBitmap(current, source, bounds, null)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun createAudio(rate: Int): AudioTrack {
        val channels = AudioFormat.CHANNEL_OUT_STEREO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val min = AudioTrack.getMinBufferSize(rate, channels, encoding)
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate)
                .setChannelMask(channels).setEncoding(encoding).build())
            .setBufferSizeInBytes(maxOf(min, 8192))
            .build().apply { play() }
    }
}

typealias GbaSession = GameSession
