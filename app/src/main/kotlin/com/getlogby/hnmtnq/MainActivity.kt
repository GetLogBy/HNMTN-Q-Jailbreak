package com.getlogby.hnmtnq

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private val model: ExploitViewModel by viewModels()

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        model.onPermissionResult(grantResult == PackageManager.PERMISSION_GRANTED)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { Shizuku.addRequestPermissionResultListener(permListener) }

        setContent {
            val context = LocalContext.current
            var showConfirm by remember { mutableStateOf(false) }

            LaunchedEffect(model.openManager) {
                val pkg = model.consumeOpenManager() ?: return@LaunchedEffect
                val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    context.startActivity(intent)
                } else {
                    Toast.makeText(context, "打不开 $pkg", Toast.LENGTH_SHORT).show()
                }
            }

            HnmtnTheme {
                HnmtnApp(
                    model = model,
                    onConfirm = { showConfirm = true },
                    onOpenShizuku = { openShizuku() },
                    onOpenWireless = { openWirelessDebugging() },
                    onOpenManager = { openManager() },
                    onInstallShizuku = { openShizukuDownload() },
                    onCopyLog = { copyLogs() },
                )
            }

            if (showConfirm) {
                ConfirmDialog(
                    onDismiss = { showConfirm = false },
                    onConfirm = {
                        showConfirm = false
                        model.start()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(permListener) }
        super.onDestroy()
    }

    private fun openShizuku() {
        val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (intent != null) {
            runCatching { startActivity(intent) }
                .onFailure { toast("打不开 Shizuku：${it.message}") }
        } else {
            openShizukuDownload()
        }
    }

    private fun openShizukuDownload() {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://github.com/RikkaApps/Shizuku/releases"),
        )
        runCatching { startActivity(intent) }
            .onFailure { toast("没有浏览器可打开下载页") }
    }

    private fun openWirelessDebugging() {
        val hidden = Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS")
        val intent = when {
            hidden.resolveActivity(packageManager) != null -> hidden
            else -> Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        }
        runCatching { startActivity(intent) }
            .onFailure { toast("打不开开发者选项：${it.message}") }
    }

    private fun openManager() {
        val intent = packageManager.getLaunchIntentForPackage("me.weishu.kernelsu")
        if (intent != null) {
            runCatching { startActivity(intent) }
                .onFailure { toast("打不开 KernelSU 管理器：${it.message}") }
        } else {
            toast("未安装 KernelSU 管理器")
        }
    }

    private fun copyLogs() {
        val text = model.logs.joinToString("\n")
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("HNMTN-Q log", text))
        toast("日志已复制")
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF22D3EE),
    onPrimary = Color(0xFF00131A),
    secondary = Color(0xFF34D399),
    background = Color(0xFF0B1220),
    surface = Color(0xFF111C2E),
    surfaceVariant = Color(0xFF1A2940),
    onSurface = Color(0xFFE6F1FF),
    onSurfaceVariant = Color(0xFFA8B8CC),
    error = Color(0xFFF87171),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7490),
    onPrimary = Color.White,
    secondary = Color(0xFF047857),
    background = Color(0xFFF4F8FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE8F0F8),
    onSurface = Color(0xFF102033),
    onSurfaceVariant = Color(0xFF4A5B70),
    error = Color(0xFFB91C1C),
)

@Composable
private fun HnmtnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HnmtnApp(
    model: ExploitViewModel,
    onConfirm: () -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenWireless: () -> Unit,
    onOpenManager: () -> Unit,
    onInstallShizuku: () -> Unit,
    onCopyLog: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "HNMTN-Q 越狱",
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusCard(model)
            ActionCard(
                model = model,
                onConfirm = onConfirm,
                onOpenManager = onOpenManager,
                onCopyLog = onCopyLog,
            )
            WirelessCard(
                model = model,
                onOpenShizuku = onOpenShizuku,
                onOpenWireless = onOpenWireless,
                onInstallShizuku = onInstallShizuku,
            )
            LogCard(model, onCopyLog)
            FooterCard()
        }
    }
}

