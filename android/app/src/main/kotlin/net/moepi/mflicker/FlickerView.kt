package net.moepi.mflicker

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceControl
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Draws the red dot with one new picture every 1/120 s and passes taps to the session.
 * The session lives on the drawing thread. [onProgress] and [onOutcome] are called on the main thread.
 */
@SuppressLint("ViewConstructor")
class FlickerView(
    context: Context,
    private val usual: Double?,
    private val robot: Double?,
    private val onProgress: (Int) -> Unit,
    private val onOutcome: (TestSession.Outcome) -> Unit,
) : SurfaceView(context), SurfaceHolder.Callback, Choreographer.VsyncCallback {
    private val thread = HandlerThread("flicker", android.os.Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val drawing = Handler(thread.looper)
    private val waiting = Executors.newSingleThreadExecutor()
    /** Reports about the last pictures can arrive after the end of the test. They are dropped. */
    private val fences = Executor { task -> runCatching { waiting.execute(task) } }
    private var session: TestSession? = null
    private var gl: Dot? = null
    @Volatile private var isStopped = false
    private var pictures = 0
    private var planned = 0L
    private var lastShown = 0L
    private val firstIntervals = mutableListOf<Double>()
    private var paceIsChecked = false

    init { holder.addCallback(this) }

    override fun surfaceCreated(holder: SurfaceHolder) {
        holder.surface.setFrameRate(Stimulus.FRAME_RATE.toFloat(), Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        // 72 dp are about 12 mm, which is 1.7 degrees at a distance of 40 cm.
        val radius = 36 * resources.displayMetrics.density
        drawing.post {
            if (isStopped) return@post
            gl?.release()
            gl = runCatching { Dot(holder.surface, width, height, radius) }.getOrNull()
            if (gl == null) return@post finish(TestSession.Outcome.Failed("The graphics of this device could not be started."))
            if (session == null) {
                session = TestSession(System.nanoTime() / 1e9, usual, robot).also { s ->
                    s.onProgress = { n -> post { onProgress(n) } }
                    s.onOutcome = ::finish
                }
                Choreographer.getInstance().postVsyncCallback(this)
            }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) = stop()

    /** Waits until the drawing thread no longer uses the surface. */
    fun stop() {
        if (!thread.isAlive) return
        drawing.post { release(); thread.quitSafely() }
        if (Thread.currentThread() !== thread) thread.join(1000)
        waiting.shutdown()
    }

    private fun release() {
        isStopped = true
        session = null
        gl?.release()
        gl = null
    }

    private fun finish(outcome: TestSession.Outcome) {
        if (isStopped) return
        isStopped = true
        session = null
        post { onOutcome(outcome) }
    }

    override fun onVsync(data: Choreographer.FrameData) {
        val session = session ?: return
        val dot = gl ?: return
        // The earliest moment that can still be reached, and never the same one twice. The moment that Android prefers lies
        // so far ahead that the pictures pile up, and then every third one is lost.
        val soon = System.nanoTime() + 1_500_000
        val shownAt = (data.frameTimelines.firstOrNull { it.deadlineNanos > soon && it.expectedPresentationTimeNanos > planned + 4_000_000 }
            ?: data.preferredFrameTimeline).expectedPresentationTimeNanos
        planned = shownAt
        val level = session.level(shownAt / 1e9)
        if (isStopped) return
        if (robot == null) {
            if (!paceIsChecked && ++pictures > 1200) return finish(TestSession.Outcome.Failed("This phone does not tell when its pictures really appear, so the test cannot be checked here."))
            runCatching { applyTransactionToFrame(SurfaceControl.Transaction().addTransactionCompletedListener(fences, ::report)) }
        }
        dot.draw(level, shownAt)
        Choreographer.getInstance().postVsyncCallback(this)
    }

    private fun report(stats: SurfaceControl.TransactionStats) = stats.presentFence.use { fence ->
        if (fence.await(Duration.ofMillis(200))) {
            val time = fence.signalTime
            if (time in 1 until Long.MAX_VALUE) drawing.post { pictureShown(time) }
        }
    }

    /** Compares the times at which the pictures really appeared. */
    private fun pictureShown(time: Long) {
        val session = session ?: return
        val interval = (time - lastShown) / 1e9
        val isFirst = lastShown == 0L
        lastShown = time
        if (isFirst) return
        if (!paceIsChecked) {
            firstIntervals += interval
            // The first second does not count: the display needs a moment to reach its full pace.
            if (firstIntervals.size < 240) return
            paceIsChecked = true
            val median = firstIntervals.takeLast(120).sorted()[60]
            if (median !in 0.95 / Stimulus.FRAME_RATE..1.05 / Stimulus.FRAME_RATE) {
                finish(TestSession.Outcome.Failed("This display runs at ${(1 / median).roundToInt()} Hz instead of 120 Hz. Turn off Battery Saver, and choose the high refresh rate in the display settings."))
            }
        } else if (interval > 1.5 / Stimulus.FRAME_RATE) {
            session.pictureMissed(time / 1e9)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val time = event.eventTimeNanos / 1e9
            drawing.post { session?.tap(time) }
        }
        return true
    }
}

/** The dot in OpenGL. The shader turns linear light into the sRGB curve of the display. */
private class Dot(surface: Surface, private val width: Int, private val height: Int, private val radius: Float) {
    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val context: EGLContext
    private val target: EGLSurface
    private val levelPlace: Int

    init {
        check(EGL14.eglInitialize(display, null, 0, null, 0))
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val wanted = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_NONE)
        check(EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, count, 0) && count[0] > 0)
        context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        target = EGL14.eglCreateWindowSurface(display, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(display, target, target, context))
        val program = GLES20.glCreateProgram()
        for ((type, source) in listOf(GLES20.GL_VERTEX_SHADER to CORNER, GLES20.GL_FRAGMENT_SHADER to COLOR)) {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            GLES20.glAttachShader(program, shader)
        }
        GLES20.glBindAttribLocation(program, 0, "corner")
        GLES20.glLinkProgram(program)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
        check(linked[0] == GLES20.GL_TRUE)
        GLES20.glUseProgram(program)
        val corners = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer().put(floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f))
        corners.position(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, corners)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "dot"), width / 2f, height / 2f, radius)
        levelPlace = GLES20.glGetUniformLocation(program, "level")
        GLES20.glViewport(0, 0, width, height)
    }

    /** Draws one picture that should appear at [time] (nanoseconds). */
    fun draw(level: Double, time: Long) {
        GLES20.glUniform1f(levelPlace, level.toFloat())
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
        EGLExt.eglPresentationTimeANDROID(display, target, time)
        EGL14.eglSwapBuffers(display, target)
    }

    fun release() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, target)
        EGL14.eglDestroyContext(display, context)
    }

    private companion object {
        const val CORNER = "attribute vec2 corner; void main() { gl_Position = vec4(corner, 0.0, 1.0); }"
        const val COLOR = """
            precision highp float;
            uniform vec3 dot;
            uniform float level;
            void main() {
                float light = level * (1.0 - smoothstep(dot.z - 1.5, dot.z + 1.5, distance(gl_FragCoord.xy, dot.xy)));
                float code = light <= 0.0031308 ? 12.92 * light : 1.055 * pow(light, 1.0 / 2.4) - 0.055;
                gl_FragColor = vec4(code, 0.0, 0.0, 1.0);
            }"""
    }
}
