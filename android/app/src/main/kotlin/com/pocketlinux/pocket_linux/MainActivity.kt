package com.pocketlinux.pocket_linux

import android.app.ActivityManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import java.io.FileDescriptor
import java.io.PrintWriter
import android.os.StatFs
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var cli: MethodChannel? = null
    private var waiting: Pair<String,MethodChannel.Result>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        CliRuntime.activityCreated(applicationContext)
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
    }

    override fun onRestart() {
        CliRuntime.foreground()
        super.onRestart()
    }

    override fun dump(prefix: String, fd: FileDescriptor?, writer: PrintWriter, args: Array<out String>?) {
        writer.println(prefix+"PocketSession "+CliRuntime.health())
        writer.println(CliRuntime.performance())
        super.dump(prefix,fd,writer,args)
    }

    override fun cleanUpFlutterEngine(flutterEngine: FlutterEngine) {
        cli?.let(CliRuntime::disconnect)
        cli=null
        super.cleanUpFlutterEngine(flutterEngine)
    }

    @Suppress("DEPRECATION")
    private fun exportReport(text: String,result: MethodChannel.Result) {
        if (waiting!=null) { result.success(false);return }
        waiting=Pair(text,result)
        try {
            val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                type="text/plain"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_TITLE,"pocket-diagnostic.txt")
            }
            startActivityForResult(intent,4172)
        } catch (_:Exception) {
            waiting=null
            result.error("SAVE","文件选择器不可用",null)
        }
    }
    @Deprecated("Android legacy activity result")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        if(requestCode!=4172){super.onActivityResult(requestCode,resultCode,data);return}
        val request=waiting ?: return
        waiting=null
        val uri=data?.data
        if(resultCode!=RESULT_OK || uri==null){request.second.success(false);return}
        Thread {
            val ok=runCatching {
                requireNotNull(contentResolver.openOutputStream(uri,"wt")).use { it.write(request.first.toByteArray()) }
            }.isSuccess
            runOnUiThread {
                if(ok)request.second.success(true) else request.second.error("SAVE","无法写入",null)
            }
        }.start()
    }
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        cli=MethodChannel(flutterEngine.dartExecutor.binaryMessenger,"pocket_linux/cli").also {
            CliRuntime.connect(applicationContext,it,::exportReport) { reportFullyDrawn() }
        }

        // Screenshot protection is enabled only while a live login QR is shown.
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "pocket_linux/security")
            .setMethodCallHandler { call, result ->
                if (call.method != "setSecure") {
                    result.notImplemented()
                    return@setMethodCallHandler
                }
                val enabled = call.argument<Boolean>("enabled") ?: false
                if (enabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                result.success(null)
            }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "pocket_linux/ubuntu")
            .setMethodCallHandler { call, result ->
                if (call.method == "showDesktop") {
                    if (UbuntuRuntime.viewerPassword() == null) {
                        result.error("DESKTOP_UNAVAILABLE", "图形会话尚未就绪。", null)
                    } else {
                        startActivity(Intent(this, DesktopActivity::class.java))
                        result.success(null)
                    }
                } else {
                    UbuntuRuntime.handle(applicationContext, call.method, result)
                }
            }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "pocket_linux/device")
            .setMethodCallHandler { call, result ->
                if (call.method != "check") {
                    result.notImplemented()
                    return@setMethodCallHandler
                }

                try {
                    val memory = ActivityManager.MemoryInfo()
                    getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
                    val abis = Build.SUPPORTED_ABIS.toList()
                    result.success(
                        mapOf(
                            "manufacturer" to Build.MANUFACTURER,
                            "model" to Build.MODEL,
                            "androidVersion" to Build.VERSION.RELEASE,
                            "sdkInt" to Build.VERSION.SDK_INT,
                            "abis" to abis,
                            "availableBytes" to StatFs(filesDir.absolutePath).availableBytes,
                            "memoryBytes" to memory.totalMem,
                            "arm64Supported" to abis.contains("arm64-v8a"),
                        )
                    )
                } catch (error: RuntimeException) {
                    result.error("DEVICE_CHECK_FAILED", error.message, null)
                }
            }
    }
}
