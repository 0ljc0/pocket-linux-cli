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

    fun connect(context: Context,target: MethodChannel,export: (String, MethodChannel.Result)->Unit){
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
                    channel=target
                    if(phase=="idle")request(app,"start") else {
                        publish()
                        if(phase=="chat"){
                            replay.forEach { target.invokeMethod("data",it) }
                            session?.redraw=true
                        }
                    }
                    result.success(null)
                }
                "stop","logout","repair","login","start"->{
                    request(app,call.method)
                    result.success(null)
                }
                "resize"->{
                    val cols=call.argument<Int>("cols") ?: 80
                    val rows=call.argument<Int>("rows") ?: 28
                    grid=cols.coerceIn(64,320) to rows.coerceIn(18,180)
                    session?.dimensions=grid
                    result.success(null)
                }
                "write"->{
                    val data=call.arguments as? ByteArray
                    // A single tablet profile. Never enter the profile picker with Ctrl-P.
                    result.success(phase=="chat" && data!=null && !data.contains(16.toByte()) &&
                        session?.write(data)==true)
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
        channel?.invokeMethod("state",mapOf("phase" to phase,"code" to error,"qr" to png,"id" to epoch))
    }
    private fun status(name: String,image: ByteArray?=null,code: String?=null){
        phase=name
        png=image
        error=code
        if(name!="chat"){replay.clear();bytes=0}
        log(code ?: name)
        publish()
    }
    private fun log(text: String) {
        if(events.size>=64)events.removeFirst()
        events.addLast("+"+(SystemClock.elapsedRealtime()-birth)/1000+"s  "+text)
    }
    fun health(): String=phase+(error?.let{" / "+it} ?: "")
    private fun report(app: Context): String=buildString {
        appendLine("Pocket Linux CLI 0.2.0-rc.1 / 21")
        appendLine("Android API "+Build.VERSION.SDK_INT+" · "+Build.SUPPORTED_ABIS.joinToString())
        appendLine("Ubuntu Base 24.04.5 · PRoot 7266fb3 · wechat-cli 9579d94 · tablet")
        appendLine("空闲 "+StatFs(app.filesDir.path).availableBytes/1048576+" MiB   终端 "+
            grid.first+" × "+grid.second)
        appendLine("环境摘要 "+CliEnvironment.IMAGE.take(12)+"  程序摘要 "+CliEnvironment.CLI.take(12))
        appendLine("当前阶段 "+health())
        appendLine()
        events.forEach { appendLine(it) }
    }
    private fun request(app: Context,action: String){
        if(action=="start" && phase !in listOf("idle","stopped","signedOut","error")){
            publish();return
        }
        val current=++epoch
        status(if(action=="stop" || action=="logout") "stopping" else "device")
        worker.execute {
            if(epoch!=current)return@execute
            fun post(callback: ()->Unit){handler.post { if(epoch==current)callback() }}
            if(action=="stop"){post{status("stopped")};return@execute}
            try{
                val running=CliSession(CliEnvironment(app),{epoch!=current},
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
                running.run(action)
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
