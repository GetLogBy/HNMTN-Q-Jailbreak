package com.getlogby.hnmtnq

import android.content.Context
import android.system.Os
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * 由 Shizuku 以 shell(uid 2000 / u:r:shell:s0) 身份加载。
 *
 * 这个进程只负责执行命令和搬运文件；真正的内核操作全部在
 * /data/local/tmp/hnmtn-98260/timer_honor_x70 里完成。
 */
class HnmtnUserService(
    @Suppress("UNUSED_PARAMETER") context: Context,
) : IHnmtnService.Stub() {

    private companion object {
        const val WORK_DIR = "/data/local/tmp/hnmtn-98260"
        const val MAX_CAPTURE = 512 * 1024
        const val CHUNK = 8192
    }

    private val lock = Any()
    private var sink: FileOutputStream? = null
    private var sinkPath: String? = null

    override fun exec(command: String): String = synchronized(lock) {
        var process: Process? = null
        try {
            val work = File(WORK_DIR)
            runCatching { work.mkdirs() }
            val builder = ProcessBuilder("sh", "-c", command)
                .directory(work)
                .redirectErrorStream(true)
            builder.environment().apply {
                put("PATH", "/system/bin:/system/xbin:/vendor/bin:$WORK_DIR")
                put("HOME", WORK_DIR)
                put("TMPDIR", WORK_DIR)
            }
            process = builder.start()
            val buffer = ByteArrayOutputStream()
            val input: InputStream = process.inputStream
            val buf = ByteArray(CHUNK)
            var truncated = false
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                if (buffer.size() + n > MAX_CAPTURE) {
                    buffer.write(buf, 0, MAX_CAPTURE - buffer.size())
                    truncated = true
                    break
                }
                buffer.write(buf, 0, n)
            }
            val code = if (truncated) {
                runCatching { process.destroy() }
                -1
            } else {
                process.waitFor()
            }
            "$code\n" + buffer.toString(Charsets.UTF_8.name())
        } catch (t: Throwable) {
            runCatching { process?.destroy() }
            "-1\n$t"
        }
    }

    override fun fileOpen(path: String) = synchronized(lock) {
        runCatching { File(path).parentFile?.mkdirs() }
        runCatching { sink?.close() }
        sink = FileOutputStream(path, false)
        sinkPath = path
    }

    override fun fileWrite(chunk: ByteArray) = synchronized(lock) {
        val out = sink ?: throw IllegalStateException("fileOpen() 还没调用")
        out.write(chunk)
        out.flush()
    }

    override fun fileClose(mode: Int) = synchronized(lock) {
        val out = sink
        runCatching { out?.fd?.sync() }
        runCatching { out?.close() }
        sink = null
        val path = sinkPath ?: return@synchronized
        sinkPath = null
        runCatching { Os.chmod(path, mode) }
        Unit
    }

    override fun destroy() = synchronized(lock) {
        runCatching { sink?.close() }
        sink = null
        runCatching { System.exit(0) }
        Unit
    }
}
