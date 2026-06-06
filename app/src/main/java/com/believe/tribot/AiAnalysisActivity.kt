package com.believe.tribot

import android.os.Bundle
import android.text.Editable
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.believe.tribot.databinding.ActivityAiAnalysisBinding
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class AiAnalysisActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "ai_prefs"
        private const val KEY_API_KEY = "deepseek_key"
        private const val API_URL = "https://api.deepseek.com/v1/chat/completions"
        private const val MODEL = "deepseek-chat"
    }

    private lateinit var b: ActivityAiAnalysisBinding
    private val executor = Executors.newSingleThreadExecutor()
    private var apiKey: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityAiAnalysisBinding.inflate(layoutInflater)
        setContentView(b.root)

        apiKey = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_API_KEY, null)

        // Build input summary
        val prefs = getSharedPreferences(BatterySettingsActivity.PREFS_NAME, MODE_PRIVATE)
        val batteryThreshold = prefs.getInt(BatterySettingsActivity.KEY_THRESHOLD, BatterySettingsActivity.DEFAULT_THRESHOLD)

        val isConnected = intent.getBooleanExtra("connected", false)
        val battery = intent.getStringExtra("battery") ?: "--"
        val temp = intent.getStringExtra("temperature") ?: "--"

        val inputSummary = """
连接状态: ${if (isConnected) "已连接" else "未连接"}
当前电量: $battery
设备温度: $temp
电量预警阈值: ${batteryThreshold}%
首页停留: ${MetricsCollector.homeTotalStayMs / 1000}秒
电量查看: ${MetricsCollector.batteryClicks}次
温度查看: ${MetricsCollector.tempClicks}次
帮助打开: ${MetricsCollector.helpOpens}次
错误触发: ${MetricsCollector.errorTriggers}次
        """.trimIndent()

        b.tvInputData.text = inputSummary
        b.tvApiKeyHint.text = if (apiKey != null) "✅ API Key 已配置" else "⚠ 点击下方按钮设置 API Key"

        b.btnSetKey.setOnClickListener { showKeyDialog() }

        b.btnAnalyze.setOnClickListener {
            if (apiKey.isNullOrBlank()) {
                showKeyDialog()
            } else {
                startAnalysis(inputSummary)
            }
        }
    }

    private fun showKeyDialog() {
        val editText = android.widget.EditText(this).apply {
            hint = "粘贴 DeepSeek API Key"
            setText(apiKey ?: "")
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle("设置 API Key")
            .setMessage("输入你的 DeepSeek API Key（仅保存在本地）")
            .setView(editText)
            .setPositiveButton("保存") { _, _ ->
                val key = editText.text.toString().trim()
                if (key.isNotBlank()) {
                    apiKey = key
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_API_KEY, key).apply()
                    b.tvApiKeyHint.text = "✅ API Key 已配置"
                    Toast.makeText(this, "Key 已保存", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun startAnalysis(inputSummary: String) {
        b.btnAnalyze.isEnabled = false
        b.progressBar.visibility = View.VISIBLE
        b.tvLoading.visibility = View.VISIBLE
        b.cardResult.visibility = View.GONE

        val metrics = MetricsCollector.withFakeFill()
        val metricSummary = metrics.joinToString("\n") { m ->
            "  - ${m.label}: ${m.value} (${if (m.severity == MetricsCollector.Severity.BAD) "⚠风险" else if (m.severity == MetricsCollector.Severity.WARN) "注意" else "良好"})"
        }

        val systemPrompt = """
你是一个专业的嵌入式设备健康分析助手。用户使用一个 BLE 蓝牙控制 APP 来操作 ESP32 机器人。

请根据用户提供的设备数据，给出简短、实用的分析：
1. 设备当前状况评估（一句话总结）
2. 需要注意的风险点（最多3条，每条一句话）
3. 建议操作（最多3条，每条一句话）

用中文回答，保持简洁。格式用 markdown，每条建议前用 emoji 标记。
不要用表格，直接分段。
        """.trimIndent()

        val userPrompt = """
请分析以下设备数据：

$inputSummary

人因指标：
$metricSummary
        """.trimIndent()

        val key = apiKey ?: return

        executor.execute {
            try {
                val url = URL(API_URL)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.doOutput = true
                conn.connectTimeout = 30_000
                conn.readTimeout = 60_000

                val requestBody = JSONObject().apply {
                    put("model", MODEL)
                    put("messages", JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "system")
                            put("content", systemPrompt)
                        })
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", userPrompt)
                        })
                    })
                    put("temperature", 0.7)
                    put("max_tokens", 1024)
                    put("stream", false)
                }

                val writer = OutputStreamWriter(conn.outputStream, "UTF-8")
                writer.write(requestBody.toString())
                writer.flush()
                writer.close()

                val responseCode = conn.responseCode
                val result: String
                if (responseCode in 200..299) {
                    val reader = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8"))
                    result = reader.readText()
                    reader.close()
                } else {
                    val reader = BufferedReader(InputStreamReader(conn.errorStream, "UTF-8"))
                    val errorBody = reader.readText()
                    reader.close()
                    throw Exception("API 返回 $responseCode: $errorBody")
                }

                val json = JSONObject(result)
                val choices = json.getJSONArray("choices")
                val message = choices.getJSONObject(0).getJSONObject("message")
                val content = message.getString("content")

                runOnUiThread {
                    b.btnAnalyze.isEnabled = true
                    b.progressBar.visibility = View.GONE
                    b.tvLoading.visibility = View.GONE
                    b.cardResult.visibility = View.VISIBLE
                    b.tvResult.text = content
                }
            } catch (e: Exception) {
                val msg = e.message ?: "未知错误"
                runOnUiThread {
                    b.btnAnalyze.isEnabled = true
                    b.progressBar.visibility = View.GONE
                    b.tvLoading.visibility = View.GONE
                    Toast.makeText(this@AiAnalysisActivity, "分析失败: $msg", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
