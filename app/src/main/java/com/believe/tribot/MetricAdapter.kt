package com.believe.tribot

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.believe.tribot.MetricsCollector.Metric
import com.believe.tribot.MetricsCollector.Severity
import com.believe.tribot.databinding.ItemMetricBinding

class MetricAdapter : RecyclerView.Adapter<MetricAdapter.VH>() {

    private var items = listOf<Metric>()

    fun submit(list: List<Metric>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemMetricBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, pos: Int) = holder.bind(items[pos])

    inner class VH(private val b: ItemMetricBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(m: Metric) {
            b.tvLabel.text = m.label
            b.tvValue.text = m.value
            b.tvInsight.text = "⚠ ${m.insight}"

            when (m.severity) {
                Severity.OK -> {
                    b.tvValue.setTextColor(b.root.context.getColor(R.color.status_online))
                    b.tvSeverity.text = "良好"
                    b.tvSeverity.background = b.root.context.getDrawable(R.drawable.badge_ok)
                }
                Severity.WARN -> {
                    b.tvValue.setTextColor(
                        android.graphics.Color.parseColor("#FF9800")
                    )
                    b.tvSeverity.text = "注意"
                    b.tvSeverity.background = b.root.context.getDrawable(R.drawable.badge_warn)
                }
                Severity.BAD -> {
                    b.tvValue.setTextColor(b.root.context.getColor(R.color.status_offline))
                    b.tvSeverity.text = "风险"
                    b.tvSeverity.background = b.root.context.getDrawable(R.drawable.badge_bad)
                }
            }
        }
    }
}
