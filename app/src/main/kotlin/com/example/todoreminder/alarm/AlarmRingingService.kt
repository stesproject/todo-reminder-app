package com.example.todoreminder.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.todoreminder.MainActivity
import com.example.todoreminder.R
import com.example.todoreminder.TodoReminderApp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ActiveAlarm(
  val reminderId: Int,
  val title: String,
  val note: String,
  val cadenceLabel: String,
  val vibrate: Boolean,
  val triggerEpochMillis: Long,
  val defaultSnoozeMinutes: Int,
)

class AlarmRingingService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var mediaPlayer: MediaPlayer? = null
  private var audioManager: AudioManager? = null
  private var audioFocusRequest: AudioFocusRequest? = null
  private var vibrator: Vibrator? = null
  private var timeoutJob: Job? = null
  private val queuedAlarms = ArrayDeque<ActiveAlarm>()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP_ALARM -> {
        val targetId = intent.getIntExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1)
        handleStopRequest(targetId)
        return START_NOT_STICKY
      }
      ACTION_START_ALARM -> {
        val reminderId = intent.getIntExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1)
        if (reminderId == -1) {
          stopSelf()
          return START_NOT_STICKY
        }
        val incoming =
          ActiveAlarm(
            reminderId = reminderId,
            title = intent.getStringExtra(AlarmReceiver.EXTRA_TITLE).orEmpty().ifBlank { "Reminder" },
            note = intent.getStringExtra(AlarmReceiver.EXTRA_NOTE).orEmpty(),
            cadenceLabel = intent.getStringExtra(AlarmReceiver.EXTRA_CADENCE).orEmpty(),
            vibrate = intent.getBooleanExtra(AlarmReceiver.EXTRA_VIBRATE, true),
            triggerEpochMillis = intent.getLongExtra(AlarmReceiver.EXTRA_TRIGGER_MILLIS, System.currentTimeMillis()),
            defaultSnoozeMinutes = 10,
          )

        // Start foreground synchronously before any async work (required by Android 14-17).
        val current = _activeAlarm.value
        if (current == null || current.reminderId == incoming.reminderId) {
          activateAlarm(incoming)
        } else {
          if (queuedAlarms.none { it.reminderId == incoming.reminderId }) {
            queuedAlarms.addLast(incoming)
          }
          startForegroundForAlarm(current)
        }

        // Hydrate default snooze minutes from settings asynchronously.
        serviceScope.launch(Dispatchers.IO) {
          val app = applicationContext as? TodoReminderApp ?: return@launch
          val defaultSnooze = app.container.settingsRepository.settings.first().defaultSnoozeMinutes
          val active = _activeAlarm.value
          if (active != null && active.reminderId == incoming.reminderId) {
            val updated = active.copy(defaultSnoozeMinutes = defaultSnooze)
            _activeAlarm.value = updated
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NotificationChannels.ACTIVE_ALARM_NOTIFICATION_ID, buildAlarmNotification(updated))
          }
        }
      }
      else -> {
        if (_activeAlarm.value == null) stopSelf()
      }
    }
    return START_NOT_STICKY
  }

  private fun activateAlarm(alarm: ActiveAlarm) {
    _activeAlarm.value = alarm
    startForegroundForAlarm(alarm)
    startAlarmAudio()
    if (alarm.vibrate) {
      startVibration()
    } else {
      stopVibration()
    }
    scheduleAutoTimeout(alarm)
  }

  private fun startForegroundForAlarm(alarm: ActiveAlarm) {
    val notification = buildAlarmNotification(alarm)
    val fgsType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
      } else {
        0
      }
    ServiceCompat.startForeground(
      this,
      NotificationChannels.ACTIVE_ALARM_NOTIFICATION_ID,
      notification,
      fgsType,
    )
  }

  private fun buildAlarmNotification(alarm: ActiveAlarm) =
    NotificationCompat.Builder(this, NotificationChannels.CHANNEL_ALARM)
      .setSmallIcon(R.drawable.ic_notification_reminder)
      .setContentTitle(alarm.title)
      .setContentText(
        buildString {
          append(
            Instant.ofEpochMilli(alarm.triggerEpochMillis)
              .atZone(ZoneId.systemDefault())
              .toLocalTime()
              .format(TIME_FORMATTER),
          )
          if (alarm.cadenceLabel.isNotBlank()) {
            append(" · ")
            append(alarm.cadenceLabel)
          }
        },
      )
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setAutoCancel(false)
      .setFullScreenIntent(buildFullScreenPendingIntent(alarm), true)
      .setContentIntent(buildFullScreenPendingIntent(alarm))
      .addAction(
        0,
        "Snooze ${alarm.defaultSnoozeMinutes}m",
        buildActionPendingIntent(
          requestCode = alarm.reminderId * 100 + 1,
          action = AlarmActionReceiver.ACTION_SNOOZE,
          reminderId = alarm.reminderId,
          snoozeMinutes = alarm.defaultSnoozeMinutes,
        ),
      )
      .addAction(
        0,
        "Dismiss",
        buildActionPendingIntent(
          requestCode = alarm.reminderId * 100 + 2,
          action = AlarmActionReceiver.ACTION_DISMISS,
          reminderId = alarm.reminderId,
          snoozeMinutes = 0,
        ),
      )
      .build()

  private fun buildFullScreenPendingIntent(alarm: ActiveAlarm): PendingIntent {
    val activityIntent =
      Intent(this, AlarmRingingActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(AlarmReceiver.EXTRA_REMINDER_ID, alarm.reminderId)
      }
    return PendingIntent.getActivity(
      this,
      FULL_SCREEN_REQUEST_CODE,
      activityIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildActionPendingIntent(
    requestCode: Int,
    action: String,
    reminderId: Int,
    snoozeMinutes: Int,
  ): PendingIntent {
    val intent =
      Intent(this, AlarmActionReceiver::class.java).apply {
        this.action = action
        putExtra(AlarmActionReceiver.EXTRA_REMINDER_ID, reminderId)
        if (snoozeMinutes > 0) {
          putExtra(AlarmActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
      }
    return PendingIntent.getBroadcast(
      this,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun startAlarmAudio() {
    stopAlarmAudio()
    val alarmAttrs =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    audioManager = getSystemService(AudioManager::class.java)
    val focusReq =
      AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(alarmAttrs)
        .build()
    audioFocusRequest = focusReq
    audioManager?.requestAudioFocus(focusReq)

    val uriCandidates =
      listOfNotNull(
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
      )

    for (uri in uriCandidates) {
      val player = MediaPlayer()
      val prepared =
        runCatching {
          player.setAudioAttributes(alarmAttrs)
          player.setDataSource(this, uri)
          player.isLooping = true
          player.prepare()
          player.start()
        }.isSuccess
      if (prepared) {
        mediaPlayer = player
        return
      } else {
        runCatching { player.release() }
      }
    }
  }

  private fun stopAlarmAudio() {
    mediaPlayer?.let { player ->
      runCatching {
        if (player.isPlaying) player.stop()
      }
      runCatching { player.release() }
    }
    mediaPlayer = null
    audioFocusRequest?.let { req ->
      runCatching { audioManager?.abandonAudioFocusRequest(req) }
    }
    audioFocusRequest = null
  }

  @Suppress("DEPRECATION")
  private fun startVibration() {
    stopVibration()
    val vib =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
      } else {
        getSystemService(Vibrator::class.java)
      } ?: return
    if (!vib.hasVibrator()) return

    val pattern = longArrayOf(0, 500, 400, 500, 900)
    val effect = VibrationEffect.createWaveform(pattern, 0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val attrs = VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build()
      vib.vibrate(effect, attrs)
    } else {
      val audioAttrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ALARM)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      vib.vibrate(effect, audioAttrs)
    }
    vibrator = vib
  }

  private fun stopVibration() {
    runCatching { vibrator?.cancel() }
    vibrator = null
  }

  private fun scheduleAutoTimeout(alarm: ActiveAlarm) {
    timeoutJob?.cancel()
    timeoutJob =
      serviceScope.launch {
        delay(AUTO_TIMEOUT_MILLIS)
        postMissedNotification(alarm)
        if (alarm.reminderId != NotificationChannels.TEST_ALARM_ID) {
          val app = applicationContext as? TodoReminderApp
          app?.container?.reminderRepository?.dismissReminder(alarm.reminderId)
        }
        handleStopRequest(alarm.reminderId)
      }
  }

  private fun postMissedNotification(alarm: ActiveAlarm) {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val openPendingIntent =
      PendingIntent.getActivity(
        this,
        alarm.reminderId * 100 + 3,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(this, NotificationChannels.CHANNEL_UPCOMING)
        .setSmallIcon(R.drawable.ic_notification_reminder)
        .setContentTitle("Missed")
        .setContentText(alarm.title)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(openPendingIntent)
        .build()
    getSystemService(NotificationManager::class.java)
      ?.notify(NotificationChannels.missedNotificationId(alarm.reminderId), notification)
  }

  private fun handleStopRequest(targetId: Int) {
    val current = _activeAlarm.value
    if (targetId != -1 && current != null && current.reminderId != targetId) {
      queuedAlarms.removeIf { it.reminderId == targetId }
      return
    }
    timeoutJob?.cancel()
    val next = queuedAlarms.pollFirst()
    if (next != null) {
      activateAlarm(next)
    } else {
      stopAlarmAudio()
      stopVibration()
      _activeAlarm.value = null
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      stopSelf()
    }
  }

  override fun onDestroy() {
    timeoutJob?.cancel()
    stopAlarmAudio()
    stopVibration()
    _activeAlarm.value = null
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    const val ACTION_START_ALARM = "com.example.todoreminder.ACTION_START_ALARM"
    const val ACTION_STOP_ALARM = "com.example.todoreminder.ACTION_STOP_ALARM"

    private const val FULL_SCREEN_REQUEST_CODE = 700_001
    private const val AUTO_TIMEOUT_MILLIS = 5 * 60_000L
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private val _activeAlarm = MutableStateFlow<ActiveAlarm?>(null)
    val activeAlarm: StateFlow<ActiveAlarm?> = _activeAlarm.asStateFlow()
  }
}
