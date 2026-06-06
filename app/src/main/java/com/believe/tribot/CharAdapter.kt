package com.believe.tribot

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.believe.tribot.BleManager.ServiceInfo
import com.believe.tribot.BleManager.CharInfo
import com.believe.tribot.databinding.ItemCharBinding
import java.util.UUID

class CharAdapter(
    private val onSetTx: (UUID, UUID) -> Unit,     // (serviceUuid, charUuid)
    private val onSetRx: (UUID, UUID) -> Unit
) : RecyclerView.Adapter<CharAdapter.VH>() {

    data class Row(
        val serviceUuid: UUID,
        val charInfo: CharInfo,
        val isTx: Boolean = false,
        val isRx: Boolean = false
    )

    private val rows = mutableListOf<Row>()

    fun setServices(services: List<ServiceInfo>) {
        rows.clear()
        for (svc in services) {
            for (ch in svc.characteristics) {
                rows.add(Row(svc.uuid, ch))
            }
        }
        notifyDataSetChanged()
    }

    fun markTx(serviceUuid: UUID, charUuid: UUID) {
        rows.forEachIndexed { i, r ->
            if (r.serviceUuid == serviceUuid && r.charInfo.uuid == charUuid)
                rows[i] = r.copy(isTx = true)
            else if (r.isTx) rows[i] = r.copy(isTx = false)
        }
        notifyDataSetChanged()
    }

    fun markRx(serviceUuid: UUID, charUuid: UUID) {
        rows.forEachIndexed { i, r ->
            if (r.serviceUuid == serviceUuid && r.charInfo.uuid == charUuid)
                rows[i] = r.copy(isRx = true)
            else if (r.isRx) rows[i] = r.copy(isRx = false)
        }
        notifyDataSetChanged()
    }

    val hasTx: Boolean get() = rows.any { it.isTx }
    val hasRx: Boolean get() = rows.any { it.isRx }

    override fun getItemCount() = rows.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemCharBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, pos: Int) = holder.bind(rows[pos])

    inner class VH(private val b: ItemCharBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(row: Row) {
            b.tvSvcUuid.text = "Service: ${row.serviceUuid}"
            b.tvCharUuid.text = "Char: ${row.charInfo.uuid}"
            b.tvProps.text = row.charInfo.propertyNames

            b.btnTx.text = if (row.isTx) "TX ✓" else "TX"
            b.btnRx.text = if (row.isRx) "RX ✓" else "RX"

            b.btnTx.isEnabled = row.charInfo.canWrite
            b.btnRx.isEnabled = row.charInfo.canNotify
            b.btnTx.alpha = if (row.charInfo.canWrite) 1f else 0.4f
            b.btnRx.alpha = if (row.charInfo.canNotify) 1f else 0.4f

            b.btnTx.setOnClickListener { onSetTx(row.serviceUuid, row.charInfo.uuid) }
            b.btnRx.setOnClickListener { onSetRx(row.serviceUuid, row.charInfo.uuid) }
        }
    }
}
