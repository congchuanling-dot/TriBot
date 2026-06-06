package com.believe.tribot

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.believe.tribot.databinding.ActivityGuideBinding

class GuideActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TYPE = "type"
        const val TYPE_TUTORIAL = "tutorial"
        const val TYPE_EMERGENCY = "emergency"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityGuideBinding.inflate(layoutInflater)
        setContentView(b.root)

        val isEmergency = intent.getStringExtra(EXTRA_TYPE) == TYPE_EMERGENCY

        if (isEmergency) {
            b.tvGuideTitle.text = "应急指南"
            b.tvGuideContent.text = EMERGENCY_CONTENT
        } else {
            b.tvGuideTitle.text = "使用教程"
            b.tvGuideContent.text = TUTORIAL_CONTENT
        }
    }

    // ── You can edit these content strings directly ──────

    private val TUTORIAL_CONTENT = """
        欢迎使用 TriBot 控制台！

        【连接设备】
        1. 确保 ESP32 已上电
        2. 点击首页「扫描连接」按钮
        3. 在设备列表中选择你的 ESP32
        4. 连接成功后，会弹出特性列表
        5. 分别点击 [TX] 和 [RX] 选择收发通道
        6. 返回首页即可操控

        【手动控制】
        • 方向键控制机器人移动
        • 每次按下会发送对应指令到设备
        • 松开后自动发送停止指令

        【部署控制】
        • 点击部署按钮发送部署指令
        • 部署前请确认设备已就绪

        【接收数据】
        • 首页底部显示设备回传数据
        • 包含传感器数值、日志等
    """.trimIndent()

    private val EMERGENCY_CONTENT = """
        ⚠️ 应急处理指南

        【设备无响应】
        1. 检查 ESP32 供电是否正常
        2. 确认蓝牙是否已连接
        3. 尝试断开后重新连接
        4. 重启 ESP32 电源

        【机器人失控】
        1. 立即点击首页「停止」按钮
        2. 如无效，点击「断开」断开蓝牙
        3. 手动关闭 ESP32 电源

        【连接异常断开】
        1. 检查手机与设备距离（< 10 米）
        2. 避免障碍物遮挡
        3. 检查设备供电
        4. 重新扫描连接

        【温度过高】
        1. 立即停止运行
        2. 断开电源
        3. 等待设备冷却
        4. 检查散热是否正常
    """.trimIndent()
}
