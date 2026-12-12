package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

/**
 * 一条委托的「要交哪些东西」——带等价替代的版本。
 *
 * <p>每个 {@link Group} 是一份必须交的东西：只有一种写法时就是普通材料；
 * 有两种写法时，玩家交任意一种都算数（显示成 {@code A×n/B×m}）。
 *
 * <p>替代规则（见设计台 d02）：
 * <ul>
 *   <li>只能换成同一个池里的材料（通用→通用，专属 I/II/III 各自池内）</li>
 *   <li>每件材料独立掷：概率 = 30% + 10%×图书馆等级（I 40 / II 50 / III 60 / IV 70 / V 80）</li>
 *   <li>换完的总权重与原方案偏差 ≤10%</li>
 *   <li>替代品单件更重就向下取整，更轻就向上取整，一样重就原样</li>
 * </ul>
 *
 * <p>编码：组内选项用 {@code /} 隔开，组间用 {@code ;} 隔开，形如
 * {@code minecraft:feather=3/minecraft:copper_ingot=6;minecraft:emerald=2}
 * （羽毛单件 2、铜锭单件 1，总重都是 6）。
 * 只有一个选项时与旧格式完全一致，老存档读得回来。
 */
public final class RitualCost {

    /** 每件材料被替换的基础概率，以及每级图书馆加的概率。 */
    private static final float BASE_CHANCE = 0.30F;
    private static final float CHANCE_PER_LEVEL = 0.10F;

    /** 替代方案允许的总权重偏差。 */
    private static final float MAX_DEVIATION = 0.10F;

    private RitualCost() {
    }

    /** 一种可交的写法。 */
    public record Option(String itemId, int count) {
    }

    /** 一份必须交的东西：{@code options} 里交任意一种都行。 */
    public record Group(List<Option> options) {
        public boolean tradable() {
            return options.size() > 1;
        }

        public Option first() {
            return options.get(0);
        }
    }

    /** 一整条委托的账。 */
    public record Plan(List<Group> groups) {
        public String encode() {
            StringBuilder builder = new StringBuilder();
            for (Group group : groups) {
                if (builder.length() > 0) {
                    builder.append(';');
                }
                for (int i = 0; i < group.options().size(); i++) {
                    if (i > 0) {
                        builder.append('/');
                    }
                    Option option = group.options().get(i);
                    builder.append(normalizeId(option.itemId())).append('=').append(option.count());
                }
            }
            return builder.toString();
        }

        /** 玩家看到的写法：{@code 铁锭×3/铜锭×9·绿宝石×2}。 */
        public String format(Function<String, String> namer) {
            StringBuilder builder = new StringBuilder();
            for (Group group : groups) {
                if (builder.length() > 0) {
                    builder.append('·');
                }
                for (int i = 0; i < group.options().size(); i++) {
                    if (i > 0) {
                        builder.append('/');
                    }
                    Option option = group.options().get(i);
                    builder.append(namer.apply(option.itemId())).append('×').append(option.count());
                }
            }
            return builder.toString();
        }

        /** 某种材料在账上第一次出现的数量；找不到返回 0。 */
        public int countOf(String itemId) {
            String key = normalizeId(itemId);
            for (Group group : groups) {
                for (Option option : group.options()) {
                    if (normalizeId(option.itemId()).equals(key)) {
                        return option.count();
                    }
                }
            }
            return 0;
        }

        /** 重做用：材料整体放大会，绿宝石不涨。 */
        public Plan scale(float multiplier) {
            List<Group> scaled = new ArrayList<>();
            for (Group group : groups) {
                List<Option> options = new ArrayList<>();
                for (Option option : group.options()) {
                    if ("minecraft:emerald".equals(normalizeId(option.itemId()))) {
                        options.add(option);
                    } else {
                        int count = Math.max(1, (int) Math.ceil(option.count() * multiplier));
                        options.add(new Option(option.itemId(), count));
                    }
                }
                scaled.add(new Group(options));
            }
            return new Plan(scaled);
        }
    }

