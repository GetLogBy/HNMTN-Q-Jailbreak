package com.getlogby.hnmtnq

import android.os.Build

data class DeviceGuardResult(
    val ok: Boolean,
    val summary: String,
    val reasons: List<String>,
)

/**
 * 只允许在本工作区验证过的 HNMTN-Q / 6.1.157 构建上运行。
 *
 * 这里刻意使用 Build.DEVICE / FINGERPRINT / DISPLAY 与 os.version，
 * 不依赖完整序列号或机型营销名。
 */
object DeviceGuard {
    const val DEVICE = "HNMTN-Q"
    const val KERNEL = "6.1.157-android14-11-g19a495a97bff"
    const val DISPLAY = "10.0.0.175(C00E157R103P1)"
    const val SDK = 36

    fun check(
        device: String = Build.DEVICE,
        fingerprint: String = Build.FINGERPRINT,
        display: String = Build.DISPLAY,
        kernel: String = System.getProperty("os.version").orEmpty(),
        sdk: Int = Build.VERSION.SDK_INT,
    ): DeviceGuardResult {
        val reasons = mutableListOf<String>()
        if (device != DEVICE && !fingerprint.contains(":$DEVICE:")) {
            reasons += "设备代号不是 $DEVICE"
        }
        if (!fingerprint.contains(DEVICE)) {
            reasons += "构建指纹不包含 $DEVICE"
        }
        if (!kernel.contains(KERNEL)) {
            reasons += "内核不是 $KERNEL"
        }
        if (!display.contains(DISPLAY)) {
            reasons += "构建不是 $DISPLAY"
        }
        if (sdk != SDK) {
            reasons += "Android SDK 不是 $SDK（当前 $sdk）"
        }
        return DeviceGuardResult(
            ok = reasons.isEmpty(),
            summary = "$device · Android $sdk · $kernel",
            reasons = reasons,
        )
    }
}
