package com.pocketlinux.pocket_linux

import android.content.Context
import android.net.ConnectivityManager
import android.os.StatFs
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.io.OutputStreamWriter
import java.security.SecureRandom
import java.util.concurrent.Executors

internal object UbuntuRuntime {
    private const val READY = "__POCKET_UBUNTU_READY__"
    private val worker = Executors.newSingleThreadExecutor()
    private val lock = Any()
    private val log = ArrayDeque<String>()
    private var operation: String? = null
    private var process: Process? = null
    private var input: OutputStreamWriter? = null
    private var ready = false
    private var desktopState = "idle"
    private var desktopPassword: String? = null
    private var wechatRunning = false

    fun viewerPassword(): String? = synchronized(lock) {
        desktopPassword.takeIf { desktopState == "ready" }
    }

    fun handle(context: Context, method: String, result: MethodChannel.Result) {
        val base = File(context.filesDir, "ubuntu")
        val root = File(base, "rootfs")
        val native = File(context.applicationInfo.nativeLibraryDir)
        val supported = File(native, "libpocket_proot.so").isFile
        synchronized(lock) {
            if (method == "status") {
                result.success(mapOf(
                    "supported" to supported,
                    "installed" to root.isDirectory,
                    "running" to (ready && process.isRunning()),
                    "active" to process.isRunning(),
                    "operation" to operation,
                    "desktopState" to desktopState,
                    "desktopPassword" to desktopPassword.takeIf { desktopState == "ready" },
                    "log" to log.joinToString("\n"),
                ))
                return
            }
            if (method !in listOf("install", "start", "stop", "writeProbe", "readProbe", "startDesktop", "stopDesktop", "openWechat")) {
                result.notImplemented()
                return
            }
            if (!supported || operation != null || desktopState == "preparing" && method == "stop") {
                result.error("UNAVAILABLE", "当前环境无法执行该操作。", null)
                return
            }
            operation = method
        }
        worker.execute {
            try {
                when (method) {
                    "install" -> install(context.applicationContext, base, root)
                    "start" -> start(context, base, root, native)
                    "stop" -> stop()
                    "writeProbe" -> send("printf '%s\\n' 'pocket-linux-ok' > /root/pocket-linux-test.txt && echo '已写入 /root/pocket-linux-test.txt'")
                    "readProbe" -> send("cat /root/pocket-linux-test.txt")
                    "startDesktop" -> startDesktop(context, base)
                    "openWechat" -> {
                        install(context, base, root)
                        start(context, base, root, native)
                        awaitState(20_000, "Ubuntu 启动超时。") { ready }
                        startDesktop(context, base)
                        awaitState(600_000, "图形会话准备失败或超时，请查看日志。") { desktopState == "ready" }
                        openWechat()
                    }
                    "stopDesktop" -> send("kill \"\$pocket_desktop_pid\" 2>/dev/null || true; wait \"\$pocket_desktop_pid\" 2>/dev/null || true")
                }
            } catch (error: Exception) {
                append("操作失败：${error.message ?: error.javaClass.simpleName}")
            } finally {
                synchronized(lock) { operation = null }
            }
        }
        result.success(null)
    }

    private fun append(line: String) = synchronized(lock) {
        if (log.size == 80) log.removeFirst()
        log.addLast(line.take(1000))
    }

    private fun install(context: Context, base: File, root: File) {
        if (root.isDirectory) return
        check(StatFs(context.filesDir.absolutePath).availableBytes >= 512L * 1024 * 1024) {
            "安装需要至少 512 MiB 可用空间。"
        }
        base.mkdirs()
        val staging = File(base, "installing")
        deleteTree(staging)
        check(staging.mkdir()) { "无法创建安装目录。" }
        val archive = File(base, "rootfs.tar.gz")
        try {
            append("正在解压 Ubuntu Base 24.04 ARM64…")
            context.assets.open("ubuntu-arm64.tgz").use { source ->
                archive.outputStream().use { source.copyTo(it) }
            }
            unpackUbuntu(archive,staging) { n -> if (n%15==0 || n==100) append("Ubuntu "+n+"%") }
            check(File(staging, "etc/os-release").isFile && File(staging, "bin/bash").isFile) {
                "Ubuntu 文件不完整。"
            }
            check(staging.renameTo(root)) { "无法保存 Ubuntu 文件。" }
            append("Ubuntu 已安装。")
        } finally {
            archive.delete()
            deleteTree(staging)
        }
    }

    private fun deleteTree(path: File) {
        val stat = try {
            Os.lstat(path.absolutePath)
        } catch (error: android.system.ErrnoException) {
            if (error.errno == OsConstants.ENOENT) return
            throw error
        }
        if (OsConstants.S_ISDIR(stat.st_mode)) path.listFiles()?.forEach(::deleteTree)
        check(path.delete()) { "无法清理安装临时目录。" }
    }

