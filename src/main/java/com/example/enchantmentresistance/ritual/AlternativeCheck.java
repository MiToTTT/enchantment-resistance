package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 等价替代的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.AlternativeCheck
 * </pre>
 */
public final class AlternativeCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("编码解析往返保留替代组", AlternativeCheck::roundTrip);
        check("显示成 甲×n/乙×m", AlternativeCheck::display);
        check("旧格式（无 /）仍能读", AlternativeCheck::legacyFormat);
        check("替代品同池、偏差 ≤10%、取整正确", AlternativeCheck::alternativesValid);
        check("刚需不参与替代", AlternativeCheck::essentialsUntouched);
        check("替代概率随图书馆等级上升", AlternativeCheck::chanceByLevel);
        check("重做缩放保留替代，绿宝石不涨", AlternativeCheck::scaleKeepsAlternatives);
        check("交材料时自动挑付得起的那组", AlternativeCheck::chooseGroups);
        check("前一组占了后一组唯一的材料时会回退重选", AlternativeCheck::backtracksWhenChoicesOverlap);
        check("两组都缺时提示列出所有写法", AlternativeCheck::shortfallText);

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

    private static void roundTrip() {
        // 羽毛单件 2、铜锭单件 1，3 根羽毛与 6 个铜锭总重都是 6——这是真会出现的形状
        RitualCost.Plan plan = RitualCost.parse(
                "minecraft:feather=3/minecraft:copper_ingot=6;minecraft:emerald=2");
        require(plan.groups().size() == 2, "应有 2 组");
        require(plan.groups().get(0).options().size() == 2, "第一组应有 2 种写法");
        require(plan.groups().get(1).options().size() == 1, "第二组只有一种写法");
        require(plan.encode().equals(
                        "minecraft:feather=3/minecraft:copper_ingot=6;minecraft:emerald=2"),
                "编码应原样回去，实际 " + plan.encode());
        require(plan.countOf("minecraft:copper_ingot") == 6, "countOf 应能找到替代写法");
    }

    private static void display() {
        RitualCost.Plan plan = RitualCost.parse(
                "minecraft:feather=3/minecraft:copper_ingot=6;minecraft:emerald=2");
        String shown = plan.format(id -> id.substring(id.indexOf(':') + 1));
        require(shown.equals("feather×3/copper_ingot×6·emerald×2"),
                "显示不对：" + shown);
    }

    private static void legacyFormat() {
        RitualCost.Plan plan = RitualCost.parse("iron_ingot=3;minecraft:emerald=2");
        require(plan.groups().size() == 2, "旧格式应读成 2 组");
        require(!plan.groups().get(0).tradable(), "旧格式没有替代");
        require(plan.groups().get(0).first().itemId().equals("minecraft:iron_ingot"),
                "裸 id 应在解析时补上命名空间，实际 " + plan.groups().get(0).first().itemId());
        int[] chosen = RitualCost.choose(plan, id -> "minecraft:iron_ingot".equals(id) ? 3
                : "minecraft:emerald".equals(id) ? 2 : 0);
        require(chosen != null, "裸 id 也应匹配得上物品栏");
        require(plan.encode().equals("minecraft:iron_ingot=3;minecraft:emerald=2"),
                "重新编码应统一成带命名空间，实际 " + plan.encode());
    }

    private static void alternativesValid() {
        Random random = new Random(7);
        int tradable = 0;
        List<String> samples = new ArrayList<>();
        List<RitualOrders.Order> orders = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            RitualDefinition def = RitualFactory.roll(random, RitualType.TIER3_COMMON);
            RitualOrders.Order order = RitualOrders.roll(random, def);
            if (order != null) {
                orders.add(order);
            }
        }
        require(!orders.isEmpty(), "应当能掷出委托");
        for (RitualOrders.Order order : orders) {
            RitualCost.Plan plan = RitualCost.withAlternatives(random, order, 5);
            for (RitualCost.Group group : plan.groups()) {
                if (!group.tradable()) {
                    continue;
                }
                tradable++;
                RitualCost.Option origin = group.options().get(0);
                RitualCost.Option alt = group.options().get(1);
                RitualMaterials.Entry originEntry = findEntry(origin.itemId());
                RitualMaterials.Entry altEntry = findEntry(alt.itemId());
                require(originEntry != null && altEntry != null, "材料应在权重表里");
                require(!origin.itemId().equals(alt.itemId()), "替代品不能是它自己");
                require(intersects(poolsOf(origin.itemId()), poolsOf(alt.itemId())),
                        "替代品必须同池：" + origin.itemId() + " → " + alt.itemId());
                int originTotal = originEntry.weight() * origin.count();
                int altTotal = altEntry.weight() * alt.count();
                require(Math.abs(altTotal - originTotal) <= originTotal * 0.10F,
                        "总权重偏差超 10%：" + originTotal + " → " + altTotal);
                if (altEntry.weight() > originEntry.weight()) {
                    require(alt.count() == originTotal / altEntry.weight(),
                            "更重应向下取整");
                } else if (altEntry.weight() < originEntry.weight()) {
                    require(alt.count() == (int) Math.ceil((float) originTotal / altEntry.weight()),
                            "更轻应向上取整");
                } else {
                    require(alt.count() == origin.count(), "一样重应数量相同");
                }
                require(alt.count() >= 1 && alt.count() <= altEntry.stackSize(),
                        "数量应在 1 到堆叠上限之间");
                if (samples.size() < 6) {
                    samples.add(shortId(origin.itemId()) + "×" + origin.count()
                            + "（重 " + originTotal + "）→ " + shortId(alt.itemId()) + "×" + alt.count()
                            + "（重 " + altTotal + "）");
                }
            }
        }
        require(tradable > 0, "等级 V 应当有不少替代");
        for (String sample : samples) {
            System.out.println("  [sample] " + sample);
        }
    }

    private static String shortId(String id) {
        return id.startsWith("#") ? id : id.replace("minecraft:", "");
    }

    private static void essentialsUntouched() {
        Random random = new Random(11);
        RitualDefinition def = RitualFactory.roll(random, RitualType.TIER3_RARE);
        RitualOrders.Order order = RitualOrders.roll(random, def);
        require(order != null, "应当能掷出委托");
        RitualCost.Plan plan = RitualCost.withAlternatives(random, order, 5);
        int essentialCount = 0;
        for (RitualDefinition.Required required : order.essentials()) {
            essentialCount++;
        }
        require(plan.groups().size() > essentialCount, "刚需之外还应有材料组");
        for (int i = 0; i < essentialCount; i++) {
            require(!plan.groups().get(i).tradable(), "前 " + essentialCount + " 组是刚需，不该有替代");
        }
    }

    private static void chanceByLevel() {
        int low = rate(0);
        int high = rate(5);
        require(high > low, "V 级替代率应高于 I 级：" + low + "% vs " + high + "%");
        require(high >= 55, "V 级替代率偏低：" + high + "%");
        require(low <= 55, "I 级替代率偏高：" + low + "%");
    }

    /** 一级 / 五级下，材料组出现替代的比例（百分比）。 */
    private static int rate(int level) {
        Random random = new Random(23);
        int total = 0;
        int traded = 0;
        for (int i = 0; i < 300; i++) {
            RitualDefinition def = RitualFactory.roll(random, RitualType.TIER3_COMMON);
            RitualOrders.Order order = RitualOrders.roll(random, def);
            if (order == null) {
                continue;
            }
            RitualCost.Plan plan = RitualCost.withAlternatives(random, order, level);
            int essentials = order.essentials().size();
            for (int g = essentials; g < plan.groups().size(); g++) {
                total++;
                if (plan.groups().get(g).tradable()) {
                    traded++;
                }
            }
        }
        return total == 0 ? 0 : Math.round(100f * traded / total);
    }

    private static void chooseGroups() {
        RitualCost.Plan plan = RitualCost.parse(
                "minecraft:feather=3/minecraft:copper_ingot=6;minecraft:emerald=2");
        java.util.Map<String, Integer> stock = new java.util.HashMap<>();
        stock.put("minecraft:feather", 3);
        stock.put("minecraft:emerald", 2);
        int[] chosen = RitualCost.choose(plan, id -> stock.getOrDefault(id, 0));
        require(chosen != null, "羽毛够时应当能交");
        require(chosen[0] == 0, "应当选羽毛");
        require(chosen[1] == 0, "绿宝石那组只有一种写法");

        stock.clear();
        stock.put("minecraft:copper_ingot", 6);
        stock.put("minecraft:emerald", 2);
        chosen = RitualCost.choose(plan, id -> stock.getOrDefault(id, 0));
        require(chosen != null, "铜够时也应当能交");
        require(chosen[0] == 1, "应当自动换成铜锭");

        stock.clear();
        stock.put("minecraft:feather", 2);
        stock.put("minecraft:copper_ingot", 5);
        stock.put("minecraft:emerald", 2);
        require(RitualCost.choose(plan, id -> stock.getOrDefault(id, 0)) == null,
                "两种写法都差一点时不该放行");

        // 同一物品出现在两组里时，不能各算各的：库存 3 个铁不够 3+3
        RitualCost.Plan twice = RitualCost.parse(
                "minecraft:iron_ingot=3;minecraft:iron_ingot=1");
        stock.clear();
        stock.put("minecraft:iron_ingot", 3);
        require(RitualCost.choose(twice, id -> stock.getOrDefault(id, 0)) == null,
                "同一物品跨组要累计，3 个不够 4 个");
    }

    /** 第一组的替代品正好是后一组的必需品时，必须回退让第一组换写法。 */
    private static void backtracksWhenChoicesOverlap() {
        RitualCost.Plan plan = RitualCost.parse(
                "minecraft:iron_ingot=1/minecraft:copper_ingot=1;minecraft:iron_ingot=1");
        java.util.Map<String, Integer> stock = java.util.Map.of(
                "minecraft:iron_ingot", 1,
                "minecraft:copper_ingot", 1);
        int[] chosen = RitualCost.choose(plan, id -> stock.getOrDefault(id, 0));
        require(chosen != null, "存在可行组合：第一组交铜、第二组交铁");
        require(chosen[0] == 1, "第一组应让出铁、改交铜");
        require(chosen[1] == 0, "第二组只能交铁");
    }

    private static void shortfallText() {
        RitualCost.Plan plan = RitualCost.parse(
                "minecraft:feather=3/minecraft:copper_ingot=6;minecraft:emerald=2");
        String text = RitualCost.shortfall(plan, id -> 0,
                id -> id.substring(id.indexOf(':') + 1));
        require(text.contains("feather 需要 3") && text.contains("copper_ingot 需要 6"),
                "提示应列出两种写法，实际：" + text);
        require(text.contains(" 或 "), "两种写法之间应当用「或」");
    }

    private static void scaleKeepsAlternatives() {
        RitualCost.Plan plan = RitualCost.parse(
                "minecraft:emerald=5;minecraft:feather=3/minecraft:copper_ingot=6");
        RitualCost.Plan scaled = plan.scale(1.5F);
        require(scaled.countOf("minecraft:emerald") == 5, "绿宝石不该涨");
        require(scaled.countOf("minecraft:feather") == 5, "3×1.5 应向上取整到 5");
        require(scaled.countOf("minecraft:copper_ingot") == 9, "6×1.5 应向上取整到 9");
        require(scaled.groups().get(1).tradable(), "缩放后替代关系要保留");
    }

    private static RitualMaterials.Entry findEntry(String itemId) {
        for (RitualMaterials.Entry entry : RitualMaterials.GENERIC) {
            if (entry.itemId().equals(itemId)) {
                return entry;
            }
        }
        for (RitualMaterials.Entry entry : RitualMaterials.SPECIFIC) {
            if (entry.itemId().equals(itemId)) {
                return entry;
            }
        }
        return null;
    }

    /** 同一个 id 可能在多个池里各有一行，收集所有池。 */
    private static java.util.Set<String> poolsOf(String itemId) {
        java.util.Set<String> pools = new java.util.HashSet<>();
        for (RitualMaterials.Entry entry : RitualMaterials.GENERIC) {
            if (entry.itemId().equals(itemId)) {
                pools.add(entry.pool());
            }
        }
        for (RitualMaterials.Entry entry : RitualMaterials.SPECIFIC) {
            if (entry.itemId().equals(itemId)) {
                pools.add(entry.pool());
            }
        }
        return pools;
    }

    private static boolean intersects(java.util.Set<String> a, java.util.Set<String> b) {
        for (String value : a) {
            if (b.contains(value)) {
                return true;
            }
        }
        return false;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private AlternativeCheck() {
    }
}
