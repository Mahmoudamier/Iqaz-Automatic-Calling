package com.ranna.callingassistant

import android.app.Application
import com.ranna.callingassistant.di.AppContainer
import com.ranna.callingassistant.i18n.AppLocale
import com.ranna.callingassistant.service.CallNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class RannaApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // AppLocale starts at the system language; the persisted preference is applied
        // as soon as DataStore emits it, and the notification channels are renamed then.
        CallNotificationHelper.createChannels(this)
        appScope.launch {
            container.observeLanguage().collectLatest { language ->
                AppLocale.set(language)
                CallNotificationHelper.createChannels(this@RannaApplication)
            }
        }
    }
}