    private fun start(context: Context, base: File, root: File, native: File) {
        check(root.isDirectory) { "请先安装 Ubuntu。" }
        if (synchronized(lock) { process.isRunning() }) return
        val tmp = File(base, "tmp").apply { mkdirs() }
        val resolver = File(base, "resolv.conf")
        if (!resolver.exists()) resolver.createNewFile()
        refreshDns(context, resolver)
        val builder = ProcessBuilder(
            File(native, "libpocket_proot.so").absolutePath,
            "--kill-on-exit", "--link2symlink", "-0", "-r", root.absolutePath, "-w", "/root",
            "-b", "/dev", "-b", "/proc", "-b", "${resolver.absolutePath}:/etc/resolv.conf",
            "/usr/bin/env", "-i", "HOME=/root", "TERM=dumb", "TZ=${phoneTimeZoneId()}",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "/bin/bash", "--noprofile", "--norc", "-c",
            "cat /etc/os-release && dpkg --print-architecture && echo $READY && exec /bin/bash --noprofile --norc",
        ).directory(base).redirectErrorStream(true)
        builder.environment()["PROOT_LOADER"] = File(native, "libpocket_loader.so").absolutePath
        builder.environment()["PROOT_TMP_DIR"] = tmp.absolutePath
        builder.environment()["PROOT_NO_SECCOMP"] = "1"
        append("正在启动 Ubuntu…")
        val instance = builder.start()
        synchronized(lock) {
            process = instance
            input = instance.outputStream.writer()
            ready = false
        }
        Thread({
            try {
                instance.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        synchronized(lock) {
                            if (process === instance) {
                                when (line) {
                                    READY -> {
                                        ready = true
                                        append("Ubuntu 已启动。")
                                    }
                                    "__POCKET_DESKTOP_READY__" -> {
                                        desktopState = "ready"
                                        append("图形窗口已启动，等待本机 VNC 连接。")
                                    }
                                    "__POCKET_DESKTOP_CLOSED__" -> {
                                        desktopState = "idle"
                                        desktopPassword = null
                                        append("图形会话已结束。")
                                    }
                                    "__POCKET_WECHAT_CLOSED__" -> {
                                        wechatRunning = false
                                        append("微信进程已结束，请查看上方输出。")
                                    }
                                    else -> append(line)
                                }
                            }
                        }
                    }
                }
                append("Ubuntu 已退出（代码 ${instance.waitFor()}）。")
            } catch (error: Exception) {
                append("读取运行日志失败：${error.message}")
            } finally {
                synchronized(lock) {
                    if (process === instance) {
                        process = null
                        input = null
                        ready = false
                        desktopState = "idle"
                        desktopPassword = null
                        wechatRunning = false
                    }
                }
            }
        }, "ubuntu-output").start()
    }

    private fun refreshDns(context: Context, resolver: File) {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val network = connectivity.activeNetwork ?: return
        val servers = connectivity.getLinkProperties(network)?.dnsServers.orEmpty()
            .mapNotNull { it.hostAddress }
            .distinct()
            .take(3)
        if (servers.isNotEmpty()) {
            resolver.writeText(servers.joinToString(separator = "\n", postfix = "\n") { "nameserver $it" })
        }
    }

    private fun startDesktop(context: Context, base: File) {
        synchronized(lock) { if (desktopState != "idle") return }
        refreshDns(context, File(base, "resolv.conf"))
        val script = context.assets.open("start-desktop.sh").bufferedReader().use { it.readText() }
            .replace("\r\n", "\n").trimEnd()
        val random = SecureRandom()
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val password = (1..8).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
        synchronized(lock) {
            desktopState = "preparing"
            desktopPassword = password
        }
        try {
            send("bash -s -- $password <<'POCKET_DESKTOP_SCRIPT' &\n$script\nPOCKET_DESKTOP_SCRIPT\npocket_desktop_pid=\$!")
        } catch (error: Exception) {
            synchronized(lock) {
                desktopState = "idle"
                desktopPassword = null
            }
            throw error
        }
    }

    private fun send(command: String) = synchronized(lock) {
        check(ready && process.isRunning()) { "请先启动 Ubuntu。" }
        val stream = checkNotNull(input)
        stream.write("$command\n")
        stream.flush()
    }

    private fun awaitState(timeout: Long, message: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        while (!synchronized(lock) { condition() }) {
            check(synchronized(lock) { process.isRunning() } &&
                SystemClock.elapsedRealtime() < deadline) { message }
            if (timeout > 20_000) check(synchronized(lock) { desktopState != "idle" }) { message }
            Thread.sleep(100)
        }
    }

    private fun openWechat() = synchronized(lock) {
        if (wechatRunning) return@synchronized
        val password = checkNotNull(viewerPassword())
        send("(DISPLAY=:1 XAUTHORITY=/tmp/pocket-vnc.$password/Xauthority /usr/local/bin/pocket-wechat; echo __POCKET_WECHAT_CLOSED__) &")
        wechatRunning = true
        append("已请求启动微信。首次启动需要下载安装包。")
    }

    private fun stop() {
        val instance = synchronized(lock) { process } ?: return
        runCatching {
            instance.outputStream.write("if [ -n \"\$pocket_desktop_pid\" ]; then kill \"\$pocket_desktop_pid\" 2>/dev/null || true; wait \"\$pocket_desktop_pid\" 2>/dev/null || true; fi; exit\n".toByteArray())
            instance.outputStream.flush()
        }
        if (!waitForExit(instance, 3000)) {
            instance.destroy()
            check(waitForExit(instance, 2000)) { "Ubuntu 进程尚未退出，请重试。" }
        }
    }

    private fun waitForExit(instance: Process, timeoutMillis: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMillis
        while (instance.isRunning() && SystemClock.elapsedRealtime() < deadline) {
            Thread.sleep(50)
        }
        return !instance.isRunning()
    }

    private fun Process?.isRunning(): Boolean {
        if (this == null) return false
        return try {
            exitValue()
            false
        } catch (_: IllegalThreadStateException) {
            true
        }
    }
}
