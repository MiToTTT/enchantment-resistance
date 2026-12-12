package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.item.KnowledgeBookLines;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 附魔方案的生成规则。
 *
 * <p>两层的随机是分开的：
 * <ul>
 *   <li><b>第一层</b>：三个方案，每个明示一到两条附魔种类，并各自隐藏一个
 *       <b>内置等级总和</b>（也就是它 III 阶时的总和）。内置总和在上限以内滚，
 *       滚两次取大；三个方案可以撞车。</li>
 *   <li><b>第二层</b>：选中方案后发三条<b>成长路线</b>。三条共享同一个内置总和，
 *       但 I 阶各自的当前总和是随机的，并且被锁住：I 阶至少比内置总和低 2 级，
 *       II 阶至少低 1 级，III 阶才等于内置总和。</li>
 *   <li>升阶只加不减，新增等级随机分配；每次升阶有 20% 概率冒出一条新附魔，
 *       新附魔占掉这一阶的 1 级。</li>
 * </ul>
 *
 * <p>附魔池和等级上限都会看两格书槽：书扩线，书上的突破词条放宽上限。
 */
public final class PlanGenerator {

    /** 基础附魔：锋利、效率、耐久、力量、角斗、击退、冲击。 */
    private static final List<String> BASE_POOL = List.of(
            "minecraft:sharpness",
            "minecraft:efficiency",
            "minecraft:unbreaking",
            "minecraft:power",
            "enchantment_resistance:gladiator",
            "minecraft:knockback",
            "minecraft:punch"
    );

    /** 等级总和的上限，工作台写死最高 12。 */
    public static final int MAX_LEVEL_SUM = 12;

    /** 宝藏附魔：书不能从附魔台拿到这些。 */
    private static final java.util.Set<String> TREASURE_IDS = java.util.Set.of(
            "minecraft:mending", "minecraft:soul_speed",
            "minecraft:swift_sneak", "minecraft:frost_walker");

    /** 任何路径都不该出现在「顶替」里的附魔（含本模组的宝藏类）。 */
    public static final java.util.Set<String> NEVER_REPLACE = java.util.Set.of(
            "minecraft:mending", "minecraft:soul_speed",
            "minecraft:swift_sneak", "minecraft:frost_walker",
            "enchantment_resistance:second_wind", "enchantment_resistance:amulet", "enchantment_resistance:void_protection");

    private PlanGenerator() {
    }

    /**
     * 书架数 → 上限。
     *
     * <p>工作台：0 个不可附魔；1–4 上限 II；5–8 每 +0.5 向下取整；9–15 每 +1；
     * 满 15 再 +1；最高 12。
     */
    public static int levelCap(int bookshelves) {
        if (bookshelves <= 0) {
            return 0;
        }
        if (bookshelves <= 4) {
            return 2;
        }
        if (bookshelves <= 8) {
            return 2 + (bookshelves - 4) / 2;
        }
        int cap = 4 + (bookshelves - 8);
        if (bookshelves >= 15) {
            cap += 1;
        }
        return Math.min(cap, MAX_LEVEL_SUM);
    }

