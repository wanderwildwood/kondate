package com.wanderwildwood.kondate.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Tells a hand passed over the top of the phone from anything else that covers the sensor there:
 * covered and bare again within a moment is a wave; a hand that stays, a cloth or a pocket is not.
 * Nothing of Android in it, so it is tested on the JVM. Times are in milliseconds.
 */
class WaveDetector {
    private var known = false
    private var covered = false
    private var since = 0L
    private var waved = Long.MIN_VALUE / 2

    /** True when this reading ends a wave. */
    fun reading(near: Boolean, at: Long): Boolean {
        // What the sensor says on being asked is how things stand, not something that happened.
        if (!known) { known = true; covered = near; since = Long.MIN_VALUE / 2; return false }
        if (near == covered) return false
        covered = near
        if (near) { since = at; return false }
        val wave = at - since in SHORTEST..LONGEST && at - waved >= REST
        if (wave) waved = at
        return wave
    }

    companion object {
        const val SHORTEST = 30L
        const val LONGEST = 800L
        /** After a wave, the hand coming back the other way is not a second one. */
        const val REST = 1_000L
    }
}

/** Whether a wave goes to the next step in cook mode. Off until it is asked for in Settings. */
object HandWave {
    private const val PREFS = "cook"
    private const val KEY = "wave"
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    internal fun sensor(context: Context): Sensor? =
        context.applicationContext.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    /** A phone without the sensor is not offered the switch. */
    fun possible(context: Context) = sensor(context) != null
    fun on(context: Context) = prefs(context).getBoolean(KEY, false)
    fun set(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY, on).apply()
}

/** Calls [onWave] for each wave while this is on the screen and the app is in front; the sensor rests otherwise. */
@Composable
fun OnHandWave(onWave: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val wave by rememberUpdatedState(onWave)
    DisposableEffect(owner) {
        val sensor = HandWave.sensor(context)
        val manager = context.applicationContext.getSystemService(SensorManager::class.java)
        if (sensor == null || manager == null || !HandWave.on(context)) return@DisposableEffect onDispose { }
        var listener: SensorEventListener? = null
        fun stop() { listener?.let(manager::unregisterListener); listener = null }
        fun start() {
            stop()
            val detector = WaveDetector()
            listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val near = event.values[0] < minOf(sensor.maximumRange, 5f)
                    if (detector.reading(near, event.timestamp / 1_000_000)) wave()
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }.also { manager.registerListener(it, sensor, SensorManager.SENSOR_DELAY_UI) }
        }
        val watch = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) start() else if (event == Lifecycle.Event.ON_PAUSE) stop()
        }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch); stop() }
    }
}
