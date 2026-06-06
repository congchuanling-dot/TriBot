package com.believe.tribot

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.believe.tribot.BleManager.ServiceInfo
import com.believe.tribot.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity(), BleManager.BleCallback {

    private lateinit var b: ActivityMainBinding
    private lateinit var ble: BleManager
    private val handler = Handler(Looper.getMainLooper())
    private val rand = java.util.Random()

    private var scanAdapter: DeviceAdapter? = null
    private var scanDialog: AlertDialog? = null
    private var deviceConnected = false

    private val reqPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) showScanDialog()
        else toast("需要蓝牙权限才能扫描")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        ble = BleManager(this, this)
        MetricsCollector.onHomeEnter()

        // Dashboard 初始状态 —— 未连接时不显示假数据
        showDashboardOffline()
        startDashboardRefresh()

        // ── 电量/温度面板点击 ──
        b.cardBattery.setOnClickListener {
            MetricsCollector.onBatteryClick()
            startActivity(Intent(this, BatterySettingsActivity::class.java))
        }
        b.cardTemperature.setOnClickListener { MetricsCollector.onTempClick() }

        // ── BLE ──
        b.btnScan.setOnClickListener {
            if (hasBlePermissions()) showScanDialog() else requestBlePermissions()
        }
        b.btnDisconnect.setOnClickListener {
            MetricsCollector.onDeployCancel()
            ble.disconnect()
        }

        // ── D-pad ──
        b.btnForward.setOnClickListener { ble.send("FORWARD") }
        b.btnBackward.setOnClickListener { ble.send("BACKWARD") }
        b.btnLeft.setOnClickListener { ble.send("LEFT") }
        b.btnRight.setOnClickListener { ble.send("RIGHT") }
        b.btnStop.setOnClickListener { ble.send("STOP") }
        b.btnDeploy.setOnClickListener {
            MetricsCollector.onDeployPressed()
            ble.send("DEPLOY")
        }

        // ── 教程 / 应急 ──
        b.btnGuide.setOnClickListener {
            MetricsCollector.onHelpOpen()
            startActivity(Intent(this, GuideActivity::class.java).apply {
                putExtra(GuideActivity.EXTRA_TYPE, GuideActivity.TYPE_TUTORIAL)
            })
        }
        b.btnEmergency.setOnClickListener {
            MetricsCollector.onHelpOpen()
            startActivity(Intent(this, GuideActivity::class.java).apply {
                putExtra(GuideActivity.EXTRA_TYPE, GuideActivity.TYPE_EMERGENCY)
            })
        }

        // ── 人因分析 ──
        b.btnHumanFactors.setOnClickListener {
            MetricsCollector.onHomeLeave()
            startActivity(Intent(this, HumanFactorsActivity::class.java))
        }

        // ── AI 分析 ──
        b.btnAiAnalysis.setOnClickListener {
            startActivity(Intent(this, AiAnalysisActivity::class.java).apply {
                putExtra("connected", deviceConnected)
                putExtra("battery", b.tvBattery.text.toString())
                putExtra("temperature", b.tvTemperature.text.toString())
                putExtra("log", b.tvLog.text.toString())
            })
        }
    }

    override fun onResume() {
        super.onResume()
        MetricsCollector.onHomeEnter()
    }

    override fun onPause() {
        super.onPause()
        MetricsCollector.onHomeLeave()
    }

    override fun onBackPressed() {
        MetricsCollector.onBackPress()
        super.onBackPressed()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        ble.close()
        scanDialog?.dismiss()
        super.onDestroy()
    }

    // ── Dashboard ─────────────────────────────────────────

    private fun startDashboardRefresh() {
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (deviceConnected) refreshDashboard()
                handler.postDelayed(this, 10_000) // 10s 刷新一次，不跳
            }
        }, 10_000)
    }

    private fun showDashboardOffline() {
        b.tvBattery.text = "--"
        b.tvTemperature.text = "--°C"
    }

    private fun refreshDashboard() {
        if (!deviceConnected) return
        // 模拟电量在 65~95 之间缓慢变化
        val bat = 65 + (System.currentTimeMillis() / 30000 % 30).toInt()
        b.tvBattery.text = "$bat%"
        // 模拟温度在 33~42 之间
        val temp = 33 + ((System.currentTimeMillis() / 20000 + 3) % 10).toInt()
        b.tvTemperature.text = "$temp.${rand.nextInt(9)}°C"
    }

    private fun setDeviceAvailable(avail: Boolean) {
        deviceConnected = avail
        b.dotStatus.background = getDrawable(
            if (avail) R.drawable.dot_green else R.drawable.dot_red
        )
        b.tvDeviceStatus.text = getString(if (avail) R.string.online else R.string.offline)
        b.tvDeviceStatus.setTextColor(
            getColor(if (avail) R.color.status_online else R.color.status_offline)
        )
        if (!avail) showDashboardOffline() else refreshDashboard()
    }

    private fun enableControls(on: Boolean) {
        b.btnForward.isEnabled = on
        b.btnBackward.isEnabled = on
        b.btnLeft.isEnabled = on
        b.btnRight.isEnabled = on
        b.btnStop.isEnabled = on
        b.btnDeploy.isEnabled = on
        if (on) MetricsCollector.onDeployVisible()
    }

    // ── Scan dialog ───────────────────────────────────────

    private fun showScanDialog() {
        val adapter = DeviceAdapter { device -> ble.connect(device); scanDialog?.dismiss() }
        scanAdapter = adapter

        val view = LayoutInflater.from(this).inflate(R.layout.dialog_scan, null)
        val rv = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvDevices)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        scanDialog = AlertDialog.Builder(this)
            .setTitle("选择设备")
            .setView(view)
            .setNegativeButton("取消") { _, _ -> ble.stopScan() }
            .setOnDismissListener {
                ble.stopScan()
                scanAdapter = null
            }
            .create()

        ble.startScan()
        scanDialog?.show()
    }

    // ── Characteristic picker dialog ──────────────────────

    private fun showCharDialog(services: List<ServiceInfo>) {
        lateinit var adapter: CharAdapter
        adapter = CharAdapter(
            onSetTx = { svcUuid, chUuid ->
                ble.setTxCharacteristic(svcUuid, chUuid)
                adapter.markTx(svcUuid, chUuid)
            },
            onSetRx = { svcUuid, chUuid ->
                ble.setRxCharacteristic(svcUuid, chUuid)
                adapter.markRx(svcUuid, chUuid)
            }
        )
        adapter.setServices(services)

        val view = LayoutInflater.from(this).inflate(R.layout.dialog_chars, null)
        val rv = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvChars)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        AlertDialog.Builder(this)
            .setTitle("选择 TX / RX 通道")
            .setView(view)
            .setPositiveButton("完成") { _, _ ->
                if (adapter.hasTx && adapter.hasRx) {
                    enableControls(true)
                    toast("收发通道已就绪")
                } else {
                    toast("请分别选择 TX 和 RX 通道")
                }
            }
            .show()
    }

    // ── BleManager callbacks ──────────────────────────────

    override fun onDeviceFound(device: BluetoothDevice, rssi: Int) {
        scanAdapter?.addDevice(device, rssi)
    }

    override fun onScanStarted() {
        scanAdapter?.clear()
        b.tvBleStatus.setText(R.string.status_scanning)
    }

    override fun onConnected(device: BluetoothDevice) {
        b.tvBleStatus.text = getString(R.string.status_connected, device.name ?: device.address)
        b.btnDisconnect.isEnabled = true
        setDeviceAvailable(true)
    }

    override fun onServicesDiscovered(services: List<ServiceInfo>) {
        showCharDialog(services)
    }

    override fun onDisconnected(device: BluetoothDevice) {
        b.tvBleStatus.setText(R.string.status_idle)
        b.btnDisconnect.isEnabled = false
        enableControls(false)
        setDeviceAvailable(false)
    }

    override fun onDataReceived(data: ByteArray) {
        b.tvLog.append(String(data))
    }

    override fun onError(message: String) {
        MetricsCollector.onErrorTrigger()
        toast(message)
    }

    // ── Permissions ───────────────────────────────────────

    private fun hasBlePermissions(): Boolean {
        val perms = mutableListOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2)
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        return perms.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun requestBlePermissions() {
        val perms = mutableListOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2)
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            perms.add(Manifest.permission.BLUETOOTH)
        reqPermissions.launch(perms.toTypedArray())
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
