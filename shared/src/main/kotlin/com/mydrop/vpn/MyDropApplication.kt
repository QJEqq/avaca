package com.mydrop.vpn

import com.mydrop.vpn.shared.R
import com.mydrop.vpn.core.model.StorePolicy
import android.app.Application
import com.mydrop.vpn.data.AppContainer

class MyDropApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        StorePolicy.init(resources.getBoolean(R.bool.play_store_build))
        container = AppContainer(this)
    }
}
