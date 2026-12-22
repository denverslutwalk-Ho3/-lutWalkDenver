package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.HubRepository
import com.example.data.MistralClient
import com.example.data.SessionStore

class SlutWalkApp : Application() {
    lateinit var repository: HubRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        val sessionStore = SessionStore(this)
        val mistralClient = MistralClient()
        repository = HubRepository(
            context = this,
            database = database,
            sessionStore = sessionStore,
            mistralClient = mistralClient,
        )
    }
}
