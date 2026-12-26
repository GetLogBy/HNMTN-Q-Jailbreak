package com.getlogby.hnmtnq

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Shizuku shell 上下文访问层。
 *
 * Shizuku 的 newProcess() 是 private 的，普通 App 只能通过 UserService 拿到
 * 以 shell(uid 2000) 运行的进程。这里绑定 [HnmtnUserService]，再通过 AIDL
 * 执行命令、推送文件。
 */
object Shell {
    const val PERMISSION_REQUEST = 4201

    @Volatile
    private var service: IHnmtnService? = null

    @Volatile
    private var boundConnection: ServiceConnection? = null

    @Volatile
    private var boundArgs: Shizuku.UserServiceArgs? = null

    @Volatile
    private var lastError: String? = null

    @Volatile
    private var appContext: Context? = null

    fun alive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun granted(): Boolean = runCatching {
        alive() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestPermission() {
        runCatching { if (alive()) Shizuku.requestPermission(PERMISSION_REQUEST) }
    }

    fun providerUid(): Int = runCatching {
        if (alive()) Shizuku.getUid() else -1
    }.getOrDefault(-1)

    fun connected(): Boolean = service != null && isAlive()

    private fun isAlive(): Boolean = runCatching {
        service?.asBinder()?.isBinderAlive == true
    }.getOrDefault(false)

    fun error(): String? = lastError

    /**
     * 绑定 UserService；必须在非主线程调用（ServiceConnection 回调走主线程）。
     */
    @Synchronized
    fun connect(ctx: Context, timeoutMs: Long = 20_000): Boolean {
        if (service != null && isAlive()) return true
        if (boundConnection != null) disconnect()
        if (!granted()) {
            lastError = "Shizuku 未授权"
            return false
        }
        lastError = null

        val app = ctx.applicationContext
        appContext = app
        val args = Shizuku.UserServiceArgs(
            ComponentName(app.packageName, HnmtnUserService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(false)
            .version(BuildConfig.VERSION_CODE)

        val latch = CountDownLatch(1)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                service = runCatching { IHnmtnService.Stub.asInterface(binder) }.getOrNull()
                if (service == null) lastError = "UserService binder 转换失败"
                latch.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
                lastError = "UserService 已断开"
                latch.countDown()
            }
        }
        boundConnection = connection

        Handler(Looper.getMainLooper()).post {
            runCatching { Shizuku.bindUserService(args, connection) }
                .onFailure {
                    lastError = "bind 失败：$it"
                    latch.countDown()
                }
        }

        val done = runCatching { latch.await(timeoutMs, TimeUnit.MILLISECONDS) }.getOrDefault(false)
        if (!done || service == null) {
            if (lastError == null) lastError = "UserService 连接超时"
            runCatching { Shizuku.unbindUserService(args, connection, true) }
            boundConnection = null
            boundArgs = null
            return false
        }
        boundArgs = args
        return true
    }

    @Synchronized
    fun disconnect() {
        val args = boundArgs
        val conn = boundConnection
        if (args != null && conn != null) {
            runCatching { Shizuku.unbindUserService(args, conn, false) }
        }
        service = null
        boundConnection = null
        boundArgs = null
    }

    fun exec(command: String): Pair<Int, String> {
        val svc = service ?: return -1 to (lastError ?: "UserService 未连接")
        return try {
            val raw = svc.exec(command)
            val idx = raw.indexOf('\n')
            if (idx < 0) -1 to raw
            else (raw.substring(0, idx).toIntOrNull() ?: -1) to raw.substring(idx + 1)
        } catch (t: Throwable) {
            -1 to t.toString()
        }
    }

    fun pushFile(path: String, bytes: ByteArray, executable: Boolean = true): Pair<Int, String> {
        var last = -1 to "UserService 未连接"
        repeat(2) { attempt ->
            val svc = service ?: return last
            try {
                svc.fileOpen(path)
                val step = 256 * 1024
                var offset = 0
                while (offset < bytes.size) {
                    val n = minOf(step, bytes.size - offset)
                    svc.fileWrite(bytes.copyOfRange(offset, offset + n))
                    offset += n
                }
                svc.fileClose(if (executable) 493 else 420)
                return 0 to ""
            } catch (t: Throwable) {
                last = -1 to t.toString()
                disconnect()
                if (attempt == 0) {
                    val ctx = appContext ?: return last
                    connect(ctx)
                }
            }
        }
        return last
    }
}
