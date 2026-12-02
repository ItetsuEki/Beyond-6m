package com.itetsu.ma.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.itetsu.ma.R
import com.itetsu.ma.core.model.MaSettings

class SoundPlayer(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val pool = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val loaded = mutableSetOf<Int>()
    private var pending: Pair<Int, Float>? = null
    private var stream = 0
    private val sounds: Map<String, Int>

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (status == 0) loaded.add(id)
            pending?.takeIf { it.first == id }?.let { (sample, volume) ->
                pending = null
                if (status == 0) play(sample, volume)
            }
        }
        sounds = mapOf(
            "bowl" to R.raw.bowl, "wood" to R.raw.wood, "drop" to R.raw.drop,
            "chime" to R.raw.chime, "breath" to R.raw.breath, "koto" to R.raw.koto,
        ).mapValues { pool.load(context, it.value, 1) }
    }

    fun play(sound: String, settings: MaSettings) {
        val sample = sounds[sound]
        if (!settings.soundEnabled || sample == null || settings.volume <= 0f || audio.ringerMode == AudioManager.RINGER_MODE_SILENT) {
            pending = null
            if (stream != 0) pool.stop(stream)
            return
        }
        if (sample in loaded) {
            pending = null
            play(sample, settings.volume)
        } else pending = sample to settings.volume
    }

    private fun play(sample: Int, volume: Float) {
        if (audio.ringerMode != AudioManager.RINGER_MODE_SILENT) stream = pool.play(sample, volume, volume, 1, 0, 1f)
    }

    @Suppress("DEPRECATION")
    fun vibrate(settings: MaSettings, heavy: Boolean = false) {
        if (!settings.haptics) return
        val vibrator = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else context.getSystemService(Vibrator::class.java)
        if (!vibrator.hasVibrator()) return
        val effect = if (Build.VERSION.SDK_INT >= 29) {
            VibrationEffect.createPredefined(if (heavy) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK)
        } else VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
        vibrator.vibrate(effect)
    }
}
