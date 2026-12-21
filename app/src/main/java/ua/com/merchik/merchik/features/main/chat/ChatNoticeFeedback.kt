package ua.com.merchik.merchik.features.main.chat

import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R

internal class ChatNoticeFeedback(private val view: View) {
    private var pool: SoundPool? = null
    private var sample = 0
    private val notificationAudio by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    fun play() = signal(haptic = true)

    private fun signal(haptic: Boolean) {
        if (!view.isShown || !view.hasWindowFocus()) return
        try {
            val context = view.context
            val notifications = context.getSystemService(NotificationManager::class.java)
            if (notifications?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
            val mode = context.getSystemService(AudioManager::class.java)?.ringerMode ?: return
            if (mode == AudioManager.RINGER_MODE_SILENT) return
            if (haptic) vibrate()
            if (mode != AudioManager.RINGER_MODE_NORMAL) return

            val player = pool
            if (player == null) loadSound()
            else if (sample != 0) player.play(sample, 1f, 1f, 1, 0, 1f)
        } catch (error: RuntimeException) {
            release()
            Globals.writeToMLOG("ERROR", "ChatNoticeFeedback", error.toString())
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        try {
            val context = view.context
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            }
            if (vibrator?.hasVibrator() != true) return
            val pulse = VibrationEffect.createOneShot(80L, VibrationEffect.DEFAULT_AMPLITUDE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attributes = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_NOTIFICATION)
                    .build()
                vibrator.vibrate(pulse, attributes)
            } else {
                vibrator.vibrate(pulse, notificationAudio)
            }
        } catch (error: RuntimeException) {
            // A vibration failure must not silence the notification sound.
            Globals.writeToMLOG("ERROR", "ChatNoticeFeedback/vibrate", error.toString())
        }
    }

    private fun loadSound() {
        val player = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(notificationAudio).build()
        pool = player
        player.setOnLoadCompleteListener { loaded, id, status ->
            if (loaded !== pool) return@setOnLoadCompleteListener
            if (status != 0) {
                release()
                Globals.writeToMLOG("ERROR", "ChatNoticeFeedback", "Coin load status=$status")
                return@setOnLoadCompleteListener
            }
            sample = id
            // Recheck the window and sound mode after loading, without a second vibration.
            signal(haptic = false)
        }
        if (player.load(view.context, R.raw.chat_coin, 1) == 0) {
            release()
            Globals.writeToMLOG("ERROR", "ChatNoticeFeedback", "Cannot load Coin")
        }
    }

    fun release() {
        val player = pool
        pool = null
        sample = 0
        player?.release()
    }
}
