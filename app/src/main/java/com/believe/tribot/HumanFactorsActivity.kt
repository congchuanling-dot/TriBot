package com.believe.tribot

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.believe.tribot.MetricsCollector.Severity
import com.believe.tribot.databinding.ActivityHumanFactorsBinding

class HumanFactorsActivity : AppCompatActivity() {

    private lateinit var b: ActivityHumanFactorsBinding
    private val adapter = MetricAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityHumanFactorsBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.rvMetrics.layoutManager = LinearLayoutManager(this)
        b.rvMetrics.adapter = adapter

        loadMetrics()

        b.btnReset.setOnClickListener {
            MetricsCollector.resetAll()
            loadMetrics()
        }
    }

    private fun loadMetrics() {
        val metrics = MetricsCollector.withFakeFill()
        adapter.submit(metrics)

        // 汇总卡片
        val badCount = metrics.count { it.severity == Severity.BAD }
        val warnCount = metrics.count { it.severity == Severity.WARN }
        b.tvTotalIssues.text = "${badCount + warnCount}"

        val top = metrics.maxByOrNull {
            when (it.severity) {
                Severity.BAD -> 3
                Severity.WARN -> 2
                Severity.OK -> 1
            }
        }
        b.tvTopIssue.text = top?.label ?: "—"
    }
}
