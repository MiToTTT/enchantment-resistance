package com.example.enchantmentresistance.ritual;

/**
 * 仪式材料池的自检（生成脚本产物的完整性）。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.MaterialPoolCheck
 * </pre>
 */
public final class MaterialPoolCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("通用池非空、权重为正", MaterialPoolCheck::generic);
        check("专属池的「所在池」只有 I/II/III", MaterialPoolCheck::pools);
        check("三档材料池按「所在池」正确筛选", MaterialPoolCheck::byTier);
        check("堆叠上限在 1..64", MaterialPoolCheck::stackSizes);
        check("羊毛按任意颜色标签", MaterialPoolCheck::woolTag);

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

    private static void generic() {
        require(!RitualMaterials.GENERIC.isEmpty(), "通用池不能为空");
        for (RitualMaterials.Entry entry : RitualMaterials.GENERIC) {
            require(entry.weight() > 0, entry.itemId() + " 的权重必须为正");
            require("通用".equals(entry.pool()), entry.itemId() + " 应在通用池");
        }
    }

    private static void pools() {
        require(!RitualMaterials.SPECIFIC.isEmpty(), "专属池不能为空");
        for (RitualMaterials.Entry entry : RitualMaterials.SPECIFIC) {
            require(entry.pool().equals("I") || entry.pool().equals("II")
                    || entry.pool().equals("III"), entry.itemId() + " 的所在池非法：" + entry.pool());
            require(entry.weight() > 0, entry.itemId() + " 的权重必须为正");
            require(entry.grade().equals("I") || entry.grade().equals("II")
                    || entry.grade().equals("III"), entry.itemId() + " 的物品等级非法：" + entry.grade());
        }
    }

    private static void byTier() {
        for (int tier = 1; tier <= 3; tier++) {
            String key = tier == 1 ? "I" : tier == 2 ? "II" : "III";
            int expected = 0;
            for (RitualMaterials.Entry entry : RitualMaterials.SPECIFIC) {
                if (entry.pool().equals(key)) {
                    expected++;
                }
            }
            require(RitualMaterials.poolForTier(tier).size() == expected,
                    "第 " + tier + " 档的材料数量与所在池不一致");
            require(expected > 0, "第 " + tier + " 档没有材料");
            for (RitualMaterials.Entry entry : RitualMaterials.poolForTier(tier)) {
                require(entry.pool().equals(key), "第 " + tier + " 档混入了别档材料");
            }
        }
    }

    private static void stackSizes() {
        for (RitualMaterials.Entry entry : RitualMaterials.GENERIC) {
            require(entry.stackSize() >= 1 && entry.stackSize() <= 64,
                    entry.itemId() + " 的堆叠上限异常");
        }
        for (RitualMaterials.Entry entry : RitualMaterials.SPECIFIC) {
            require(entry.stackSize() >= 1 && entry.stackSize() <= 64,
                    entry.itemId() + " 的堆叠上限异常");
        }
    }

    private static void woolTag() {
        for (RitualMaterials.Entry entry : RitualMaterials.GENERIC) {
            if ("#minecraft:wool".equals(entry.itemId())) {
                return;
            }
        }
        throw new AssertionError("通用池里没有 #minecraft:wool");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private MaterialPoolCheck() {
    }
}
