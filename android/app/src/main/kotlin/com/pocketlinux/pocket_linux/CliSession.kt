package com.pocketlinux.pocket_linux

import android.os.SystemClock
import android.system.OsConstants
import org.json.JSONObject
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CancellationException

/** One worker owns the PTY and reaps each child before starting the next.
 * Do not expose any output text, secrets or received messages to diagnostics. */
internal class CliSession(
    private val env: CliEnvironment,
    private val canceled: () -> Boolean,
    private val state: (String,ByteArray?) -> Unit,
    private val output: (ByteArray) -> Unit,
    private val record: (String) -> Unit
) {
    private val trace get() = env.trace
    fun canWrite() = accepting && !canceled()
    @Volatile var dimensions = 80 to 28
    @Volatile var redraw = false
    @Volatile private var accepting=false
    private val keys=ArrayBlockingQueue<ByteArray>(192)
    private var lastScan=0L
    private var shown=false
    private var scanned=false
    private var confirmed=false

    fun write(bytes: ByteArray): Boolean=accepting && bytes.size in 1..65536 && keys.offer(bytes)
    private fun checkActive() { if(canceled()) throw CancellationException() }
    private fun now()=SystemClock.elapsedRealtime()
    private fun step(name: String) { checkActive(); state(name,null) }
    private fun cli(vararg args: String, login: Boolean=false)=listOf(
        CliEnvironment.PROGRAM,"--config-dir",
        if(login) CliEnvironment.PENDING else CliEnvironment.CONFIG,
        "--profile","tablet"
    )+args

    private data class End(val code: Int,val tail: String)
    private enum class Mode { PROBE, CHECK, LOGIN, CHAT }

    private fun qrUpdate(tail: String) {
        if(!confirmed && tail.contains("Phone approved;")){
            confirmed=true
            env.qr.delete()
            step("approved")
        } else if(!confirmed && !scanned && tail.contains("Scanned; confirm")){
            scanned=true
            env.qr.delete()
            step("scanned")
        } else if(!shown && !scanned && !confirmed && now()-lastScan>=120){
            lastScan=now()
            if(env.qr.length() in 33L..4194304L){
                val png=env.qr.readBytes()
                if(png.size>32 && png[0]==0x89.toByte() &&
                    String(png,1,3,Charsets.US_ASCII)=="PNG" &&
                    String(png,png.size-8,4,Charsets.US_ASCII)=="IEND"){
                    trace.mark("to_qr")
                    shown=true
                    state("qr",png)
                }
            }
        }
    }

    private fun runChild(program: List<String>,mode: Mode,deadlineMs: Long): End {
        checkActive()
        val ui=mode==Mode.CHAT
        var size=dimensions
        // stdout of the bounded sync may contain messages. Discard it before reading.
        val args = env.command(program)
        val vars = env.variables()
        val started = trace.start()
        val handle = trace.time("proot.spawn") {
            Pty.spawn(args, vars, size.first, size.second, mode==Mode.CHECK)
        }
        if(handle<0){record("pty errno "+ -handle);throw Problem("PTY")}
        trace.count("spawn")
        if(mode==Mode.CHECK)trace.count("read")
        val pid=(handle ushr 32).toInt()
        val fd=handle.toInt()
        val buf=ByteArray(16384)
        val deadline=now()+deadlineMs
        var exit=Pty.RUNNING
        var pending: ByteArray?=null
        var position=0
        var tail=""
        var active=false
        var firstOutput=true
        try {
            while(true){
                checkActive()
                if(!active && now()>=deadline){
                    throw Problem(when(mode){
                        Mode.LOGIN -> if(shown) "EXPIRED" else "NET"
                        Mode.CHECK -> "SYNC_WAIT"
                        else -> "TIME"
                    })
                }
                if(ui){
                    if(size!=dimensions || redraw){
                        size=dimensions
                        if(redraw){
                            redraw=false
                            Pty.resize(fd,size.first+1,size.second)
                            Thread.sleep(45)
                        }
                        demand(Pty.resize(fd,size.first,size.second),"PTY")
                    }
                    if(pending==null){pending=keys.poll();position=0}
                    pending?.let {
                        val n=Pty.send(fd,it,position)
                        demand(n>=0,"PTY")
                        position+=n
                        if(position==it.size)pending=null
                    }
                }
                val delay=if(!ui)100 else if(pending!=null||keys.isNotEmpty()) 2 else 25
                val n=Pty.receive(fd,buf,delay)
                if(n>0){
                    if(firstOutput){
                        firstOutput=false
                        trace.elapsed("first_byte."+mode.name.lowercase(), started)
                    }
                    if(ui){
                        if(!active){
                            // Detect the alternate screen using reversible one-byte decoding
                            // so a split UTF-8 character is passed through unchanged.
                            tail=(tail+String(buf,0,n,Charsets.ISO_8859_1)).takeLast(32768)
                            val start=tail.indexOf("\u001b[?1049h")
                            if(start>=0){
                                trace.elapsed("tui.tty", started)
                                accepting=true
                                active=true
                                step("chat")
                                output(tail.substring(start).toByteArray(Charsets.ISO_8859_1))
                                tail=""
                            }
                        } else output(buf.copyOf(n))
                    } else tail=(tail+String(buf,0,n,Charsets.UTF_8)).takeLast(8192)
                }
                if(mode==Mode.LOGIN)qrUpdate(tail)
                if(exit==Pty.RUNNING)exit=Pty.status(pid)
                if(exit!=Pty.RUNNING && n<=0)break
                if(n<0)Thread.sleep(15)
            }
        } finally {
            if(ui && !active)trace.elapsed("tui.aborted", started)
            accepting=false
            try { if(exit==Pty.RUNNING)shutdown(pid,fd,active) }
            finally { Pty.closeMaster(fd);keys.clear() }
        }
        record(mode.name+" exit "+exit)
        checkActive()
        if(exit in 125..127 || exit==255)throw Problem("EXEC")
        if(ui && !active)throw Problem("TUI")
        return End(exit,tail)
    }
    private fun shutdown(pid: Int,fd: Int,tui: Boolean){
        val scratch=ByteArray(8192)
        fun waitFor(ms: Long): Boolean {
            val until=now()+ms
            while(now()<until){
                if(Pty.status(pid)!=Pty.RUNNING)return true
                if(Pty.receive(fd,scratch,35)<0)Thread.sleep(15)
            }
            return false
        }
        if(Pty.status(pid)!=Pty.RUNNING)return
        Pty.send(fd,if(tui)byteArrayOf(17) else byteArrayOf(3),0)
        if(waitFor(if(tui)1700 else 400))return
        Pty.signalGroup(pid,OsConstants.SIGTERM)
        if(waitFor(1100))return
        Pty.signalGroup(pid,OsConstants.SIGKILL)
        if(!waitFor(2000))throw Problem("STOP")
    }
    private fun localStatus(fresh: Boolean=false): Boolean {
        val status=runChild(cli("status",login=fresh),Mode.PROBE,35000)
        if(status.code!=0){
            if(status.tail.contains("invalid or unsupported native session") ||
               status.tail.contains("invalid native state.json"))return false
            throw Problem("STATUS")
        }
        // termenv can prefix the JSON with OSC 11 and DSR 6.
        val line=status.tail.lineSequence().mapNotNull { row ->
            val first=row.indexOf('{')
            val last=row.lastIndexOf('}')
            if(first>=0 && last>first)row.substring(first,last+1) else null
        }.firstOrNull { it.contains("\"logged_in\"") } ?: throw Problem("STATUS")
        val result=try { JSONObject(line) } catch(_:Exception){throw Problem("STATUS")}
        demand(result.optString("backend")=="native" && result.opt("logged_in") is Boolean,"STATUS")
        return result.getBoolean("logged_in")
    }
    private fun checkSaved(): Boolean {
        step("sync")
        val check=trace.time("sync.read") { runChild(cli("read","--json"),Mode.CHECK,75000) }
        return when (BootPolicy.sync(check.code,check.tail)) {
            BootPolicy.Sync.ACCEPT -> true
            BootPolicy.Sync.LOGIN -> false
            BootPolicy.Sync.BUSY -> throw Problem("BUSY")
            BootPolicy.Sync.REJECT -> throw Problem("SYNC_REJECT")
            BootPolicy.Sync.STATUS -> throw Problem("STATUS")
            BootPolicy.Sync.WAIT -> throw Problem("SYNC_WAIT")
        }
    }
    private fun login(){
        trace.count("qr")
        step("request")
        env.newLogin()
        try{
            val login=trace.time("login.qr_wait") { runChild(cli("login","--qr",CliEnvironment.QR,"--timeout","3m",
                login=true),Mode.LOGIN,200000) }
            if(login.code!=0)throw Problem(when{
                login.tail.contains("phone/LAN")->"CHALLENGE"
                login.tail.contains("rejected or expired")->"EXPIRED"
                login.tail.contains("authentication rejected")->"DENIED"
                login.tail.contains("deadline exceeded") && shown->"EXPIRED"
                login.tail.contains("no such host")||login.tail.contains("lookup ")->"DNS"
                login.tail.contains("timed out") || login.tail.contains("timeout") ||
                    login.tail.contains("connect:") || login.tail.contains("deadline")->"NET"
                login.tail.contains("QR image") || login.tail.contains("QR code")->"QR"
                else->"PAIR"
            })
            step("approved")
            demand(trace.time("login.confirm") { localStatus(true) },"STATE")
            checkActive()
            env.acceptLogin()
        }finally{env.clearPending()}
    }
    fun run(action: String){
        if(action=="logout"){
            env.logout()
            step("signedOut")
            return
        }
        val verified = trace.time("environment") {
            env.install(action=="repair",::checkActive,::step)
        }
        if (!verified) {
            step("ubuntu")
            val arch=trace.time("ubuntu.arch") {
                runChild(listOf("/usr/bin/dpkg","--print-architecture"),Mode.PROBE,45000)
            }
            demand(arch.code==0 && arch.tail.lines().any{it.trim()=="arm64"},"DISTRO")
            record("Ubuntu 24.04 / dpkg arm64 OK")
            val version=trace.time("cli.version") {
                runChild(cli("version"),Mode.PROBE,35000)
            }
            demand(version.code==0 && version.tail.contains("wechat-cli 0.3.0"),"VERSION")
            record("wechat-cli 0.3.0 / SHA-256 OK")
            checkActive()
            trace.time("receipt") { env.commitVerification() }
        } else {
            trace.count("hit")
            record("SHA-256 OK / reused dpkg arm64 + CLI version")
        }
        step("checking")
        val candidate = trace.time("login.local") { action!="login" && env.hasCandidate() }
        checkActive()
        demand(env.networkAvailable(),"NET")
        // Never authorize the TUI from a file or environment receipt. A saved
        // profile must pass a single bounded read. An explicit QR login uses
        // the original separate directory and status verification.
        if(!candidate || !checkSaved()) login()
        trace.mark("to_opening")
        step("opening")
        val end=runChild(cli("tui"),Mode.CHAT,60000)
        demand(end.code==0,"CLOSED")
        step("stopped")
    }
}
