package com.arsenic.notify

import android.app.Application
import android.content.Context

class ArsenicApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        graph.channels.ensureBaseChannels()
    }
}

val Context.graph: AppGraph
    get() = (applicationContext as ArsenicApp).graph
