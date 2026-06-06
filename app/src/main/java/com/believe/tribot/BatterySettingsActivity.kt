package com.believe.tribot

import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.believe.tribot.databinding.ActivityBatterySettingsBinding

class BatterySettingsActivity : AppCompatActivity() {

    companion object {
        const val PREFS_NAME = "battery_prefs"
        const val KEY_THRESHOLD = "low_battery_threshold"
        const val DEFAULT_THRESHOLD = 20
    }

    private lateinit var b: ActivityBatterySettingsBinding
    private lateinit var prefs: SharedPreferences
    private var threshold = DEFAULT_THRESHOLD

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityBatterySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        threshold = prefs.getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD)

        updateUI()

        b.sliderThreshold.addOnChangeListener { _, value, _ ->
            threshold = value.toInt()
            b.tvSliderValue.text = "${threshold}%"
            b.tvThresholdValue.text = "${threshold}%"
            b.tvWarningHint.text = "当前设置：低于 ${threshold}% 时弹窗提醒充电"
        }

        b.btnMinus.setOnClickListener {
            threshold = (threshold - 5).coerceAtLeast(5)
            b.sliderThreshold.value = threshold.toFloat()
        }

        b.btnPlus.setOnClickListener {
            threshold = (threshold + 5).coerceAtMost(50)
            b.sliderThreshold.value = threshold.toFloat()
        }

        b.btnSave.setOnClickListener {
            prefs.edit().putInt(KEY_THRESHOLD, threshold).apply()
            setResult(RESULT_OK)
            finish()
            android.widget.Toast.makeText(this, "预警阈值已保存: ${threshold}%", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateUI() {
        b.sliderThreshold.value = threshold.toFloat()
        b.tvSliderValue.text = "${threshold}%"
        b.tvThresholdValue.text = "${threshold}%"
        b.tvWarningHint.text = "当前设置：低于 ${threshold}% 时弹窗提醒充电"
    }
}
