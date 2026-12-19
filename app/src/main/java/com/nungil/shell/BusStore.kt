package com.nungil.shell

import android.content.Context
import android.util.Log
import com.nungil.core.transport.BusRoutes

/** The app's own file of Tashkent's official bus routes, read once (165 short lines, so on the calling thread). */
object BusStore {
    @Volatile private var loaded: BusRoutes? = null

    fun load(context: Context): BusRoutes = loaded ?: runCatching {
        context.assets.open("bus_routes.tsv").bufferedReader().use { BusRoutes.parse(it.readText()) }
    }.getOrElse {
        Log.w("Nungil", "No bus routes: ${it.message}")
        BusRoutes.EMPTY
    }.also { loaded = it }
}
