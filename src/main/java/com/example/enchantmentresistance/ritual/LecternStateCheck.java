package com.example.enchantmentresistance.ritual;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 讲台状态（空壳 / 已登记）的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.LecternStateCheck
 * </pre>
 */
public final class LecternStateCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("未登记：不扫描书架", LecternStateCheck::noScanWhenUnregistered);
        check("未登记：不读时间、不积累", LecternStateCheck::noTimeWhenUnregistered);
        check("未登记：不准备委托、不能委托", LecternStateCheck::noBoardWhenUnregistered);
        check("建立后开始扫描并出委托", LecternStateCheck::worksAfterRegister);
        check("范围内已有图书馆则建立失败，且不创建任何东西", LecternStateCheck::registerFails);
        check("重复建立返回 ALREADY_THERE", LecternStateCheck::registerTwice);
        check("书架掉到不够时暂停，补回来恢复", LecternStateCheck::pauseOnLowShelves);
        check("默认打开读书页", LecternStateCheck::defaultPage);
        check("切到委托板后，下次打开还是委托板", LecternStateCheck::remembersBoardPage);
        check("再切回读书页也会记住", LecternStateCheck::remembersReadPage);
        check("两座讲台各记各的", LecternStateCheck::pagesArePerLectern);

        System.out.println();
        if (failures == 0) {
            System.out.println("全部通过");
        } else {
            System.out.println(failures + " 项失败");
            System.exit(1);
        }
    }

    private static void check(String name, Runnable body) {
        try {
            body.run();
            System.out.println("[ok] " + name);
        } catch (AssertionError error) {
            failures++;
            System.out.println("[FAIL] " + name + " — " + error.getMessage());
        }
    }

    private static void noScanWhenUnregistered() {
        LecternState lectern = new LecternState(0, 0);
        AtomicInteger calls = new AtomicInteger();
        lectern.tick(CommissionBoard.DAY_TICKS * 5, () -> {
            calls.incrementAndGet();
            return 64;
        }, new Random(1));
        require(calls.get() == 0, "未登记时不该调用扫描，实际调用 " + calls.get() + " 次");
        require(lectern.scanCount() == 0, "扫描计数应为 0");
    }

    private static void noTimeWhenUnregistered() {
        LecternState lectern = new LecternState(0, 0);
        lectern.tick(CommissionBoard.DAY_TICKS * 30, () -> 256, new Random(2));
        require(lectern.knowledge() == null, "未登记不该有知识对象");
        require(lectern.board() == null, "未登记不该有委托板");
    }

    private static void noBoardWhenUnregistered() {
        LecternState lectern = new LecternState(0, 0);
        require(!lectern.isRegistered(), "一开始应当是未登记");
    }

    private static void worksAfterRegister() {
        LibraryRegistry registry = new LibraryRegistry();
        LecternState lectern = new LecternState(0, 0);
        require(lectern.register(registry, 0) == LecternState.RegisterResult.CREATED, "应当能建立");

        AtomicInteger calls = new AtomicInteger();
        Random random = new Random(3);
        long now = 0;
        for (int i = 0; i < 5; i++) {
            now += CommissionBoard.REFRESH_INTERVAL;
            lectern.tick(now, () -> {
                calls.incrementAndGet();
                return 64;
            }, random);
        }
        require(calls.get() == 5, "登记后每刻都该扫描，实际 " + calls.get());
        require(lectern.board().slots().get(0) != null || lectern.board().pending() != null,
                "应当开始出委托");
    }

    private static void registerFails() {
        LibraryRegistry registry = new LibraryRegistry();
        LecternState first = new LecternState(0, 0);
        first.register(registry, 0);

        LecternState second = new LecternState(10, 10);
        require(second.register(registry, 0) == LecternState.RegisterResult.ALREADY_THERE,
                "范围内第二座应当失败");
        require(!second.isRegistered(), "失败后不该算登记");
        require(second.board() == null, "失败后不该有委托板");
        require(second.knowledge() == null, "失败后不该有知识对象");
    }

    private static void registerTwice() {
        LibraryRegistry registry = new LibraryRegistry();
        LecternState lectern = new LecternState(0, 0);
        lectern.register(registry, 0);
        require(lectern.register(registry, 100) == LecternState.RegisterResult.ALREADY_THERE,
                "同一座讲台再建应当拒绝");
    }

    private static void pauseOnLowShelves() {
        LibraryRegistry registry = new LibraryRegistry();
        LecternState lectern = new LecternState(0, 0);
        lectern.register(registry, 0);
        Random random = new Random(4);

        // 书架只有 20：撑不起 II 级（32），积累应冻结
        lectern.tick(CommissionBoard.DAY_TICKS * 3, () -> 20, random);
        require(lectern.knowledge().accumulatedTicks() == 0, "书架不够不该积累");

        // 补到 64：恢复。I→II 只要 1 天，这一下会直接升级，累积清零
        lectern.tick(CommissionBoard.DAY_TICKS * 4, () -> 64, random);
        require(lectern.knowledge().level() == 2,
                "书架够了应当升级到 II，实际 " + lectern.knowledge().level());
    }

    private static void defaultPage() {
        LecternState lectern = new LecternState(0, 0);
        require(lectern.pageOnOpen() == LecternState.Page.READ, "默认应当是读书页");
    }

    private static void remembersBoardPage() {
        LecternState lectern = new LecternState(0, 0);
        lectern.switchTo(LecternState.Page.BOARD);
        require(lectern.pageOnOpen() == LecternState.Page.BOARD, "下次打开应当是委托板");
    }

    private static void remembersReadPage() {
        LecternState lectern = new LecternState(0, 0);
        lectern.switchTo(LecternState.Page.BOARD);
        lectern.switchTo(LecternState.Page.READ);
        require(lectern.pageOnOpen() == LecternState.Page.READ, "切回读书页后应当是读书页");
    }

    private static void pagesArePerLectern() {
        LecternState first = new LecternState(0, 0);
        LecternState second = new LecternState(100, 0);
        first.switchTo(LecternState.Page.BOARD);
        require(second.pageOnOpen() == LecternState.Page.READ, "另一座不该受影响");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private LecternStateCheck() {
    }
}