@Composable
private fun StatusCard(model: ExploitViewModel) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "设备状态",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                model.guard.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!model.guard.ok) {
                model.guard.reasons.forEach {
                    Text(
                        "• $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            StatusRow("Shizuku", model.shizukuLabel)
            StatusRow(
                "KernelSU",
                if (model.ksuLoaded) "已加载（越狱模式）" else "未加载",
                if (model.ksuLoaded) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusRow(
                "KSU 管理器",
                if (model.managerInstalled) "已安装" else "未安装",
            )
            StatusRow("SELinux", model.selinux)
            StatusRow("当前 uid", model.uid)
            StatusRow("模块签名强制", model.sigEnforce)
            if (model.processRunning) {
                Text(
                    "利用进程正在运行（不要 kill）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.width(108.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ActionCard(
    model: ExploitViewModel,
    onConfirm: () -> Unit,
    onOpenManager: () -> Unit,
    onCopyLog: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                model.success -> {
                    Text(
                        "KernelSU 越狱模式已加载",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        "打开 KernelSU 管理器确认显示“工作中 [越狱模式]”。" +
                            "重启后模块失效；本次启动的 sig_enforce=0 也会恢复。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenManager,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text("打开 KernelSU 管理器")
                    }
                }

                model.parked -> {
                    Text(
                        "利用进程已 park：不要 kill",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "park 后清理只能靠重启。请手动重启设备；重启后恢复原系统状态。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> {
                    Text(
                        "开始越狱",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (model.busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            model.stage.ifBlank { "执行中…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = model.canRun,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text(
                            if (model.busy) "执行中…" else "开始越狱（KernelSU 越狱模式）",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val reason = when {
                        !model.guard.ok -> "设备/内核不匹配，已禁用"
                        model.shizuku != ShizukuState.CONNECTED -> "请先完成 Shizuku 无线配对并授权"
                        model.processRunning -> "已有利用进程在运行，不要重复触发"
                        else -> null
                    }
                    if (reason != null) {
                        Text(
                            reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            model.lastError?.let { err ->
                Text(
                    err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { model.refresh() },
                    modifier = Modifier.weight(1f),
                    enabled = !model.busy,
                ) {
                    Text("刷新状态")
                }
                OutlinedButton(
                    onClick = onCopyLog,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("复制日志")
                }
            }
        }
    }
}

@Composable
private fun WirelessCard(
    model: ExploitViewModel,
    onOpenShizuku: () -> Unit,
    onOpenWireless: () -> Unit,
    onInstallShizuku: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Shizuku 前置权限（Android 无线配对）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "1. 安装并打开 Shizuku（moe.shizuku.privileged.api）。\n" +
                    "2. 连接 Wi-Fi，打开开发者选项 → 无线调试。\n" +
                    "3. 在 Shizuku 里选择“通过无线调试启动”，输入 Android 的配对码完成配对。\n" +
                    "4. 回到本应用，点“授权 Shizuku”，允许后即可开始。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp,
            )
            Text(
                "配对由 Shizuku 官方流程完成；本应用只申请 Shizuku 授权，不保存配对码。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = if (model.shizuku == ShizukuState.NOT_INSTALLED) {
                        onInstallShizuku
                    } else {
                        onOpenShizuku
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (model.shizuku == ShizukuState.NOT_INSTALLED) "安装 Shizuku"
                        else "打开 Shizuku",
                    )
                }
                OutlinedButton(
                    onClick = onOpenWireless,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("开发者选项")
                }
            }
            Button(
                onClick = { model.requestPermission() },
                modifier = Modifier.fillMaxWidth(),
                enabled = model.canRequestPermission,
            ) {
                Text("授权 Shizuku")
            }
        }
    }
}

@Composable
private fun LogCard(model: ExploitViewModel, onCopyLog: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "运行日志",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onCopyLog) {
                    Text("复制")
                }
            }
            if (model.logs.isEmpty()) {
                Text(
                    "还没有日志。完成 Shizuku 授权后点“开始越狱”。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                SelectionContainer {
                    Text(
                        model.logs.takeLast(120).joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterCard() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "HNMTN-Q Jailbreak ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "payload sha256 ${BuildConfig.PAYLOAD_SHA256}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "仅限用户自有/获授权的 HONOR X70（HNMTN-Q）研究使用；不刷分区、不解 Bootloader。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认开始越狱？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("将运行：/data/local/tmp/hnmtn-98260/timer_honor_x70 fake")
                Text("目标：触发一次 posix_cpu_timer UAF，零写 sig_enforce，伪造 full-cap cred，执行 ksud late-load --kmi android14-6.1 --package-name me.weishu.kernelsu。")
                Text("预期：KSU_LOADED，KernelSU 管理器显示“工作中 [越狱模式]”，SELinux 恢复 Enforcing。")
                Text("副作用：写入 /data/adb 的 KernelSU 数据；不刷 boot、不解 Bootloader、不改系统分区；重启后模块与 sig_enforce=0 都失效。")
                Text("最坏结果：内核 panic/重启；失败时进程可能 park（不退出、不可 kill）。")
                Text("恢复：park 时不要 kill，只能重启；重启后检查 SELinux=Enforcing、uid=2000、无 su。")
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("我已了解，开始")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
