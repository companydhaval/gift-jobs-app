package com.giftjobs.app

import android.app.Application
import com.giftjobs.app.work.JobAlerts

class JobsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        JobAlerts.createChannel(this)
        JobAlerts.schedule(this)
    }
}
