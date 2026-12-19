package com.nungil.scan

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nungil.debug.ReplayHostActivity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.abs
import kotlin.random.Random

/**
 * LiteRT's own XNNPACK runs one thread whatever setNumThreads says (2026-10-18); ours runs the threads asked for:
 * YOLO on the CPU gives the same answer, more threads appear, and it is faster than LiteRT's own.
 */
@RunWith(AndroidJUnit4::class)
class XnnDelegateTest {
    @get:Rule val host = ActivityScenarioRule(ReplayHostActivity::class.java)

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun runsOnTheThreadsAskedForWithTheSameAnswer() {
        val model = map("yolo26n.tflite")
        val own = Interpreter(model, Interpreter.Options().setNumThreads(THREADS))
        val input = ByteBuffer.allocateDirect(own.getInputTensor(0).numBytes()).order(ByteOrder.nativeOrder())
        val random = Random(7)
        while (input.remaining() >= 4) input.putFloat(random.nextFloat())
        val ownAnswer = answer(own, input)

        val before = threads()
        val xnn = XnnDelegate.create(THREADS)
        assertNotNull("XNNPACK with threads could not be made", xnn)
        val threaded = Interpreter(model, XnnDelegate.options(THREADS, xnn))
        val threadedAnswer = answer(threaded, input)
        val added = threads() - before

        var worst = 0f
        for (i in ownAnswer.indices) worst = maxOf(worst, abs(ownAnswer[i] - threadedAnswer[i]) / maxOf(1f, abs(ownAnswer[i])))
        val ownMs = medianMs(own, input)
        val threadedMs = medianMs(threaded, input)
        Log.i(TAG, "XNNPACK: LiteRT's own $ownMs ms, ours on $THREADS threads $threadedMs ms, $added threads more, worst difference $worst")
        threaded.close()
        xnn!!.close()
        own.close()

        assertTrue("answers differ by $worst", worst < 0.01f)
        assertTrue("only $added threads more", added >= THREADS - 1)
        assertTrue("ours $threadedMs ms, LiteRT's own $ownMs ms", threadedMs < ownMs * 0.75)
    }

    private fun answer(interpreter: Interpreter, input: ByteBuffer): FloatArray {
        val output = ByteBuffer.allocateDirect(interpreter.getOutputTensor(0).numBytes()).order(ByteOrder.nativeOrder())
        input.rewind()
        interpreter.run(input, output)
        output.rewind()
        return FloatArray(output.capacity() / 4).also { output.asFloatBuffer().get(it) }
    }

    private fun medianMs(interpreter: Interpreter, input: ByteBuffer): Long {
        repeat(2) { answer(interpreter, input) }
        val times = List(9) {
            val start = SystemClock.elapsedRealtime()
            answer(interpreter, input)
            SystemClock.elapsedRealtime() - start
        }
        return times.sorted()[times.size / 2]
    }

    private fun threads(): Int = File("/proc/self/task").list()?.size ?: 0

    private fun map(file: String): MappedByteBuffer = context.assets.openFd(file).use { fd ->
        FileInputStream(fd.fileDescriptor).use { it.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength) }
    }

    private companion object {
        const val TAG = "Nungil"
        const val THREADS = 4
    }
}
