package com.pocketlinux.pocket_linux

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.CancellationException
import java.util.concurrent.Executors

/** Application-scoped owner. All observable updates pass through the main looper.
 * Epoch checks drop late data, including an obsolete QR and stale terminal bytes. */
internal object CliRuntime {
    private val worker=Executors.newSingleThreadExecutor()
    private val handler=Handler(Looper.getMainLooper())
    private var channel: MethodChannel?=null
    private val events=ArrayDeque<String>()
    private val birth=SystemClock.elapsedRealtime()
    private var phase="idle"
    private var error: String?=null
    private var png: ByteArray?=null
    @Volatile private var epoch=0L
    @Volatile private var session: CliSession?=null
    @Volatile private var grid=80 to 28
    private val replay=ArrayDeque<ByteArray>()
    private var bytes=0
    private var networkBound=false

    // Accessed on the main looper only. A resumed activity must not create a new epoch.
    private val traces = ArrayDeque<StartupTrace>()
    private var sequence = 0L
    private var created = 0L
    private val clock = { SystemClock.elapsedRealtimeNanos() }
    private fun begin(kind: String, origin: Long): StartupTrace {
        traces.lastOrNull()?.finish("interrupted")
        if (traces.size == 5) traces.removeFirst()
        return StartupTrace(++sequence,epoch,origin,clock,kind).also { traces.addLast(it) }
    }
    fun performance() = traces.reversed().joinToString("\n") { it.render() }
    fun activityCreated(app: Context) {
        created = clock()
        // Overlap framework startup and hashing. There is exactly one worker.
        if (phase=="idle") request(app.applicationContext,"start")
        if (phase=="chat" && session?.canWrite()==true && traces.lastOrNull()?.ended()==true)
            begin("resume",created)
    }
    fun foreground() {
        if (phase!="chat" || session?.canWrite()!=true) return
        val previous = traces.lastOrNull() ?: return
        val run = if(previous.ended()) begin("resume",clock()) else previous
        channel?.invokeMethod("frameRequest",mapOf("id" to epoch,"run" to run.id))
    }
    private fun finishFrame(id: Long?, seq: Long?): Boolean {
        val run = traces.lastOrNull() ?: return false
        if(id!=epoch || run.epoch!=epoch || run.id!=seq || phase!="chat" ||
            session?.canWrite()!=true || run.ended()) return false
        run.mark("to_chat_frame")
        return run.finish("frame")
    }