    /** 这件物品能吃的附魔：基础五种 + 书槽里每本书的线。 */
    public static List<Holder<Enchantment>> pool(HolderLookup.RegistryLookup<Enchantment> lookup,
                                                 ItemStack gear, KnowledgeContext context) {
        List<String> ids = new ArrayList<>(BASE_POOL);
        for (String key : context.keys()) {
            for (String id : KnowledgeBookLines.of(key)) {
                if (!ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        List<Holder<Enchantment>> result = new ArrayList<>();
        for (String id : ids) {
            Holder<Enchantment> holder = find(lookup, id);
            if (holder != null && (gear.is(net.minecraft.world.item.Items.BOOK)
                    ? !TREASURE_IDS.contains(idOf(holder)) : holder.value().canEnchant(gear))) {
                result.add(holder);
            }
        }
        return result;
    }

    /**
     * 第一层：三个方案。
     *
     * <p>池子里有两条以上就两两配对；只剩一条时（比如没书时的盔甲只剩耐久），
     * 每行就只显示这一条。每个方案的内置总和在 [2, 上限] 里滚两次取大。
     */
    public static EnchantPlan initial(HolderLookup.RegistryLookup<Enchantment> lookup,
                                      ItemStack gear, int cap, KnowledgeContext context,
                                      RandomSource random) {
        List<Holder<Enchantment>> pool = pool(lookup, gear, context);
        if (pool.isEmpty()) {
            return null;
        }
        List<String> ids = new ArrayList<>();
        Map<String, Integer> weights = new HashMap<>();
        for (Holder<Enchantment> holder : pool) {
            int weight = weightOf(holder);
            // 无等级附魔占 3 级，上限不够时这一类直接不出现
            if (weight > cap) {
                continue;
            }
            String id = idOf(holder);
            ids.add(id);
            weights.put(id, weight);
        }
        if (ids.isEmpty()) {
            return null;
        }
        shuffle(ids, random);

        List<EnchantPlan.Candidate> candidates = new ArrayList<>();
        if (ids.size() == 1) {
            String only = ids.get(0);
            for (int i = 0; i < 3; i++) {
                candidates.add(new EnchantPlan.Candidate(only, "", builtInFor(cap, random)));
            }
            return new EnchantPlan(candidates, -1, List.of());
        }

        // 所有不同的两两组合，洗牌后取三个；总占用超过上限的组合跳过
        List<EnchantPlan.Candidate> pairs = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                String a = ids.get(i);
                String b = ids.get(j);
                if (weights.get(a) + weights.get(b) > cap) {
                    continue;
                }
                // 互斥附魔（保护系、锋利/亡灵/节肢、精准/时运等）不能出现在同一个方案里
                if (conflicts(lookup, a, b)) {
                    continue;
                }
                pairs.add(new EnchantPlan.Candidate(a, b, 0));
            }
        }
        if (pairs.isEmpty()) {
            for (int i = 0; i < 3; i++) {
                String only = ids.get(random.nextInt(ids.size()));
                candidates.add(new EnchantPlan.Candidate(only, "", builtInFor(cap, random)));
            }
            return new EnchantPlan(candidates, -1, List.of());
        }
        // 变体书：该系附魔出现权重 +25%
        java.util.Set<String> variantLine = java.util.Set.of();
        if (context.variantBaseKey() != null) {
            variantLine = new java.util.HashSet<>(
                    com.example.enchantmentresistance.item.KnowledgeBookLines.of(context.variantBaseKey()));
        }
        for (int i = 0; i < 3; i++) {
            EnchantPlan.Candidate pair = weightedPick(pairs, variantLine, random);
            candidates.add(new EnchantPlan.Candidate(pair.first(), pair.second(),
                    builtInFor(cap, random)));
        }
        return new EnchantPlan(candidates, -1, List.of());
    }

    /**
     * 方案的内置总和（III 阶的总和）。
     *
     * <p>区间是 {@code [max(2, 上限 − 8), 上限]}，滚两次取大：大多数方案贴着上限，
     * 偶尔也能滚出低值；绝对下限仍然是 2。
     */
    /** 按权重挑一对；变体线的对子权重 1.25。 */
    private static EnchantPlan.Candidate weightedPick(List<EnchantPlan.Candidate> pairs,
                                                      java.util.Set<String> variantLine,
                                                      RandomSource random) {
        if (variantLine.isEmpty()) {
            return pairs.get(random.nextInt(pairs.size()));
        }
        double total = 0;
        for (EnchantPlan.Candidate pair : pairs) {
            total += pairWeight(pair, variantLine);
        }
        double roll = random.nextDouble() * total;
        for (EnchantPlan.Candidate pair : pairs) {
            roll -= pairWeight(pair, variantLine);
            if (roll < 0) {
                return pair;
            }
        }
        return pairs.get(pairs.size() - 1);
    }

    /** a 的互斥集合里是否包含 b（方向各查一次）。 */
    private static boolean exclusive(HolderLookup.RegistryLookup<Enchantment> lookup, String a, String b) {
        Holder<Enchantment> ha = find(lookup, a);
        Holder<Enchantment> hb = find(lookup, b);
        if (ha == null || hb == null) {
            return false;
        }
        return ha.value().exclusiveSet().stream().anyMatch(h -> h.value() == hb.value());
    }

    /** 两个附魔是否互斥（任意一方声明都算）。 */
    public static boolean conflicts(HolderLookup.RegistryLookup<Enchantment> lookup, String a, String b) {
        return exclusive(lookup, a, b) || exclusive(lookup, b, a);
    }

    private static boolean conflictsWithEntries(HolderLookup.RegistryLookup<Enchantment> lookup,
                                                String id, List<EnchantPlan.Entry> entries) {
        for (EnchantPlan.Entry entry : entries) {
            if (conflicts(lookup, id, entry.enchantment())) {
                return true;
            }
        }
        return false;
    }

    private static double pairWeight(EnchantPlan.Candidate pair, java.util.Set<String> line) {
        boolean hit = line.contains(pair.first())
                || (!pair.second().isEmpty() && line.contains(pair.second()));
        return hit ? 1.25 : 1.0;
    }

    private static int builtInFor(int cap, RandomSource random) {
        int max = Math.max(2, cap);
        int floor = Math.max(2, max - 8);
        int first = floor + random.nextInt(max - floor + 1);
        int second = floor + random.nextInt(max - floor + 1);
        return Math.max(first, second);
    }

    /** 选中一个方案后，发三条成长路线。 */
    public static List<EnchantPlan.Option> deal(HolderLookup.RegistryLookup<Enchantment> lookup,
                                                ItemStack gear, EnchantPlan.Candidate candidate,
                                                KnowledgeContext context, RandomSource random) {
        List<Holder<Enchantment>> pool = pool(lookup, gear, context);
        List<String> extras = new ArrayList<>();
        for (Holder<Enchantment> holder : pool) {
            String id = idOf(holder);
            if (!id.equals(candidate.first()) && !id.equals(candidate.second())) {
                extras.add(id);
            }
        }
        shuffle(extras, random);

        int builtIn = Math.max(candidate.builtIn(), 2);
        // 升阶要有意义的锁：I 阶至少比内置总和低 2 级
        int iMax = Math.max(2, builtIn - 2);

        List<EnchantPlan.Option> options = new ArrayList<>();
        int extraIndex = 0;
        for (int i = 0; i < 3; i++) {
            List<Holder<Enchantment>> entries = new ArrayList<>();
            int cost = 0;
            Holder<Enchantment> first = find(lookup, candidate.first());
            if (first != null) {
                entries.add(first);
                cost += weightOf(first);
            }
            if (!candidate.second().isEmpty()) {
                Holder<Enchantment> second = find(lookup, candidate.second());
                if (second != null) {
                    entries.add(second);
                    cost += weightOf(second);
                }
            }
            // 第一层只放方案明示的 1–2 条；额外附魔留给升阶的 20% 判定
            int maxExtras = 0;
            for (int e = 0; e < maxExtras && extraIndex < extras.size(); e++) {
                Holder<Enchantment> extra = find(lookup, extras.get(extraIndex));
                if (extra == null) {
                    extraIndex++;
                    continue;
                }
                int weight = weightOf(extra);
                if (cost + weight > builtIn) {
                    break;
                }
                extraIndex++;
                entries.add(extra);
                cost += weight;
            }

            int minSum = Math.max(2, cost);
            int maxSum = Math.max(minSum, iMax);
            // I 阶：滚两次取小，高值只作偶发
            int span = maxSum - minSum + 1;
            int firstRoll = minSum + random.nextInt(span);
            int secondRoll = minSum + random.nextInt(span);
            int sum = Math.min(firstRoll, secondRoll);
            options.add(new EnchantPlan.Option(1, sum, seed(entries, sum, context, random)));
        }
        return options;
    }

    /**
     * 升一阶。
     *
     * <p>锁：I 阶至少比内置总和低 2，II 阶至少低 1；III 阶等于内置总和。
     * 每次升阶先判 20% 是否冒出一条新附魔，新附魔占掉这一阶的一部分点数
     * （无等级附魔占 3 点）。
     */
    public static EnchantPlan.Option upgrade(HolderLookup.RegistryLookup<Enchantment> lookup,
                                             ItemStack gear, EnchantPlan.Option option,
                                             int builtIn, KnowledgeContext context,
                                             RandomSource random) {
        int newTier = Math.min(3, option.tier() + 1);
        int floor = minCost(lookup, option.entries());
        int effective = Math.max(builtIn, floor);
        int tierTarget;
        if (newTier >= 3) {
            tierTarget = Math.max(option.sum(), effective);
        } else {
            int low = option.sum() + 1;
            int high = Math.max(low, effective - 1);
            tierTarget = low + random.nextInt(high - low + 1);
        }
        int increase = Math.max(0, tierTarget - option.sum());

        List<EnchantPlan.Entry> entries = new ArrayList<>(option.entries());
        int addedWeight = 0;

        // 20% 出新附魔，占掉这一阶的点数
        if (increase > 0 && random.nextInt(5) == 0) {
            List<String> available = new ArrayList<>();
            for (Holder<Enchantment> holder : pool(lookup, gear, context)) {
                String id = idOf(holder);
                boolean present = false;
                for (EnchantPlan.Entry entry : entries) {
                    if (entry.enchantment().equals(id)) {
                        present = true;
                        break;
                    }
                }
                if (!present && !conflictsWithEntries(lookup, id, entries)) {
                    available.add(id);
                }
            }
            if (!available.isEmpty()) {
                String id = available.get(random.nextInt(available.size()));
                entries.add(new EnchantPlan.Entry(id, 1));
                addedWeight = weightOf(lookup, id);
            }
        }

        int[] current = new int[entries.size()];
        int[] max = new int[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            EnchantPlan.Entry entry = entries.get(i);
            current[i] = entry.level();
            Holder<Enchantment> holder = find(lookup, entry.enchantment());
            max[i] = holder == null ? entry.level() : maxLevelFor(context, holder);
        }
        int[] grown = grow(current, max, Math.max(0, increase - addedWeight), random);

        List<EnchantPlan.Entry> result = new ArrayList<>(entries.size());
        int sum = 0;
        for (int i = 0; i < entries.size(); i++) {
            String id = entries.get(i).enchantment();
            result.add(new EnchantPlan.Entry(id, grown[i]));
            sum += grown[i] * weightOf(lookup, id);
        }
        return option.with(newTier, sum, result);
    }

    /** 每件至少 1 级，剩下的随机加，最多加到该附魔的上限（含突破）。 */
    private static List<EnchantPlan.Entry> seed(List<Holder<Enchantment>> entries, int total,
                                                KnowledgeContext context, RandomSource random) {
        int[] max = new int[entries.size()];
        int[] weights = new int[entries.size()];
        for (int i = 0; i < max.length; i++) {
            max[i] = maxLevelFor(context, entries.get(i));
            weights[i] = weightOf(entries.get(i));
        }
        int[] levels = distributeWeighted(total, max, weights, random);
        List<EnchantPlan.Entry> result = new ArrayList<>();
        for (int i = 0; i < levels.length; i++) {
            result.add(new EnchantPlan.Entry(idOf(entries.get(i)), levels[i]));
        }
        return result;
    }

    /**
     * 附魔占的等级数：无等级（上限 1）的占 3 级，其余 1 级就是 1 级。
     */
    public static int weightOf(Holder<Enchantment> holder) {
        return holder.value().getMaxLevel() <= 1 ? 3 : 1;
    }

    public static int weightOf(HolderLookup.RegistryLookup<Enchantment> lookup, String id) {
        Holder<Enchantment> holder = find(lookup, id);
        return holder == null ? 1 : weightOf(holder);
    }

    /** 这组词条最少要占的总和（无等级按 3 算）。 */
    private static int minCost(HolderLookup.RegistryLookup<Enchantment> lookup,
                               List<EnchantPlan.Entry> entries) {
        int cost = 0;
        for (EnchantPlan.Entry entry : entries) {
            cost += weightOf(lookup, entry.enchantment());
        }
        return Math.max(1, cost);
    }

    /** 带权重的分配：每件先 1 级（扣它的权重），剩下的按 1 点 1 级加。 */
    public static int[] distributeWeighted(int total, int[] max, int[] weights,
                                           RandomSource random) {
        int[] levels = new int[max.length];
        int used = 0;
        for (int i = 0; i < max.length; i++) {
            levels[i] = max[i] > 0 ? 1 : 0;
            used += levels[i] == 0 ? 0 : weights[i];
        }
        return grow(levels, max, Math.max(0, total - used), random);
    }

    /**
     * 把 total 级分到各条目：每件至少 1 级，至多到各自上限。
     *
     * <p>纯算术，不碰注册表，自检里可以直接跑。
     */
    public static int[] distribute(int total, int[] max, RandomSource random) {
        int[] levels = new int[max.length];
        int current = 0;
        for (int i = 0; i < max.length; i++) {
            levels[i] = max[i] > 0 ? 1 : 0;
            current += levels[i];
        }
        return grow(levels, max, Math.max(0, total - current), random);
    }

    /** 在现有等级上再加 delta 级，只加不减。纯算术。 */
    public static int[] grow(int[] levels, int[] max, int delta, RandomSource random) {
        int[] result = levels.clone();
        if (result.length == 0) {
            return result;
        }
        for (int guard = 0; guard < 1000 && delta > 0; guard++) {
            int index = random.nextInt(result.length);
            if (result[index] < max[index]) {
                result[index]++;
                delta--;
            }
            boolean full = true;
            for (int i = 0; i < result.length; i++) {
                if (result[i] < max[i]) {
                    full = false;
                    break;
                }
            }
            if (full) {
                break;
            }
        }
        return result;
    }

    /** 按注册名找附魔；找不到返回 null。 */
    public static Holder<Enchantment> find(HolderLookup.RegistryLookup<Enchantment> lookup, String id) {
        Identifier identifier;
        try {
            identifier = Identifier.parse(id);
        } catch (RuntimeException error) {
            return null;
        }
        return lookup.get(ResourceKey.create(Registries.ENCHANTMENT, identifier)).orElse(null);
    }

    /**
     * 附魔台的单附魔上限：不突破时最多 IV（对齐原版附魔台的上限），无等级附魔仍是 1。
     *
     * <p>书上的突破词条会把这个上限换成词条里写的隐藏值（原版上限 +1/+2），
     * 具体见 {@link #maxLevelFor}。
     */
    public static int tableCap(int vanillaMax) {
        return vanillaMax <= 1 ? 1 : Math.min(vanillaMax, 4);
    }

    /** 该附魔在方案里的等级上限：无等级（上限 1）的永远是 1，突破也不抬。 */
    public static int maxLevelFor(KnowledgeContext context, Holder<Enchantment> holder) {
        int vanilla = holder.value().getMaxLevel();
        if (vanilla <= 1) {
            return 1;
        }
        int base = tableCap(vanilla);
        return Math.min(context.maxLevel(idOf(holder), base), base + 3);
    }

    /** 附魔的注册名。 */
    public static String idOf(Holder<Enchantment> holder) {
        return holder.unwrapKey().map(key -> key.identifier().toString()).orElse("");
    }

    private static void shuffle(List<String> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Collections.swap(list, i, j);
        }
    }
}
