package pl.dlaflow.mobile

import android.app.Application

class DlaFlowMobileApplication : Application() {
    private var hasOpenedMainActivity = false

    internal fun consumeFirstMainActivityLaunch(): Boolean {
        if (hasOpenedMainActivity) return false
        hasOpenedMainActivity = true
        return true
    }
}
