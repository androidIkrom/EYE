package com.nungil.people

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nungil.debug.ReplayHostActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** TEMP: the backlit selfies from the phone's screen recordings through FaceIdentifier, with the phone's saved people. */
@RunWith(AndroidJUnit4::class)
class BacklitProbeTest {
    @get:Rule val host = ActivityScenarioRule(ReplayHostActivity::class.java)

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    @Test fun identify() {
        val faces = FaceIdentifier(context)
        val files = assets.list(DIR)!!.sorted()
        var named = 0
        var ms = 0L
        for (file in files) {
            val bitmap = assets.open("$DIR/$file").use { BitmapFactory.decodeStream(it) }
            val t = SystemClock.elapsedRealtime()
            val hits = faces.identify(bitmap)
            ms += SystemClock.elapsedRealtime() - t
            if (hits.isNotEmpty()) named++
            Log.i(TAG, "Backlit $file: ${hits.joinToString { "%s %.2f".format(it.name, it.score) }.ifEmpty { "-" }}")
            Thread.sleep(1050)
        }
        Log.i(TAG, "Backlit: ${files.size} frames, named in $named, ${ms / files.size} ms a frame")
        faces.close()
    }

    private companion object {
        const val TAG = "Nungil"
        const val DIR = "backlit"
    }
}
