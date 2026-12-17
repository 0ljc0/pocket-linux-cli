package com.pocketlinux.pocket_linux

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.StatFs
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException

internal class Problem(val code: String) : Exception()
internal fun demand(p: Boolean, code: String) { if (!p) throw Problem(code) }

internal fun unpackUbuntu(archive: File, stage: File, emit: (Int) -> Unit) {
    UbuntuImage.extract(archive, stage, object : UbuntuImage.Fs {
        override fun chmod(f: File, mode: Int) = Os.chmod(f.path,mode)
        override fun link(target: String, f: File) = Os.symlink(target,f.path)
        override fun progress(n: Int) = emit(n)
    })
}

/**
 * Read the current Android device time zone instead of retaining a stale
 * java.util.TimeZone cache after the user changes the system time zone.
 */
internal fun phoneTimeZoneId(): String {
    java.util.TimeZone.setDefault(null)
    return java.util.TimeZone.getDefault().id
}

internal class CliEnvironment(private val context: Context) {
    companion object {
        // termenv 0.16.0 asks xterm for OSC 11 + DSR before Bubble Tea enters
        // the alternate screen. Flutter is not attached to that screen yet.
        // Use its tmux-compatible truecolor mode with our known dark palette.
        // No external multiplexer is required and no keystrokes are injected.
        const val TERMINAL = "tmux-256color"
        private val dnsLock = Any()
        const val IMAGE="cb94a51a350318b7bf3cf270ad601a4e10635e182e6047eb0e42d47e9e20cc60"
        const val CLI="2b5fb10b352e6c38a6272896cd87c48480a179365e346041fb0412a52a77ffb4"
        const val CA="e356a5219f234da64b8589947e3a6f1ed9fc0906358c8d354d804bf3c0ff2f12"
        const val PROOT="e4f3cf307474fdd64d4609f72f2eca379924edbf7dfd1592b33f78296cfaad0b"
        const val LOADER="2ce60d6548f5abdd0656b3042f26ba250779b38b47a8c0968ef4832a6b55df95"
        const val CONFIG="/root/.config/pocket-wechat"
        const val PENDING="/root/.config/new-login"
        const val QR="/root/.config/new-login/code.png"
        const val PROGRAM="/usr/local/bin/pocket-wechat"
    }
    var trace = StartupTrace.local()
    val base=File(context.filesDir.canonicalFile,"cli")
    private val home=File(base,"home")
    private val profile=File(home,".config/pocket-wechat")
    private val pending=File(home,".config/new-login")
    val qr=File(pending,"code.png")
    private val native=File(context.applicationInfo.nativeLibraryDir)
    private val proot=File(native,"libpocket_proot.so")
    private val loader=File(native,"libpocket_loader.so")
    private val tmp=File(base,"tmp")
    private val dns=File(base,"resolv.conf")
    private val root=File(base,"system")
    private val marker=File(root,".pocket-linux")
    private val binary=File(root,PROGRAM.removePrefix("/"))
    private val certs=File(root,"etc/ssl/certs/ca-certificates.crt")
    // The command path, dynamic loader and architecture probe are pinned to
    // the original Ubuntu image. A receipt alone never vouches for a file.
    private val systemDigests = mapOf(
        "usr/lib/os-release" to "87458b3b1f1ca0e5c693ade771de7007c3783bdc692fa6b39eb6414bf2af2763",
        "usr/bin/dpkg" to "32cf5b3ab2fd7166eb9bbb9aea29efbe552c520907641207020fc5f031e24888",
        "usr/bin/env" to "d38fa7db8452a564868961fd5e9a0aa787095676b0fd6e497b766ac40ec65c8b",
        "usr/bin/bash" to "af955ef55333c8fc9c5aa50df91ad1a629d9a79a9afa125cd5e9629585f78015",
        "usr/lib/aarch64-linux-gnu/ld-linux-aarch64.so.1" to "49005ef8e9db9a45691ff875e6ca18dd8723c7ec5c1a863a276a1186dbf22774",
        "usr/lib/aarch64-linux-gnu/libmd.so.0.1.0" to "30d117046ce9405745e0d0d4722cff121f532913180bbb9425b38d076319ac08",
        "usr/lib/aarch64-linux-gnu/libselinux.so.1" to "bc36fbbc9f066f882948ba3429f272cc75840a096e0a3e3461c3badaed18c5ba",
        "usr/lib/aarch64-linux-gnu/libpcre2-8.so.0.11.2" to "aa4e91ff910dbb8e40472ed4fcaaeebfef19ad13fe925d9ed8e22e87d45ce13b",
        "usr/lib/aarch64-linux-gnu/libc.so.6" to "6e3cc56b98887cb3cc2a9fe78b6dd4610184aa27bd05d592cb287db93e82d494"
    )
    private val receipt = File(base, ".verified")
    private var proof = ""
    private var replaced = false
    private val buffer by lazy { ByteArray(131072) }

