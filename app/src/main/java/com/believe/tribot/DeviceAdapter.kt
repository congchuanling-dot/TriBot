package com.believe.tribot

import android.bluetooth.BluetoothDevice
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.believe.tribot.databinding.ItemDeviceBinding

class DeviceAdapter(
    private val onDeviceClick: (BluetoothDevice) -> Unit
) : RecyclerView.Adapter<DeviceAdapter.ViewHolder>() {

    data class DeviceInfo(val device: BluetoothDevice, val rssi: Int)

    private val devices = mutableListOf<DeviceInfo>()

    fun addDevice(device: BluetoothDevice, rssi: Int) {
        devices.add(DeviceInfo(device, rssi))
        notifyItemInserted(devices.size - 1)
    }

    fun clear() {
        val count = devices.size
        devices.clear()
        notifyItemRangeRemoved(0, count)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDeviceBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(devices[position])
    }

    override fun getItemCount() = devices.size

    inner class ViewHolder(private val binding: ItemDeviceBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(info: DeviceInfo) {
            val name = info.device.name ?: "Unknown"
            binding.tvName.text = "$name  (${info.rssi} dBm)"
            binding.tvAddress.text = info.device.address
            binding.root.setOnClickListener { onDeviceClick(info.device) }
        }
    }
}