    /** 没有替代的普通账：同 id 合并。 */
    public static Plan ofMap(Map<String, Integer> cost) {
        List<Group> groups = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : cost.entrySet()) {
            groups.add(new Group(List.of(new Option(entry.getKey(), entry.getValue()))));
        }
        return new Plan(groups);
    }

    /** 解析存档里的账；坏掉的一段直接跳过。 */
    public static Plan parse(String encoded) {
        List<Group> groups = new ArrayList<>();
        if (encoded == null || encoded.isEmpty()) {
            return new Plan(groups);
        }
        for (String part : encoded.split(";")) {
            List<Option> options = new ArrayList<>();
            for (String raw : part.split("/")) {
                int eq = raw.indexOf('=');
                if (eq > 0) {
                    try {
                        // 旧存档可能存的是裸 id（iron_ingot），统一补上命名空间
                        options.add(new Option(normalizeId(raw.substring(0, eq).trim()),
                                Integer.parseInt(raw.substring(eq + 1).trim())));
                    } catch (NumberFormatException ignored) {
                        // 坏数据跳过
                    }
                }
            }
            if (!options.isEmpty()) {
                groups.add(new Group(options));
            }
        }
        return new Plan(groups);
    }

    /**
     * 给一条委托掷出带替代的账。
     *
     * @param villageLevel 图书馆（村庄知识）等级，0–5
     */
    public static Plan withAlternatives(Random random, RitualOrders.Order order, int villageLevel) {
        List<Group> groups = new ArrayList<>();

        // 刚需不参与替换：它们本身就是「必须交这个」
        Map<String, Integer> essentials = new LinkedHashMap<>();
        for (RitualDefinition.Required required : order.essentials()) {
            essentials.merge(required.itemId(), required.count(), Integer::sum);
        }
        for (Map.Entry<String, Integer> entry : essentials.entrySet()) {
            groups.add(new Group(List.of(new Option(entry.getKey(), entry.getValue()))));
        }

        int level = Math.max(0, Math.min(5, villageLevel));
        float chance = BASE_CHANCE + CHANCE_PER_LEVEL * level;
        for (OfferingBuilder.Picked picked : order.offering().materials()) {
            List<Option> options = new ArrayList<>();
            options.add(new Option(picked.entry().itemId(), picked.count()));
            if (random.nextFloat() < chance) {
                Option alternative = pickAlternative(random, picked);
                if (alternative != null) {
                    options.add(alternative);
                }
            }
            groups.add(new Group(List.copyOf(options)));
        }
        return new Plan(List.copyOf(groups));
    }

    /**
     * 每组挑一个付得起的写法；有任何一组一种都付不起就返回 null。
     *
     * @param counter 给定物品 id，返回物品栏里有多少个
     * @return 与 {@code groups} 一一对应的选项下标
     */
    public static int[] choose(Plan plan, java.util.function.ToIntFunction<String> counter) {
        int[] chosen = new int[plan.groups().size()];
        boolean found = search(plan, 0, counter, new LinkedHashMap<>(), new LinkedHashMap<>(), chosen);
        return found ? chosen : null;
    }

    /**
     * 逐组试着选，选不通就退回上一组换一种写法。
     *
     * <p>不能贪心：第一组的替代品可能刚好是后一组唯一要交的东西，
     * 这时得让第一组改交另一种，后一组才凑得齐。
     */
    private static boolean search(Plan plan, int groupIndex,
                                  java.util.function.ToIntFunction<String> counter,
                                  Map<String, Integer> stock,
                                  Map<String, Integer> reserved,
                                  int[] chosen) {
        if (groupIndex >= plan.groups().size()) {
            return true;
        }
        List<Option> options = plan.groups().get(groupIndex).options();
        for (int i = 0; i < options.size(); i++) {
            Option option = options.get(i);
            String id = normalizeId(option.itemId());
            int available = stock.computeIfAbsent(id, key -> Math.max(0, counter.applyAsInt(key)));
            int already = reserved.getOrDefault(id, 0);
            if (option.count() <= 0 || available - already < option.count()) {
                continue;
            }
            chosen[groupIndex] = i;
            reserved.put(id, already + option.count());
            if (search(plan, groupIndex + 1, counter, stock, reserved, chosen)) {
                return true;
            }
            if (already == 0) {
                reserved.remove(id);
            } else {
                reserved.put(id, already);
            }
        }
        chosen[groupIndex] = -1;
        return false;
    }

    /** 付不起时给玩家的提示：把那一组的所有写法都列出来。 */
    public static String shortfall(Plan plan, java.util.function.ToIntFunction<String> counter,
                                   Function<String, String> namer) {
        for (Group group : plan.groups()) {
            boolean any = false;
            for (Option option : group.options()) {
                if (counter.applyAsInt(option.itemId()) >= option.count()) {
                    any = true;
                    break;
                }
            }
            if (!any) {
                StringBuilder need = new StringBuilder();
                for (Option option : group.options()) {
                    if (need.length() > 0) {
                        need.append(" 或 ");
                    }
                    need.append(namer.apply(option.itemId())).append(" 需要 ").append(option.count());
                }
                return "物品栏里的材料不够：" + need;
            }
        }
        return "物品栏里的材料不够";
    }


    /** 客户端本地化的材料不足提示；材料名称保留为 Component，交给接收玩家的语言环境解析。 */
    public static net.minecraft.network.chat.Component shortfallComponent(
            Plan plan, java.util.function.ToIntFunction<String> counter,
            Function<String, net.minecraft.network.chat.Component> namer) {
        for (Group group : plan.groups()) {
            boolean any = false;
            for (Option option : group.options()) {
                if (counter.applyAsInt(option.itemId()) >= option.count()) {
                    any = true;
                    break;
                }
            }
            if (!any) {
                net.minecraft.network.chat.MutableComponent need = net.minecraft.network.chat.Component.empty();
                for (Option option : group.options()) {
                    if (!need.getString().isEmpty()) {
                        need = need.append(net.minecraft.network.chat.Component.translatable(
                                "gui.enchantment_resistance.ritual.or"));
                    }
                    need = need.append(namer.apply(option.itemId()))
                            .append(net.minecraft.network.chat.Component.translatable(
                                    "gui.enchantment_resistance.ritual.need_count", option.count()));
                }
                return net.minecraft.network.chat.Component.translatable(
                        "gui.enchantment_resistance.ritual.materials_missing").append(need);
            }
        }
        return net.minecraft.network.chat.Component.translatable(
                "gui.enchantment_resistance.ritual.materials_missing_generic");
    }

    /** 在同一个池里挑一个数量凑得上、偏差不超 10% 的替代品。 */
    private static Option pickAlternative(Random random, OfferingBuilder.Picked picked) {
        RitualMaterials.Entry origin = picked.entry();
        if (origin.itemId().startsWith("#")) {
            // 标签材料（羊毛）数量口径不一样，不参与替换
            return null;
        }
        List<RitualMaterials.Entry> pool = "通用".equals(origin.pool())
                ? RitualMaterials.GENERIC
                : specificPool(origin.pool());
        List<RitualMaterials.Entry> candidates = new ArrayList<>();
        for (RitualMaterials.Entry candidate : pool) {
            if (candidate.weight() > 0
                    && !candidate.itemId().equals(origin.itemId())
                    && !candidate.itemId().startsWith("#")) {
                candidates.add(candidate);
            }
        }
        int originTotal = origin.weight() * picked.count();
        while (!candidates.isEmpty()) {
            RitualMaterials.Entry candidate = candidates.remove(random.nextInt(candidates.size()));
            int count;
            if (candidate.weight() > origin.weight()) {
                count = originTotal / candidate.weight();
            } else if (candidate.weight() < origin.weight()) {
                count = (int) Math.ceil((float) originTotal / candidate.weight());
            } else {
                count = picked.count();
            }
            if (count < 1 || count > candidate.stackSize()) {
                continue;
            }
            int total = candidate.weight() * count;
            if (Math.abs(total - originTotal) > originTotal * MAX_DEVIATION) {
                continue;
            }
            return new Option(candidate.itemId(), count);
        }
        return null;
    }

    private static List<RitualMaterials.Entry> specificPool(String pool) {
        List<RitualMaterials.Entry> result = new ArrayList<>();
        for (RitualMaterials.Entry entry : RitualMaterials.SPECIFIC) {
            if (pool.equals(entry.pool())) {
                result.add(entry);
            }
        }
        return result;
    }

    private static String normalizeId(String id) {
        return id.contains(":") ? id : "minecraft:" + id;
    }
}
