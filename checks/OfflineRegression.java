package com.pocketlinux.pocket_linux;

import android.os.SystemClock;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import kotlin.Unit;

/** A disposable app_process fixture only. This file is not part of the APK.
 * Reuses an extracted image from RuntimeProbe, requires an empty profile and
 * never requests a QR, sends a message, or synchronizes a usable account. */
public final class OfflineRegression {
    private static void require(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }
    private static void put(File f, String s) throws Exception {
        f.getParentFile().mkdirs();
        Files.write(f.toPath(),s.getBytes("UTF-8"));
    }
    private static String zero(int n) {
        return java.util.Base64.getEncoder().encodeToString(new byte[n]);
    }
    private static final String fixture = "{\"account\":{\"host\":\"long.weixin.qq.com\","+
            "\"profile\":\"android-tablet\",\"username\":\"fixture\",\"device\":\""+zero(16)+
            "\",\"uin\":1,\"cookie\":\"\",\"session_key\":\""+zero(16)+
            "\",\"request_key\":\""+zero(24)+"\",\"response_key\":\""+zero(24)+"\"}}";

    public static void main(String[] args) throws Exception {
        CliEnvironment env = new CliEnvironment(new RuntimeProbe.TestContext());
        File base = new File(RuntimeProbe.WD, "data/cli");
        File profile = new File(base,"home/.config/pocket-wechat");
        File auth = new File(profile,"native/state.json");
        File child = new File(profile,"profiles/tablet/native/state.json");
        File archive = new File(profile,"native/batches/00000000000000000001-a.json");
        require(!auth.exists() && !child.exists() && !archive.exists(), "Require empty emulator fixture");
        boolean tuiOnly = args.length==1 && "tui-only".equals(args[0]);
        if (!tuiOnly) require(env.install(false,()->Unit.INSTANCE,s->Unit.INSTANCE), "missing warm receipt");
        AtomicBoolean ready = new AtomicBoolean();
        long[] start = {0};
        StringBuilder window = new StringBuilder();
        CliSession[] runner = new CliSession[1];
        runner[0] = new CliSession(env, () -> start[0]!=0 && SystemClock.elapsedRealtime()-start[0]>50000,
            (s,b)->Unit.INSTANCE, bytes->{
                if (ready.get()) return Unit.INSTANCE;
                window.append(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1));
                if(window.indexOf("CONVERSATIONS")>=0 && window.indexOf("sample42")>=0 &&
                   window.indexOf("WeChat")>=0 && runner[0].canWrite()) {
                    ready.set(true);
                    System.out.println("offline_list_ms="+(SystemClock.elapsedRealtime()-start[0]));
                    if(!runner[0].write(new byte[]{17})) throw new AssertionError("input");
                }
                return Unit.INSTANCE;
            }, s->Unit.INSTANCE);
        if (tuiOnly) {
            // The baseline and candidate use the same pre-verified, empty fixture.
            put(auth,fixture);
        } else {
            Method sync = CliSession.class.getDeclaredMethod("checkSaved");
            sync.setAccessible(true);
            require(!env.hasCandidate() && !(Boolean)sync.invoke(runner[0]), "missing account");
            put(auth,"{");
            require(env.hasCandidate() && !(Boolean)sync.invoke(runner[0]),"invalid local account");
            Files.delete(auth.toPath());
            put(child,fixture);
            require(env.hasCandidate(),"tablet path");
            Files.delete(child.toPath());
            put(new File(base,"home/.config/new-login/native/state.json"),fixture);
            Method status = CliSession.class.getDeclaredMethod("localStatus",boolean.class);
            status.setAccessible(true);
            require((Boolean)status.invoke(runner[0],true),"fresh login state");
            env.acceptLogin();
            require(auth.isFile() && (Boolean)status.invoke(runner[0],false),"persisted fixture");
        }
        put(archive,"{\"owner\":\"fixture\",\"messages\":[{\"from\":\"peer\",\"to\":\"fixture\","+
                "\"peer\":\"peer\",\"timestamp\":1000,\"id\":\"1\",\"type\":1,\"text\":\"sample42\"}]}");
        byte[] original=Files.readAllBytes(archive.toPath());
        if (!tuiOnly) System.out.println("PASS missing, invalid, tablet profile, pending to stored test status");
        Class<?> mode = Class.forName(CliSession.class.getName()+"$Mode");
        Method childRun = CliSession.class.getDeclaredMethod("runChild",List.class,mode,long.class);
        childRun.setAccessible(true);
        Object chat=mode.getField("CHAT").get(null);
        start[0]=SystemClock.elapsedRealtime();
        childRun.invoke(runner[0],Arrays.asList(CliEnvironment.PROGRAM,"--config-dir",CliEnvironment.CONFIG,
                "--profile","tablet","tui","--offline"),chat,45000L);
        require(ready.get() && !runner[0].canWrite(),"no interactive chat");
        start[0]=0;
        runner[0].run("logout");
        require(!auth.exists() && !child.exists() && Arrays.equals(original,Files.readAllBytes(archive.toPath())),"archive changed");
        Files.delete(archive.toPath());
        System.out.println("PASS offline PRoot TUI, Ctrl+Q, logout, archive unchanged");
        System.out.println(env.getTrace().render());
    }
}
