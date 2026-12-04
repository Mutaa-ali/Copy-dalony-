package com.example

import android.app.Application
import com.example.util.AppLocaleManager

class DalonyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLocaleManager.applyProcessLocale(this)
    }
}