    @Suppress("DEPRECATION")
    private fun buildStamp(): String {
        // The app_process probe has no installed APK or PackageManager.
        if (context.applicationInfo.sourceDir == null) return "probe"
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return listOf(info.packageName, info.versionCode, info.lastUpdateTime).joinToString("/")
    }
    private fun regular(f: File): Boolean = try {
        OsConstants.S_ISREG(Os.lstat(f.path).st_mode)
    } catch (_: ErrnoException) { false }

    fun invalidate() {
        proof = ""
        if (receipt.exists()) demand(receipt.delete(), "IO")
    }
    fun commitVerification() {
        if (proof.isEmpty()) return
        val tmpFile = File.createTempFile(".verified-", ".tmp", base)
        try {
            tmpFile.outputStream().use { out ->
                out.write(proof.toByteArray())
                out.fd.sync()
            }
            Os.chmod(tmpFile.path, 384)
            Os.rename(tmpFile.path,receipt.path)
        } finally { tmpFile.delete() }
    }

    // No credentials are parsed in Android. A candidate must still pass
    // upstream's profile selection, validation and full network read.
    fun hasCandidate(): Boolean {
        for (path in listOf("native/state.json","profiles/tablet/native/state.json")) {
            val stat = try { Os.lstat(File(profile,path).path) }
            catch (e: ErrnoException) {
                if (e.errno == OsConstants.ENOENT) continue
                throw Problem("STATUS")
            }
            demand(OsConstants.S_ISREG(stat.st_mode),"STATUS")
            return true
        }
        return false
    }
    private val connectivity=context.getSystemService(ConnectivityManager::class.java)

    private fun directory(file: File) {
        demand(file.isDirectory || file.mkdirs(),"SPACE")
        val stat=Os.lstat(file.path)
        demand(OsConstants.S_ISDIR(stat.st_mode),"DIGEST")
        if ((stat.st_mode and 4095) != 448) Os.chmod(file.path,448)
    }
    private fun stream(input: InputStream, dst: File?=null, check: () -> Unit={}): String {
        val digest=trace.time("sha256") { MessageDigest.getInstance("SHA-256") }
        dst?.outputStream().use { out ->
            val buf=buffer
            while (true) {
                check()
                val n=input.read(buf)
                if(n<0) break
                trace.time("sha256") { digest.update(buf,0,n) }
                out?.write(buf,0,n)
            }
            out?.fd?.sync()
        }
        return trace.time("sha256") {
            val hex = "0123456789abcdef"
            buildString(64) {
                for (b in digest.digest()) {
                    append(hex[(b.toInt() ushr 4) and 15])
                    append(hex[b.toInt() and 15])
                }
            }
        }
    }
    private fun matches(file: File, hash: String) =
        regular(file) && file.inputStream().use { stream(it) } == hash

