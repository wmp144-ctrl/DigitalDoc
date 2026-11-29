package com.digitaldoc.manager

import android.app.Application
import com.digitaldoc.manager.util.NotificationHelper
import com.digitaldoc.manager.util.ReminderScheduler
import com.digitaldoc.manager.util.ServiceLocator
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class DdmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        PDFBoxResourceLoader.init(this)
        NotificationHelper.createChannel(this)
        ReminderScheduler.schedule(this)
        ServiceLocator.storage.clearTemporaryFiles()
    }
}
