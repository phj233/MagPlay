package top.phj233.magplay

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.di.appModules
import top.phj233.magplay.engine.RqbitBridge

class MagPlayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PlatformStorage.init(this)
        RqbitBridge.initTls(this)
        startKoin {
            androidContext(this@MagPlayApplication)
            modules(appModules)
        }
    }
}
