package com.syedtechdevelopers.karachijobs

import android.app.Application
import com.syedtechdevelopers.karachijobs.ads.Ads
import com.syedtechdevelopers.karachijobs.data.Session

class KarachiJobsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.start(this)
        Ads.init(this)
    }
}
