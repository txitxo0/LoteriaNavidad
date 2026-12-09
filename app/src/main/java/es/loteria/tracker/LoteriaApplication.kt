package es.loteria.tracker

import android.app.Application

class LoteriaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Notifier.canales(this)
    }
}
