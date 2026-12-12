package com.amarhisab.app

import android.app.Application
import com.amarhisab.app.di.AppContainer

class AmarHisabApp : Application() {

    /** Shared dependencies. Set in onCreate, read-only everywhere else. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}