package com.pocketlinux.pocket_linux;

import android.content.res.AssetManager;
import android.content.ContextWrapper;
import android.content.pm.ApplicationInfo;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.Arrays;
import kotlin.Unit;

/** Optional isolated API 29 shell test: load the release assets without
 * installing the package. The reflective test setup stays outside the APK. */
public final class ImageRegression {
    static final File BASE = new File("/data/local/tmp/pl-check");
    static final File DATA = new File(BASE,"image-test");
    static final class WithAssets extends ContextWrapper {
        final AssetManager manager;
        public WithAssets() throws Exception {
            super(null);
            manager=AssetManager.class.getConstructor().newInstance();
            int cookie=(Integer)AssetManager.class.getMethod("addAssetPath",String.class)
                .invoke(manager,new File(BASE,"assets.apk").getPath());
            if(cookie==0)throw new IOException("no test assets");
        }
        public AssetManager getAssets(){return manager;}
        public File getFilesDir(){return DATA;}
        public ApplicationInfo getApplicationInfo() {
            ApplicationInfo info=new ApplicationInfo();
            info.nativeLibraryDir=BASE.getPath();
            return info;
        }
        public String getSystemServiceName(Class<?> type){return "connectivity";}
        public Object getSystemService(String service){return null;}
    }
    static void check(boolean v) {
        if(!v)throw new AssertionError("unexpected runtime state");
    }
    static void boot(WithAssets ctx,String action,String scenario,boolean hit) throws Exception {
        CliEnvironment env=new CliEnvironment(ctx);
        CliSession session=new CliSession(env,()->false,(s,ignored)->{
            if(!s.startsWith("unpack_") || s.endsWith("100")) System.out.println(s);
            return Unit.INSTANCE;
        },b->Unit.INSTANCE,s->Unit.INSTANCE);
        try {
            session.run(action);
            throw new IOException("Unexpected network");
        } catch(Exception e) {
            if(!(e instanceof Problem) || !"NET".equals(((Problem)e).getCode()))throw e;
        }
        env.getTrace().finish("NET");
        String r=env.getTrace().render();
        System.out.println(r);
        check(r.contains("scene="+scenario+" ") && r.contains(hit?"proot=0 read=0 hit=1":"proot=2 read=0 hit=0"));
    }
    public static void main(String[] a) throws Exception {
        check(DATA.mkdir());
        WithAssets ctx=new WithAssets();
        boot(ctx,"start","first",false);
        File home=new File(DATA,"cli/home/.config/pocket-wechat/native");
        File saved=new File(home,"state.json");
        File history=new File(home,"batches/test.json");
        check(history.getParentFile().mkdirs());
        byte[] sample="{\"fixture\":true}".getBytes("UTF-8");
        Files.write(saved.toPath(),sample);
        Files.write(history.toPath(),sample);
        boot(ctx,"start","cold",true);
        File cli=new File(DATA,"cli/system/usr/local/bin/pocket-wechat");
        long stamp=cli.lastModified();
        long length=cli.length();
        try(RandomAccessFile f=new RandomAccessFile(cli,"rw")){
            f.seek(40000);
            int b=f.read();
            f.seek(40000);
            f.write(b^8);
        }
        check(cli.setLastModified(stamp) && cli.length()==length && cli.lastModified()==stamp);
        boot(ctx,"start","repair",false);
        System.out.println("PASS changed CLI with unchanged size and time repaired");
        boot(ctx,"start","cold",true);
        boot(ctx,"repair","repair",false);
        check(Arrays.equals(sample,Files.readAllBytes(saved.toPath())));
        check(Arrays.equals(sample,Files.readAllBytes(history.toPath())));
        System.out.println("PASS first, cold, automatic and explicit repair, synthetic files unchanged");
    }
}
