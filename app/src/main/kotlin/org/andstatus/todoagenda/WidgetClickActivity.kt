package org.andstatus.todoagenda

import android.app.Activity
import org.andstatus.todoagenda.EnvironmentChangedReceiver.Companion.dispatchWidgetAction

/** Runs widget clicks from a transparent activity so they can open other activities. */
class WidgetClickActivity : Activity() {
    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        try {
            dispatchWidgetAction(this, intent)
        } finally {
            finish()
        }
    }
}
