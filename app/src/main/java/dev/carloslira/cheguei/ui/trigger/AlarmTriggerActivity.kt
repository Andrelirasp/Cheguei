package dev.carloslira.cheguei.ui.trigger

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.carloslira.cheguei.domain.model.TriggerMode
import dev.carloslira.cheguei.ui.theme.ChegueiTheme

@AndroidEntryPoint
class AlarmTriggerActivity : ComponentActivity() {

    private val viewModel: AlarmTriggerViewModel by viewModels()

    private var triggerArgs by mutableStateOf<TriggerArgs?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        applyLockScreenFlags()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val args = parseTriggerArgs(intent)
        if (args == null) {
            finish()
            return
        }
        triggerArgs = args

        setContent {
            val isDismissed by viewModel.isDismissed.collectAsStateWithLifecycle()
            LaunchedEffect(isDismissed) {
                if (isDismissed) {
                    finish()
                }
            }

            val currentArgs = triggerArgs ?: return@setContent
            LaunchedEffect(currentArgs.alarmId) {
                viewModel.observeAlarm(currentArgs.alarmId)
            }
            ChegueiTheme {
                AlarmTriggerScreen(
                    label = currentArgs.label,
                    triggerMode = currentArgs.triggerMode,
                    onDismissed = { viewModel.dismissAlarm(currentArgs.alarmId) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val args = parseTriggerArgs(intent)
        if (args == null) {
            finish()
            return
        }
        triggerArgs = args
    }

    private fun applyLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun parseTriggerArgs(intent: Intent?): TriggerArgs? {
        if (intent == null) return null
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) {
            return null
        }
        val label = intent.getStringExtra(EXTRA_ALARM_LABEL).orEmpty()
        val triggerModeName = intent.getStringExtra(EXTRA_TRIGGER_MODE)
        val triggerMode = triggerModeName?.let { name ->
            runCatching { TriggerMode.valueOf(name) }.getOrNull()
        } ?: TriggerMode.ENTER

        return TriggerArgs(
            alarmId = alarmId,
            label = label,
            triggerMode = triggerMode,
        )
    }

    private data class TriggerArgs(
        val alarmId: Long,
        val label: String,
        val triggerMode: TriggerMode,
    )

    companion object {
        private const val EXTRA_ALARM_ID = "extra_alarm_id"
        private const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        private const val EXTRA_TRIGGER_MODE = "extra_trigger_mode"

        fun createIntent(
            context: Context,
            alarmId: Long,
            label: String,
            triggerMode: TriggerMode,
            newTask: Boolean = false,
        ): Intent = Intent(context, AlarmTriggerActivity::class.java).apply {
            flags = if (newTask) {
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            } else {
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_ALARM_LABEL, label)
            putExtra(EXTRA_TRIGGER_MODE, triggerMode.name)
        }
    }
}
