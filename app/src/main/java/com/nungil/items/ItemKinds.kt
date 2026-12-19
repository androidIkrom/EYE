package com.nungil.items

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.nungil.core.items.ThingKind
import com.nungil.core.scan.DetectionFilter
import com.nungil.core.scan.DetectorPlan
import com.nungil.data.AppDatabase
import com.nungil.data.SettingsStore
import com.nungil.scan.SharedModels
import kotlinx.coroutines.runBlocking

/**
 * The detector's kind of a saved item (ThingKind), from its saved photo: saved items are learned with the detector
 * off and saved as "object". Worker thread only: it reads Room and runs the detector once.
 */
object ItemKinds {
    fun of(context: Context, itemId: Long): String? = try {
        val item = runBlocking { AppDatabase.get(context).items().getItem(itemId) }
        val photo = item?.photoPath?.let { BitmapFactory.decodeFile(it) }
        if (photo == null) {
            null
        } else {
            val settings = SettingsStore(context).load()
            val detections = SharedModels.detector(context, DetectorPlan.modelFile(settings.model), settings.compute).use {
                DetectionFilter.keepAtLeast(it.model.detect(photo), ThingKind.MIN_SCORE)
            }
            ThingKind.of(detections).also {
                Log.i(TAG, "Item kind: ${item.name} is ${it ?: "no kind"} (${detections.joinToString { d -> "${d.label} %.2f".format(d.score) }})")
            }
        }
    } catch (e: Exception) {
        Log.i(TAG, "Item kind unknown: ${e.message}")
        null
    }

    private const val TAG = "Nungil"
}
