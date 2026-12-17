package com.propel.tiffin

import android.util.Log

/** The four assignment analytics moments are intentionally kept behind one small interface. */
interface Analytics {
    fun track(event: String)
}

class LogcatAnalytics : Analytics {
    override fun track(event: String) {
        Log.d("TIFFIN_ANALYTICS", event)
    }
}
