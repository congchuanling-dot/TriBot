package com.believe.tribot

import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.UUID

/**
 * Generic BLE manager — no hardcoded UUIDs.
 * Scans all devices, discovers all services after connection,
 * user picks which characteristic to use for TX/RX.
 */
class BleManager(
    private val context: Context,
    private val callback: BleCallback
) {
    companion object {
        private const val SCAN_PERIOD_MS = 15_000L
        // Standard CCCD UUID for enabling notifications
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    interface BleCallback {
        fun onDeviceFound(device: BluetoothDevice, rssi: Int) {}
        fun onScanStarted() {}
        fun onScanFinished() {}
        fun onConnected(device: BluetoothDevice) {}
        fun onDisconnected(device: BluetoothDevice) {}
        fun onServicesDiscovered(services: List<ServiceInfo>) {}
        fun onDataReceived(data: ByteArray) {}
        fun onError(message: String) {}
    }

    data class ServiceInfo(
        val uuid: UUID,
        val characteristics: List<CharInfo>
    )

    data class CharInfo(
        val uuid: UUID,
        val properties: Int,
        val propertyNames: String
    ) {
        val canWrite get() = (properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                             (properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        val canNotify get() = (properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                              (properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
    }

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val btAdapter: BluetoothAdapter = btManager.adapter
    private val scanner: BluetoothLeScanner? = btAdapter.bluetoothLeScanner
    private val handler = Handler(Looper.getMainLooper())
    private val foundDevices = mutableSetOf<String>()

    private var bluetoothGatt: BluetoothGatt? = null
    private var txChar: BluetoothGattCharacteristic? = null
    private var rxChar: BluetoothGattCharacteristic? = null
    private var isScanning = false

    // ── Scan ──────────────────────────────────────────────

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            if (foundDevices.add(device.address)) {
                callback.onDeviceFound(device, result.rssi)
            }
        }
        override fun onScanFailed(errorCode: Int) {
            callback.onError("扫描失败，错误码: $errorCode")
        }
    }

    fun startScan() {
        if (isScanning) return
        foundDevices.clear()
        isScanning = true
        callback.onScanStarted()
        // null filter = see all devices
        scanner?.startScan(null, ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build(), scanCallback)
            ?: callback.onError("蓝牙扫描器不可用")
        handler.postDelayed({ stopScan() }, SCAN_PERIOD_MS)
    }

    fun stopScan() {
        if (isScanning) {
            isScanning = false
            scanner?.stopScan(scanCallback)
            callback.onScanFinished()
        }
    }

    // ── Connect / Disconnect ──────────────────────────────

    fun connect(device: BluetoothDevice) {
        stopScan()
        bluetoothGatt?.close()
        txChar = null
        rxChar = null
        bluetoothGatt = device.connectGatt(context, false, gattCallback)
    }

    fun disconnect() {
        bluetoothGatt?.disconnect()
    }

    fun close() {
        stopScan()
        bluetoothGatt?.close()
        bluetoothGatt = null
        txChar = null
        rxChar = null
    }

    val isConnected: Boolean get() = txChar != null || rxChar != null

    // ── Set TX / RX characteristic at runtime ─────────────

    fun setTxCharacteristic(serviceUuid: UUID, charUuid: UUID) {
        val service = bluetoothGatt?.getService(serviceUuid) ?: return
        txChar = service.getCharacteristic(charUuid)
    }

    fun setRxCharacteristic(serviceUuid: UUID, charUuid: UUID) {
        val service = bluetoothGatt?.getService(serviceUuid) ?: return
        val ch = service.getCharacteristic(charUuid) ?: return
        rxChar = ch
        // Enable notifications
        bluetoothGatt?.setCharacteristicNotification(ch, true)
        val desc = ch.getDescriptor(CCCD_UUID)
        desc?.let {
            it.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            bluetoothGatt?.writeDescriptor(it)
        }
    }

    // ── Send data ─────────────────────────────────────────

    fun send(data: ByteArray) {
        txChar?.let { ch ->
            ch.value = data
            ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            bluetoothGatt?.writeCharacteristic(ch)
        } ?: callback.onError("未设置发送通道 — 请先在特性列表中指定 TX")
    }

    fun send(text: String) = send(text.toByteArray())

    // ── GATT callback ─────────────────────────────────────

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        handler.post { gatt.discoverServices() }
                    } else {
                        handler.post { callback.onError("连接失败，状态: $status") }
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    handler.post {
                        txChar = null
                        rxChar = null
                        callback.onDisconnected(gatt.device)
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                handler.post { callback.onError("服务发现失败") }
                return
            }
            val services = gatt.services.map { svc ->
                ServiceInfo(
                    uuid = svc.uuid,
                    characteristics = svc.characteristics.map { ch ->
                        CharInfo(
                            uuid = ch.uuid,
                            properties = ch.properties,
                            propertyNames = propNames(ch.properties)
                        )
                    }
                )
            }
            handler.post {
                callback.onServicesDiscovered(services)
                callback.onConnected(gatt.device)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (rxChar != null && characteristic.uuid == rxChar!!.uuid) {
                handler.post { callback.onDataReceived(value) }
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────

    private fun propNames(props: Int): String = buildList {
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add("READ")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add("WRITE")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add("WRITE_NR")
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) add("NOTIFY")
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add("INDICATE")
    }.joinToString(" ")
}
