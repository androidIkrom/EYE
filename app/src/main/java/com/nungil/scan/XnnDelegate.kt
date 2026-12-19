package com.nungil.scan

import android.util.Log
import org.tensorflow.lite.Delegate
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.TensorFlowLite

/**
 * LiteRT's CPU kernels (XNNPACK) on [threads] threads. LiteRT's Java API makes its own XNNPACK with the default
 * options and never passes the thread count on (op_resolver_lazy_delegate_proxy.cc), so in the app it ran one thread
 * whatever setNumThreads said (2026-10-18). This one is made by LiteRT's own exported C functions (xnn_threads.c),
 * with the count. Close it after the interpreter that uses it.
 */
class XnnDelegate private constructor(private var handle: Long) : Delegate {
    override fun getNativeHandle(): Long = handle

    override fun close() {
        if (handle != 0L) XnnNative.delete(handle)
        handle = 0L
    }

    companion object {
        /** False when xnn_threads.so did not load: every [create] then gives null. */
        private val loaded = try {
            // LiteRT's library first: ours finds XNNPACK in it.
            TensorFlowLite.init()
            System.loadLibrary("xnn_threads")
            true
        } catch (t: Throwable) {
            Log.i("Nungil", "XNNPACK with threads unavailable: ${t.message}")
            false
        }

        /** XNNPACK on [threads] threads, or null when LiteRT does not let us make one (its own, one thread, then). */
        fun create(threads: Int): XnnDelegate? {
            if (!loaded) return null
            val handle = try {
                XnnNative.create(threads)
            } catch (t: Throwable) {
                Log.i("Nungil", "XNNPACK with threads failed: ${t.message}")
                0L
            }
            return if (handle == 0L) null else XnnDelegate(handle)
        }

        /** CPU options on [threads] threads: [xnn] instead of LiteRT's own XNNPACK when there is one. */
        fun options(threads: Int, xnn: XnnDelegate?): Interpreter.Options {
            val options = Interpreter.Options().setNumThreads(threads)
            if (xnn != null) options.setUseXNNPACK(false).addDelegate(xnn)
            return options
        }
    }
}

/** xnn_threads.c. */
private object XnnNative {
    /** The delegate's handle, or 0 when XNNPACK's functions are not in LiteRT's library. */
    external fun create(threads: Int): Long

    external fun delete(handle: Long)
}
