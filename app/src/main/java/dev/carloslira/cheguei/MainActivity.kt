package dev.carloslira.cheguei

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.carloslira.cheguei.data.repository.AlarmRepository
import dev.carloslira.cheguei.service.LocationServiceController
import dev.carloslira.cheguei.service.MonitoringNotificationHelper
import dev.carloslira.cheguei.ui.home.HomeScreen
import dev.carloslira.cheguei.ui.theme.ChegueiTheme
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var alarmRepository: AlarmRepository

    @Inject
    lateinit var locationServiceController: LocationServiceController

    @Inject
    lateinit var monitoringNotificationHelper: MonitoringNotificationHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            ChegueiTheme {
                HomeScreen()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        monitoringNotificationHelper.cancelScheduleTapToStartNotification()
        lifecycleScope.launch {
            val hasEnabledAlarms = alarmRepository.observeAlarms()
                .firstOrNull()
                .orEmpty()
                .any { it.isEnabled }
            locationServiceController.syncMonitoring(hasEnabledAlarms)
        }
    }
}
