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

internal class CliEnvironment(private val context: Context) {
    companion object {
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
    val base=File(context.filesDir,"cli")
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
    private val connectivity=context.getSystemService(ConnectivityManager::class.java)

    private fun directory(file: File) {
        demand(file.isDirectory || file.mkdirs(),"SPACE")
        Os.chmod(file.path,448)
    }
    private fun stream(input: InputStream, dst: File?=null, check: () -> Unit={}): String {
        val digest=MessageDigest.getInstance("SHA-256")
        dst?.outputStream().use { out ->
            val buf=ByteArray(131072)
            while (true) {
                check()
                val n=input.read(buf)
                if(n<0) break
                digest.update(buf,0,n)
                out?.write(buf,0,n)
            }
            out?.fd?.sync()
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    private fun matches(file: File, hash: String) =
        file.isFile && file.inputStream().use { stream(it) } == hash

    private fun asset(name: String, dest: File, hash: String, mode: Int, check: () -> Unit) {
        if (matches(dest,hash)) { Os.chmod(dest.path,mode); return }
        val parent=requireNotNull(dest.parentFile)
        demand(parent.isDirectory || parent.mkdirs(),"SPACE")
        val part=File(parent,dest.name+".part")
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
        val release=File(dir,"usr/lib/os-release")
        return release.isFile && release.readLines().contains("VERSION_ID=\"24.04\"") &&
            release.readLines().contains("ID=ubuntu") &&
            listOf("usr/bin/dpkg","usr/bin/bash","usr/bin/env","usr/lib/aarch64-linux-gnu/ld-linux-aarch64.so.1")
                .all { File(dir,it).isFile }
    }
    fun install(repair: Boolean, check: () -> Unit, stage: (String) -> Unit) {
        stage("device")
        demand(Build.SUPPORTED_64_BIT_ABIS.contains("arm64-v8a"),"ABI")
        demand(proot.canExecute() && loader.canExecute() && matches(proot,PROOT) && matches(loader,LOADER),"RUNTIME")
        directory(base)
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
        val valid=marker.isFile && marker.readText()==IMAGE && healthy(root)
        if(repair || !valid) {
            demand(StatFs(base.path).availableBytes>320L*1024*1024,"SPACE")
            stage("image")
            directory(stageRoot)
            try {
                asset("ubuntu-arm64.tgz",archive,IMAGE,384,check)
                stage("unpack")
                try {
                    unpackUbuntu(archive,stageRoot) { n -> check(); stage("unpack_"+n) }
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
        asset("wechat-arm64",binary,CLI,493,check)
        asset("cacert.pem",certs,CA,420,check)
        val hdr=ByteArray(20)
        binary.inputStream().use { demand(it.read(hdr)==20,"ELF") }
        demand(hdr.take(6)==listOf<Byte>(127,69,76,70,2,1) &&
            (hdr[18].toInt() and 255)==183 && hdr[19].toInt()==0,"ELF")
        dns.createNewFile()
        refreshDns()
    }
    @Synchronized fun refreshDns() {
        val net=connectivity?.activeNetwork ?: return
        val servers=connectivity.getLinkProperties(net)?.dnsServers.orEmpty()
            .mapNotNull { it.hostAddress?.substringBefore('%') }.distinct().take(3)
        if(servers.isNotEmpty()) dns.writeText(servers.joinToString("\n",postfix="\n") { "nameserver "+it })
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
            "TERM=xterm-256color","COLORTERM=truecolor","COLORFGBG=15;0","LANG=C.UTF-8",
            "LC_ALL=C.UTF-8","TZ="+java.util.TimeZone.getDefault().id,"GOMAXPROCS=2","GODEBUG=netdns=go",
            "SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt","TMPDIR=/tmp",
            "PATH=/usr/local/bin:/usr/bin:/bin")+program).toTypedArray()
    }
    fun variables()=arrayOf("PROOT_LOADER="+loader.path,"PROOT_TMP_DIR="+tmp.path,
        "PROOT_NO_SECCOMP=1","TMPDIR="+tmp.path,"PATH=/system/bin","HOME="+home.path,
        "ANDROID_ROOT=/system","ANDROID_DATA=/data","LANG=C.UTF-8","TERM=xterm-256color")
}
