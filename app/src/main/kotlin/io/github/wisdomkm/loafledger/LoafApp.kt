package io.github.wisdomkm.loafledger

import android.app.Application
import android.util.Log
import io.github.wisdomkm.loafledger.adapters.deliverReminder
import io.github.wisdomkm.loafledger.composition.AppGraph

class LoafApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        val app = this
        graph.alarms.onDue = { Thread { deliverReminder(app) }.start() }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Log.e(
                "LoafLedger",
                "level=ERROR event=uncaught request_id=- module=app thread=${thread.name} error=${error.javaClass.simpleName}",
            )
            runCatching { graph.logger.logCrashSync(thread.name, error.javaClass.simpleName) }
            previous?.uncaughtException(thread, error)
        }
    }
}