    private fun asset(name: String, dest: File, hash: String, mode: Int, check: () -> Unit) {
        if (matches(dest,hash)) {
            if ((Os.lstat(dest.path).st_mode and 4095) != mode) {
                replaced=true
                Os.chmod(dest.path,mode)
            }
            return
        }
        replaced=true
        val parent=requireNotNull(dest.parentFile)
        demand(parent.isDirectory || parent.mkdirs(),"SPACE")
        demand(parent.canonicalFile == parent.absoluteFile,"DIGEST")
        val part=File(parent,dest.name+".part")
        remove(part)
        demand(part.createNewFile(), "IO")
        try {
            val actual=context.assets.open(name).use { stream(it,part,check) }
            demand(actual==hash,"DIGEST")
            Os.chmod(part.path,mode)
            Os.rename(part.path,dest.path)
        } finally { part.delete() }
    }
    // Never descend through guest symlinks.
    private fun remove(f: File) {
        val stat=try { Os.lstat(f.path) } catch(e: ErrnoException) {
            if(e.errno==OsConstants.ENOENT) return else throw e
        }
        if(OsConstants.S_ISDIR(stat.st_mode)){
            Os.chmod(f.path,448)
            f.listFiles()?.forEach(::remove)
        }
        Os.remove(f.path)
    }
    private fun healthy(dir: File): Boolean {
        if(dir.canonicalFile != dir.absoluteFile) return false
        try {
            if(Os.readlink(File(dir,"lib").path)!="usr/lib" ||
                Os.readlink(File(dir,"usr/lib/ld-linux-aarch64.so.1").path)!="aarch64-linux-gnu/ld-linux-aarch64.so.1" ||
                Os.readlink(File(dir,"usr/lib/aarch64-linux-gnu/libmd.so.0").path)!="libmd.so.0.1.0" ||
                Os.readlink(File(dir,"usr/lib/aarch64-linux-gnu/libpcre2-8.so.0").path)!="libpcre2-8.so.0.11.2")
                return false
        } catch (_: ErrnoException) { return false }
        return systemDigests.all { (name, digest) ->
            val file = File(dir,name)
            regular(file) && file.canonicalFile == file.absoluteFile &&
                (!name.startsWith("usr/bin/") || (Os.stat(file.path).st_mode and 64) != 0) &&
                matches(file,digest)
        }
    }
    fun install(repair: Boolean, check: () -> Unit, stage: (String) -> Unit): Boolean {
        replaced=false
        proof=""
        directory(base)
        val stamp = buildStamp()
        val old = if(regular(receipt) && receipt.length() in 1L..4096L)
            runCatching { receipt.readText() }.getOrNull() else null
        val scene = BootPolicy.scene(repair,root.exists() || File(base,"previous").exists(),old,stamp)
        trace.scenario(scene)
        if(scene!="cold") invalidate()
        stage("device")
        demand(Build.SUPPORTED_64_BIT_ABIS.contains("arm64-v8a"),"ABI")
        demand(proot.canExecute() && loader.canExecute() && matches(proot,PROOT) && matches(loader,LOADER),"RUNTIME")
        directory(home)
        directory(tmp)
        directory(File(home,".config"))
        directory(profile)
        clearPending()
        val stageRoot=File(base,"installing")
        val previous=File(base,"previous")
        val archive=File(base,"ubuntu.tgz")
        if(!root.exists() && previous.isDirectory) Os.rename(previous.path,root.path)
        remove(stageRoot)
        remove(previous)
        check()
        val valid=!repair && regular(marker) && marker.length()==64L &&
            marker.readText()==IMAGE && trace.time("ubuntu.files") { healthy(root) }
        if(!valid) {
            if (scene=="cold") trace.scenario("repair")
            replaced=true
            invalidate()
            demand(StatFs(base.path).availableBytes>320L*1024*1024,"SPACE")
            stage("image")
            directory(stageRoot)
            try {
                asset("ubuntu-arm64.tgz",archive,IMAGE,384,check)
                stage("unpack")
                try {
                    trace.time("unpack") { unpackUbuntu(archive,stageRoot) { n -> check(); stage("unpack_"+n) } }
                } catch(e: CancellationException) { throw e }
                  catch(_: Exception) { throw Problem("UNPACK") }
                demand(healthy(stageRoot),"UNPACK")
                check()
                File(stageRoot,marker.name).writeText(IMAGE)
                if(root.exists()) Os.rename(root.path,previous.path)
                Os.rename(stageRoot.path,root.path)
                remove(previous)
            } finally {
                archive.delete()
                remove(stageRoot)
            }
        } else archive.delete()
        check()
        stage("binary")
        demand(binary.parentFile!!.canonicalFile == binary.parentFile!!.absoluteFile &&
            certs.parentFile!!.canonicalFile == certs.parentFile!!.absoluteFile,"DIGEST")
        trace.time("cli.file") { asset("wechat-arm64",binary,CLI,493,check) }
        asset("cacert.pem",certs,CA,420,check)
        val hdr=ByteArray(20)
        binary.inputStream().use { demand(it.read(hdr)==20,"ELF") }
        demand(hdr.take(6)==listOf<Byte>(127,69,76,70,2,1) &&
            (hdr[18].toInt() and 255)==183 && hdr[19].toInt()==0,"ELF")
        dns.createNewFile()
        demand(regular(dns),"DIGEST")
        refreshDns()
        proof = listOf(stamp,BootPolicy.SCHEMA,Build.FINGERPRINT,Build.VERSION.SDK_INT,
            "arm64-v8a",IMAGE,PROOT,LOADER,CLI,CA,"0.3.0",systemDigests.values.joinToString(","))
            .joinToString("\n")
        if (replaced && scene=="cold") trace.scenario("repair")
        val hit = BootPolicy.reusable(scene,old,proof,replaced)
        if (!hit && receipt.exists()) demand(receipt.delete(),"IO")
        return hit
    }
    fun refreshDns() = synchronized(dnsLock) {
        val net=connectivity?.activeNetwork ?: return@synchronized
        val servers=connectivity.getLinkProperties(net)?.dnsServers.orEmpty()
            .mapNotNull { it.hostAddress?.substringBefore('%') }.distinct().take(3)
        if(servers.isNotEmpty() && (!dns.exists() || regular(dns))) {
            val value=servers.joinToString("\n",postfix="\n") { "nameserver "+it }
            if (!dns.isFile || dns.length()>1024 || dns.readText()!=value) dns.writeText(value)
        }
    }
    fun networkAvailable() = connectivity?.activeNetwork!=null
    fun newLogin() { clearPending(); directory(pending) }
    fun clearPending() { remove(pending) }
    fun acceptLogin() {
        val incoming=File(pending,"native/state.json")
        demand(incoming.isFile && incoming.length()>0,"STATE")
        val dest=File(profile,"native")
        directory(dest)
        Os.rename(incoming.path,File(dest,"state.json").path)
        remove(File(dest,"login.json"))
        clearPending()
    }
    fun logout() {
        clearPending()
        for(store in listOf(profile,File(profile,"profiles/tablet"))){
            val state=File(store,"native")
            for(name in listOf("state.json","login.json")) remove(File(state,name))
            state.listFiles()?.filter { it.name.startsWith(".native-") }?.forEach(::remove)
        }
    }
    fun command(program: List<String>): Array<String> {
        return (listOf(proot.path,"--kill-on-exit","--link2symlink","-0",
            "-r",root.path,"-w","/root","-b","/dev","-b","/proc",
            "-b",home.path+":/root","-b",dns.path+":/etc/resolv.conf",
            "/usr/bin/env","-i","HOME=/root","XDG_CONFIG_HOME=/root/.config",
            "TERM=$TERMINAL","COLORTERM=truecolor","COLORFGBG=15;0","LANG=C.UTF-8",
            "LC_ALL=C.UTF-8","TZ="+phoneTimeZoneId(),"GOMAXPROCS=2","GODEBUG=netdns=go",
            "SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt","TMPDIR=/tmp",
            "PATH=/usr/local/bin:/usr/bin:/bin")+program).toTypedArray()
    }
    fun variables()=arrayOf("PROOT_LOADER="+loader.path,"PROOT_TMP_DIR="+tmp.path,
        "PROOT_NO_SECCOMP=1","TMPDIR="+tmp.path,"PATH=/system/bin","HOME="+home.path,
        "ANDROID_ROOT=/system","ANDROID_DATA=/data","LANG=C.UTF-8","TERM=$TERMINAL")
}
