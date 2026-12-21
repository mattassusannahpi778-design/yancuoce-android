package com.yancuoce.app

import android.app.Application
import com.yancuoce.app.data.local.AppDatabase
import com.yancuoce.app.data.prefs.PreferencesStore
import com.yancuoce.app.data.repository.MistakeRepository
import com.yancuoce.app.network.CloudApiClient

class YanCuoCeApp : Application() {
    lateinit var repository: MistakeRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(this)
        val prefs = PreferencesStore(this)
        val api = CloudApiClient()
        repository = MistakeRepository(db, prefs, api)
    }
}
