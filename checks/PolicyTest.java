package com.pocketlinux.pocket_linux;

import java.util.concurrent.atomic.AtomicLong;
import static com.pocketlinux.pocket_linux.BootPolicy.Sync.*;

/** Pure policy tests against release Kotlin bytecode. No credentials needed. */
public final class PolicyTest {
    static int n;
    static void require(boolean ok) {
        n++;
        if (!ok) throw new AssertionError("check " + n);
    }
    public static void main(String[] ignored) {
        BootPolicy policy = BootPolicy.INSTANCE;
        String proof = "build22\nfull-identity";
        require("first".equals(policy.scene(false,false,null,"build22")));
        require("upgrade".equals(policy.scene(false,true,null,"build22")));
        require("upgrade".equals(policy.scene(false,true,proof,"build23")));
        require("cold".equals(policy.scene(false,true,proof,"build22")));
        require("repair".equals(policy.scene(true,true,proof,"build22")));
        require(policy.reusable("cold",proof,proof,false));
        require(!policy.reusable("cold",proof,proof,true));
        require(!policy.reusable("cold",null,proof,false));
        require(!policy.reusable("cold",proof,proof+"x",false));
        for (String s : new String[]{"first","upgrade","repair","resume"})
            require(!policy.reusable(s,proof,proof,false));

        require(policy.sync(0,"") == ACCEPT);
        require(policy.sync(1,"") == WAIT);
        require(policy.sync(1,"network timeout") == WAIT);
        require(policy.sync(1,"native account is busy") == BUSY);
        require(policy.sync(1,"another reader") == BUSY);
        require(policy.sync(1,"native sync status -1") == REJECT);
        require(policy.sync(1,"profile directory contains a different account type") == STATUS);
        for (String s : new String[]{"session may need login again","not logged in natively",
                "native account logged out","invalid or unsupported native session",
                "invalid native state.json"}) require(policy.sync(1,s)==LOGIN);

        AtomicLong ns = new AtomicLong(0);
        StartupTrace t = new StartupTrace(7L,2L,0L,ns::get,"cold");
        t.count("spawn");
        t.time("proot.spawn",() -> ns.addAndGet(1_200_000));
        t.time("proot.spawn",() -> ns.addAndGet(500_000));
        t.count("spawn");
        t.count("read");
        t.count("hit");
        t.mark("to_opening");
        ns.addAndGet(17_312_000);
        t.mark("to_chat_frame");
        require(t.finish("frame"));
        String report = t.render();
        require(report.contains("elapsed_ms=19.012"));
        require(report.contains("tui.frame=17.312 ms"));
        require(report.contains("proot.spawn=1.700 ms"));
        require(report.contains("proot=2 read=1 hit=1 qr=0"));
        ns.addAndGet(1_000_000_000);
        require(!t.finish("interrupted"));
        t.mark("late");
        require(t.render().equals(report));
        StartupTrace resumed = new StartupTrace(8, 2, ns.get(), ns::get, "resume");
        resumed.mark("to_chat_frame");
        require(resumed.finish("frame"));
        require(resumed.render().contains("proot=0 read=0"));
        require(!resumed.render().contains("tui.frame="));
        System.out.println("PASS " + n + " assertions: cache, sync outcomes, monotonic trace, resume");
    }
}
