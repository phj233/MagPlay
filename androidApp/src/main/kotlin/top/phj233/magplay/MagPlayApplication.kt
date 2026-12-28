package top.phj233.magplay

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.di.appModules

class MagPlayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PlatformStorage.init(this)
        startKoin {
            androidContext(this@MagPlayApplication)
            modules(appModules)
        }
    }
}