    fun connect(context: Context,target: MethodChannel,export: (String, MethodChannel.Result)->Unit,
                drawn: () -> Unit){
        val app=context.applicationContext
        if(!networkBound){
            val environment=CliEnvironment(app)
            networkBound=runCatching {
                requireNotNull(app.getSystemService(ConnectivityManager::class.java))
                    .registerDefaultNetworkCallback(object: ConnectivityManager.NetworkCallback(){
                        override fun onLinkPropertiesChanged(n: Network, properties: LinkProperties){
                            if(environment.base.isDirectory)runCatching{environment.refreshDns()}
                        }
                    })
            }.isSuccess
        }
        target.setMethodCallHandler { call,result ->
            when(call.method){
                "attach"->{
                    val newView = channel !== target && phase=="chat"
                    channel=target
                    traces.lastOrNull()?.mark("to_attach")
                    if(phase=="idle") request(app,"start") else {
                        publish()
                        if(phase=="chat" && newView){
                            replay.forEach { target.invokeMethod("data",it) }
                            if (replay.isNotEmpty()) session?.redraw=true
                        }
                    }
                    result.success(null)
                }
                "stop","logout","repair","login","start"->{
                    request(app,call.method)
                    result.success(null)
                }
                "resize"->{
                    if(channel!==target){ result.success(null);return@setMethodCallHandler }
                    val cols=call.argument<Int>("cols") ?: 80
                    val rows=call.argument<Int>("rows") ?: 28
                    grid=cols.coerceIn(64,320) to rows.coerceIn(18,180)
                    session?.dimensions=grid
                    result.success(null)
                }
                "write"->{
                    val data=call.arguments as? ByteArray
                    // A single tablet profile. Never enter the profile picker with Ctrl-P.
                    result.success(channel===target && phase=="chat" && data!=null && !data.contains(16.toByte()) &&
                        session?.write(data)==true)
                }
                "frame"->{
                    if(channel===target && finishFrame(call.argument<Number>("id")?.toLong(),
                            call.argument<Number>("run")?.toLong())) runCatching { drawn() }
                    result.success(null)
                }
                "diagnostics"->result.success(report(app))
                "export"->export(report(app),result)
                else->result.notImplemented()
            }
        }
    }
    fun disconnect(target: MethodChannel){
        target.setMethodCallHandler(null)
        if(channel===target)channel=null
    }
    private fun publish(){
        channel?.invokeMethod("state",mapOf("phase" to phase,"code" to error,"qr" to png,"id" to epoch,"run" to traces.lastOrNull()?.id))
    }
    private fun status(name: String,image: ByteArray?=null,code: String?=null){
        phase=name
        png=image
        error=code
        if(name!="chat"){replay.clear();bytes=0}
        if(name in listOf("error","signedOut","stopped")) traces.lastOrNull()?.finish(code ?: name)
        log(code ?: name)
        publish()
    }
    private fun log(text: String) {
        if(events.size>=64)events.removeFirst()
        events.addLast("+"+(SystemClock.elapsedRealtime()-birth)+"ms  "+text)
    }
    fun health(): String=phase+(error?.let{" / "+it} ?: "")
    private fun report(app: Context): String=buildString {
        appendLine("终端版微信 0.2.0-fast.1 / 22 · "+app.packageName)
        appendLine("Android API "+Build.VERSION.SDK_INT+" · "+Build.SUPPORTED_ABIS.joinToString())
        appendLine("Ubuntu Base 24.04.5 · PRoot 7266fb3 · wechat-cli 9579d94 · tablet")
        appendLine("空闲 "+StatFs(app.filesDir.path).availableBytes/1048576+" MiB   终端 "+
            grid.first+" × "+grid.second)
        appendLine("环境摘要 "+CliEnvironment.IMAGE.take(12)+"  程序摘要 "+CliEnvironment.CLI.take(12))
        appendLine("当前阶段 "+health())
        appendLine()
        appendLine("启动耗时 · 毫秒 · 子项包含在总耗时内")
        appendLine("first 首次 · cold 冷启 · resume 恢复 · upgrade 升级 · repair 修复")
        appendLine("frame 会话已绘制 · hit 复用自检 · read 前置同步次数")
        appendLine(performance())
        appendLine()
        events.forEach { appendLine(it) }
    }
    private fun request(app: Context,action: String){
        if(action=="start" && phase !in listOf("idle","stopped","signedOut","error")){
            publish();return
        }
        val current=++epoch
        val initial = if (current==1L && action=="start") {
            val spawned=android.os.Process.getStartElapsedRealtime()
            val requested=if(Build.VERSION.SDK_INT>=33)
                android.os.Process.getStartRequestedElapsedRealtime() else 0L
            (if (requested in 1L..spawned) requested else spawned)*1_000_000L
        } else clock()
        val trace = begin(action,initial)
        if(current==1L && created>=initial) trace.elapsed("activity_to_request",created)
        trace.mark("to_request")
        status(if(action=="stop" || action=="logout") "stopping" else "device")
        worker.execute {
            if(epoch!=current)return@execute
            fun post(callback: ()->Unit){handler.post { if(epoch==current)callback() }}
            if(action=="stop"){post{status("stopped")};return@execute}
            try{
                trace.mark("to_worker")
                val environment = CliEnvironment(app).also{it.trace=trace}
                val running=CliSession(environment,{epoch!=current},
                    { name,image ->post{status(name,image)} },
                    { data ->post{
                        if(phase=="chat"){
                            replay.addLast(data)
                            bytes+=data.size
                            while(bytes>384*1024)bytes-=replay.removeFirst().size
                            channel?.invokeMethod("data",data)
                        }
                    } },
                    { message->post{log(message)} })
                session=running
                running.dimensions=grid
                try {
                    running.run(action)
                } catch (problem: Problem) {
                    if (problem.code in setOf("EXEC","DISTRO","VERSION","TUI","TIME","PTY","DIGEST"))
                        runCatching { environment.invalidate() }
                    throw problem
                }
            }catch(_:CancellationException){
                // Next serialized request owns the UI.
            }catch(problem: Problem){
                post{status("error",code=problem.code)}
            }catch(_:LinkageError){
                post{status("error",code="JNI")}
            }catch(e: Exception){
                post{
                    // Avoid messages that can contain paths, secrets, or remote text.
                    log(e.javaClass.simpleName)
                    status("error",code=if(action=="logout")"LOGOUT" else "IO")
                }
            }finally{session=null}
        }
    }
}
