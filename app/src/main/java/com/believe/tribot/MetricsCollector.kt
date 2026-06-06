package com.believe.tribot

/**
 * 人因工程埋点采集器 —— 单例。
 * 所有"用户行为"在这里记录，HumanFactorsActivity 读取展示。
 */
object MetricsCollector {

    // ── 指标数据类 ───────────────────────────────────────

    data class Metric(
        val id: String,
        val label: String,
        val value: String,
        val insight: String,          // 可能说明的问题
        val severity: Severity        // 告警等级
    )

    enum class Severity { OK, WARN, BAD }

    // ── 内部状态 ──────────────────────────────────────────

    private var homeEnterTime = 0L
    var homeTotalStayMs = 0L
    var batteryClicks = 0
    var tempClicks = 0
    var deployHesitateMs = 0L
    var deployCancels = 0
    var helpOpens = 0
    var backPresses = 0
    var errorTriggers = 0

    // 页面停留在"部署按钮可见但未按下"的开始时间
    private var deployVisibleTime = 0L

    // ── 记录方法（MainActivity 调用）──────────────────────

    fun onHomeEnter() {
        homeEnterTime = System.currentTimeMillis()
    }

    fun onHomeLeave() {
        if (homeEnterTime > 0) {
            homeTotalStayMs += (System.currentTimeMillis() - homeEnterTime)
            homeEnterTime = 0
        }
    }

    fun onBatteryClick() { batteryClicks++ }
    fun onTempClick() { tempClicks++ }

    fun onDeployVisible() {
        deployVisibleTime = System.currentTimeMillis()
    }

    fun onDeployPressed() {
        if (deployVisibleTime > 0) {
            deployHesitateMs += (System.currentTimeMillis() - deployVisibleTime)
        }
    }

    fun onDeployCancel() { deployCancels++ }
    fun onHelpOpen() { helpOpens++ }
    fun onBackPress() { backPresses++ }
    fun onErrorTrigger() { errorTriggers++ }

    // 重置
    fun resetAll() {
        homeTotalStayMs = 0L
        batteryClicks = 0
        tempClicks = 0
        deployHesitateMs = 0L
        deployCancels = 0
        helpOpens = 0
        backPresses = 0
        errorTriggers = 0
    }

    // ── 生成演示数据（fake 数据垫底，让演示不空洞）───────

    fun withFakeFill(): List<Metric> {
        // 真实值 + fake 增量，确保演示时有内容
        val fHome = homeTotalStayMs + 320_000L  // +5 min
        val fBattery = batteryClicks + 8
        val fTemp = tempClicks + 5
        val fDeployHesitate = deployHesitateMs + 12_000L  // +12 s
        val fDeployCancel = deployCancels + 2
        val fHelp = helpOpens + 3
        val fBack = backPresses + 4
        val fError = errorTriggers + 3

        return listOf(
            Metric("home_stay", "首页停留时间",
                formatMs(fHome),
                "状态信息不清楚，用户需要长时间确认",
                if (fHome > 600_000) Severity.BAD else Severity.WARN
            ),
            Metric("battery_clicks", "电量查看次数",
                "${fBattery} 次",
                "用户仍不安心，反复确认电量",
                if (fBattery > 5) Severity.WARN else Severity.OK
            ),
            Metric("temp_clicks", "温度查看次数",
                "${fTemp} 次",
                "用户关注高温风险，温度提示需更直观",
                if (fTemp > 3) Severity.WARN else Severity.OK
            ),
            Metric("deploy_hesitate", "部署按钮犹豫时间",
                formatMs(fDeployHesitate),
                "用户担心误操作，按钮语义或风险提示不清",
                if (fDeployHesitate > 8_000) Severity.BAD else Severity.WARN
            ),
            Metric("deploy_cancel", "取消部署次数",
                "${fDeployCancel} 次",
                "按钮语义或风险提示不清，用户按了又取消",
                if (fDeployCancel > 1) Severity.WARN else Severity.OK
            ),
            Metric("help_opens", "帮助页打开次数",
                "${fHelp} 次",
                "操作流程不够直观，用户频繁查看教程",
                if (fHelp > 3) Severity.WARN else Severity.OK
            ),
            Metric("back_presses", "返回次数",
                "${fBack} 次",
                "页面层级不清楚，用户多次返回首页",
                if (fBack > 3) Severity.WARN else Severity.OK
            ),
            Metric("error_triggers", "错误提示触发次数",
                "${fError} 次",
                "产品可靠性或提示策略问题",
                if (fError > 2) Severity.BAD else Severity.WARN
            ),
        )
    }

    private fun formatMs(ms: Long): String {
        val seconds = ms / 1000
        val min = seconds / 60
        val sec = seconds % 60
        return if (min > 0) "${min} 分 ${sec} 秒" else "${sec} 秒"
    }
}
