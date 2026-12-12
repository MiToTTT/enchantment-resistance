package com.example.enchantmentresistance.ritual;

/**
 * 图书馆注册表的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.LibraryRegistryCheck
 * </pre>
 */
public final class LibraryRegistryCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("第一座建得起来", LibraryRegistryCheck::firstOne);
        check("范围内第二座建不起来", LibraryRegistryCheck::secondInRange);
        check("范围外可以再建一座", LibraryRegistryCheck::outsideRange);
        check("边界正好在半径上算范围内", LibraryRegistryCheck::boundary);
        check("同村等级取最高", LibraryRegistryCheck::bestLevel);
        check("拆除后可以重建", LibraryRegistryCheck::afterUnregister);
        check("查询不会改动注册表", LibraryRegistryCheck::queryIsPure);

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

    private static void firstOne() {
        LibraryRegistry registry = new LibraryRegistry();
        LibraryRegistry.Result result = registry.register(0, 0, VillageKnowledge.fresh(0));
        require(result == LibraryRegistry.Result.CREATED, "第一座应当成功");
        require(registry.libraries().size() == 1, "注册表里应有一条");
    }

    private static void secondInRange() {
        LibraryRegistry registry = new LibraryRegistry();
        registry.register(0, 0, VillageKnowledge.fresh(0));
        LibraryRegistry.Result result = registry.register(10, 10, VillageKnowledge.fresh(0));
        require(result == LibraryRegistry.Result.ALREADY_THERE, "范围内第二座应当失败");
        require(registry.libraries().size() == 1, "失败时不该登记");
    }

    private static void outsideRange() {
        LibraryRegistry registry = new LibraryRegistry();
        registry.register(0, 0, VillageKnowledge.fresh(0));
        int far = LibraryRegistry.VILLAGE_RADIUS + 1;
        LibraryRegistry.Result result = registry.register(far, 0, VillageKnowledge.fresh(0));
        require(result == LibraryRegistry.Result.CREATED, "范围外应当能建");
        require(registry.libraries().size() == 2, "应有两座");
    }

    private static void boundary() {
        LibraryRegistry registry = new LibraryRegistry();
        registry.register(0, 0, VillageKnowledge.fresh(0));
        LibraryRegistry.Result result = registry.register(LibraryRegistry.VILLAGE_RADIUS, 0,
                VillageKnowledge.fresh(0));
        require(result == LibraryRegistry.Result.ALREADY_THERE, "正好在半径上算范围内");
    }

    private static void bestLevel() {
        LibraryRegistry registry = new LibraryRegistry();
        registry.register(0, 0, new VillageKnowledge(4, 0));
        registry.register(LibraryRegistry.VILLAGE_RADIUS + 1, 0, new VillageKnowledge(2, 0));
        require(registry.bestLevelNear(5, 5) == 4, "取范围内最高");
        require(registry.bestLevelNear(-(LibraryRegistry.VILLAGE_RADIUS + 1), 0) == 0,
                "远处没有图书馆");
    }

    private static void afterUnregister() {
        LibraryRegistry registry = new LibraryRegistry();
        registry.register(0, 0, VillageKnowledge.fresh(0));
        LibraryRegistry.Library first = registry.libraries().get(0);
        registry.unregister(first);
        require(registry.libraries().isEmpty(), "应当被注销");
        LibraryRegistry.Result result = registry.register(0, 0, VillageKnowledge.fresh(0));
        require(result == LibraryRegistry.Result.CREATED, "注销后原址可以重建");
    }

    private static void queryIsPure() {
        LibraryRegistry registry = new LibraryRegistry();
        registry.register(0, 0, VillageKnowledge.fresh(0));
        registry.nearest(5, 5);
        registry.bestLevelNear(5, 5);
        require(registry.libraries().size() == 1, "查询不该增删");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private LibraryRegistryCheck() {
    }
}
