package com.example.enchantmentresistance.enchant;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 方案的服务端操作：生成、选方案、升阶、确认。
 *
 * <p>方案存在世界级的 {@link EnchantPlans} 里，键是（玩家 UUID，物品注册名）；
 * 物品本身不再带 {@code ENCHANT_PLAN} 组件。所有读写、合法性校验都在服务端，
 * 客机只收 {@code EnchantPlanPayload} 画界面。
 *
 * <p>花费：I→II 5 级、II→III 12 级、确认 3 级；青金石每进一阶扣 3 个
 * （选方案进 I 扣 3、升 II 再扣 3、升 III 再扣 3，到三阶共 9 个）。
 */
public final class PlanService {

    public static final int UPGRADE_I_TO_II = 5;
    public static final int UPGRADE_II_TO_III = 12;
    public static final int CONFIRM = 3;

    /** 每进一阶扣的青金石数量。 */
    public static final int LAPIS_PER_TIER = 3;

    /** 高于这个等级就属于「超越」，物品上要带对应的「超越！」。 */
    public static final int TRANSCENDENCE_LEVEL = 5;

    /** 基础款智识之书的七种。 */
    private static final java.util.Set<String> SET_OF_BASE_BOOKS = java.util.Set.of(
            "ocean", "forest", "winter", "desert", "badlands", "nether", "end",
            "cave", "swamp");

    private PlanService() {
    }

    /**
     * 物品注册名：方案的身份键之一。
     *
     * <p>只用注册名，不用附魔/NBT，所以同类型的不同装备共享方案（策略 A）。
     * 空槽返回空串，管理器按没有方案处理。
     */
    public static String itemId(ItemStack gear) {
        if (gear == null || gear.isEmpty()) {
            return "";
        }
        var id = BuiltInRegistries.ITEM.getKey(gear.getItem());
        return id == null ? "" : id.toString();
    }

    /**
     * 装备放进来但该玩家还没有这件物品类型的方案时，生成第一层的三行。
     *
     * <p>返回是否真的生成了。方案存进管理器，不写物品；所以换台、换一件
     * 同类型装备、退出重进都读同一份，不会重抽。
     */
    /** 方案键：物品注册名 + 书组签名；同一组书不重抽，换书是另一份。 */
    public static String planKey(ItemStack gear, KnowledgeContext context) {
        return itemId(gear) + "|" + context.signature();
    }

    public static boolean ensure(ServerPlayer player, ItemStack gear, int bookshelves,
                                 KnowledgeContext context) {
        if (player == null || gear.isEmpty() || bookshelves <= 0) {
            return false;
        }
        // 已经有附魔的物品不再抽方案（不然留在槽里就能反复附魔）
        if (!gear.getEnchantments().isEmpty()) {
            return false;
        }
        // 附魔书的附魔存在 STORED_ENCHANTMENTS 里；不挡住的话书附魔完会再抽一份
        if (!gear.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) {
            return false;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        EnchantPlans plans = EnchantPlans.get(level);
        if (plans == null) {
            return false;
        }
        String key = planKey(gear, context);
        if (plans.get(player.getUUID(), key) != null) {
            return false;
        }
        HolderLookup.RegistryLookup<Enchantment> lookup =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        int cap = PlanGenerator.levelCap(bookshelves);
        EnchantPlan plan = PlanGenerator.initial(lookup, gear, cap, context, level.getRandom());
        if (plan != null) {
            plans.put(player.getUUID(), key, plan);
            return true;
        }
        return false;
    }

    /**
     * 处理一次菜单按钮点击。
     *
     * @param id 0–2 选方案；10–12 升阶；20–22 确认
     * @return true 表示这次点击被消费了
     */
    public static boolean handle(ServerPlayer player, ItemStack gear, ItemStack lapis, int id,
                                 int bookshelves, int knowledgeTier, KnowledgeContext context) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        // 没书架的台子：附魔页什么都不响应
        if (bookshelves <= 0) {
            return false;
        }
        EnchantPlans plans = EnchantPlans.get(level);
        if (plans == null) {
            return false;
        }
        UUID owner = player.getUUID();
        String key = planKey(gear, context);
        EnchantPlan plan = plans.get(owner, key);
        if (plan == null) {
            return false;
        }
        // 物品已经被附过魔（例如同一张台子的另一位玩家先确认了）：方案不再落到它身上。
        // 方案不再挂在物品上，这一条只能在这里挡。
        if (!gear.getEnchantments().isEmpty()
                || !gear.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) {
            return false;
        }
        HolderLookup.RegistryLookup<Enchantment> lookup =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        if (id >= 0 && id <= 2) {
            if (plan.hasChosen() || id >= plan.candidates().size()) {
                return false;
            }
            if (PlanGenerator.levelCap(bookshelves) <= 0) {
                return false;
            }
            if (!hasLapis(player, lapis, LAPIS_PER_TIER)) {
                return false;
            }
            takeLapis(player, lapis, LAPIS_PER_TIER);
            EnchantPlan.Candidate candidate = plan.candidates().get(id);
            List<EnchantPlan.Option> options =
                    PlanGenerator.deal(lookup, gear, candidate, context, level.getRandom());
            plans.put(owner, key, new EnchantPlan(plan.candidates(), id, options));
            return true;
        }

        if (id >= 10 && id <= 12) {
            int index = id - 10;
            if (!plan.hasChosen() || index >= plan.options().size()) {
                return false;
            }
            EnchantPlan.Option option = plan.options().get(index);
            if (option.tier() >= 3) {
                return false;
            }
            // 附魔等阶由智识书架决定：下一阶不能超过当前等阶
            if (option.tier() + 1 > knowledgeTier) {
                return false;
            }
            int cost = option.tier() == 1 ? UPGRADE_I_TO_II : UPGRADE_II_TO_III;
            if (!canPay(player, cost) || !hasLapis(player, lapis, LAPIS_PER_TIER)) {
                return false;
            }
            payLevels(player, cost);
            takeLapis(player, lapis, LAPIS_PER_TIER);
            List<EnchantPlan.Option> options = new ArrayList<>(plan.options());
            options.set(index, PlanGenerator.upgrade(lookup, gear, option, plan.builtIn(),
                    context, level.getRandom()));
            plans.put(owner, key, new EnchantPlan(plan.candidates(), plan.chosen(), options));
            return true;
        }

        if (id >= 20 && id <= 22) {
            int index = id - 20;
            if (!plan.hasChosen() || index >= plan.options().size()) {
                return false;
            }
            if (!canPay(player, CONFIRM)) {
                return false;
            }
            EnchantPlan.Option option = plan.options().get(index);
            confirm(player, gear, option, lookup, context, level.getRandom());
            // 完成即清：只清自己的记录，别把同类型玩家的方案也带走
            plans.remove(owner, key);
            // 营养均衡：把这次用过的书按条件点亮
            for (String bookKey : context.keys()) {
                if (SET_OF_BASE_BOOKS.contains(key)) {
                    com.example.enchantmentresistance.Advancements.awardCriterion(player,
                            "balanced", bookKey);
                }
            }
            // 扣 3 级 + 触发原版统计/进度
            player.onEnchantmentPerformed(gear, CONFIRM);
            return true;
        }
        return false;
    }

    /** 把选中的成长路线落到物品上：+1、错误知识、超越。 */
    private static void confirm(Player player, ItemStack gear, EnchantPlan.Option option,
                                HolderLookup.RegistryLookup<Enchantment> lookup,
                                KnowledgeContext context, RandomSource random) {
        List<EnchantPlan.Entry> entries = new ArrayList<>(option.entries().size());
        for (EnchantPlan.Entry entry : option.entries()) {
            int level = entry.level();
            int vanilla = vanillaMax(lookup, entry.enchantment(), level);
            int base = PlanGenerator.tableCap(vanilla);
            // 附魔台铁律：不突破时单附魔最多 IV；有突破词条时按书里写的隐藏上限
            level = Math.min(level, context.maxLevel(entry.enchantment(), base));
            int boost = context.boostCount(entry.enchantment());
            if (boost > 0) {
                level = Math.min(level + boost, context.maxLevel(entry.enchantment(), base));
            }
            entries.add(new EnchantPlan.Entry(entry.enchantment(), level));
        }

        // 变体书：该系附魔 50% 概率 +1 级
        if (context.variantKey() != null) {
            java.util.Set<String> line = java.util.Set.copyOf(
                    com.example.enchantmentresistance.item.KnowledgeBookLines.of(context.variantKey()));
            for (int i = 0; i < entries.size(); i++) {
                EnchantPlan.Entry entry = entries.get(i);
                if (line.contains(entry.enchantment()) && random.nextFloat() < 0.5F) {
                    Holder<Enchantment> holder = PlanGenerator.find(lookup, entry.enchantment());
                    int max = holder == null ? entry.level()
                            : PlanGenerator.maxLevelFor(context, holder);
                    int newLevel = Math.min(entry.level() + 1, Math.max(entry.level(), max));
                    entries.set(i, new EnchantPlan.Entry(entry.enchantment(), newLevel));
                }
            }
        }

        // 错误知识：诅咒 / 顶替两条轨道
        boolean curse = false;
        boolean replace = false;
        int error = context.errorLevel();
        if (error == 1) {
            if (random.nextFloat() < 0.25F) {
                if (random.nextBoolean()) {
                    curse = true;
                } else {
                    replace = true;
                }
            }
        } else if (error >= 2) {
            float chance = Math.min(1.0F, 0.25F * error);
            curse = random.nextFloat() < chance;
            replace = random.nextFloat() < chance;
        }
        // 对书而言「顶替」只会塞进一条有用的附魔，等于奖励；书这条直接跳过
        if (replace && !gear.is(net.minecraft.world.item.Items.BOOK)) {
            replaceOne(entries, gear, lookup, random);
        }

        // 最后一道保险：互斥附魔只留先出现的一条
        for (int i = 0; i < entries.size(); i++) {
            for (int j = i + 1; j < entries.size(); j++) {
                if (PlanGenerator.conflicts(lookup, entries.get(i).enchantment(),
                        entries.get(j).enchantment())) {
                    entries.remove(j);
                    j--;
                }
            }
        }

        for (EnchantPlan.Entry entry : entries) {
            Holder<Enchantment> holder = PlanGenerator.find(lookup, entry.enchantment());
            if (holder != null) {
                gear.enchant(holder, entry.level());
            }
        }

        if (curse) {
            applyCurse(gear, lookup, random);
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                com.example.enchantmentresistance.Advancements.award(serverPlayer, "cursed_gear");
            }
        }
        LimitBreaks.grant(gear, context, entries);
        LimitBreaks.markTranscendence(gear);
        DeepSeaStrider.stripDepthStrider(gear);
    }

    /** 顶替：把一条结果换成对该物品无用的附魔（等级照旧）。 */
    private static void replaceOne(List<EnchantPlan.Entry> entries, ItemStack gear,
                                   HolderLookup.RegistryLookup<Enchantment> lookup,
                                   RandomSource random) {
        if (entries.isEmpty()) {
            return;
        }
        List<String> used = new ArrayList<>();
        for (EnchantPlan.Entry entry : entries) {
            used.add(entry.enchantment());
        }
        List<String> useless = new ArrayList<>();
        lookup.listElements().forEach(holder -> {
            String id = PlanGenerator.idOf(holder);
            if (!holder.value().canEnchant(gear) && !used.contains(id)
                    && !PlanGenerator.NEVER_REPLACE.contains(id)) {
                useless.add(id);
            }
        });
        if (useless.isEmpty()) {
            return;
        }
        int index = random.nextInt(entries.size());
        EnchantPlan.Entry old = entries.get(index);
        String replacementId = useless.get(random.nextInt(useless.size()));
        Holder<Enchantment> replacement = PlanGenerator.find(lookup, replacementId);
        // 顶替后的等级不能超过新附魔的上限（无等级就是 I）
        int level = old.level();
        if (replacement != null) {
            level = Math.min(level, Math.max(1, replacement.value().getMaxLevel()));
        }
        entries.set(index, new EnchantPlan.Entry(replacementId, level));
    }

    /**
     * 诅咒轨道：按诅咒的生成权重抽一条，只抽这件物品真的吃得下的。
     *
     * <p>绑定诅咒的 supported_items 是 {@code #minecraft:enchantable/equippable}，
     * 放在剑、镐这类东西上本来就没效果，所以先过滤掉；消失诅咒和损伤诅咒照常。
     */
    private static void applyCurse(ItemStack gear, HolderLookup.RegistryLookup<Enchantment> lookup,
                                   RandomSource random) {
        List<Holder<Enchantment>> curses = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        int total = 0;
        for (String id : List.of("minecraft:binding_curse", "minecraft:vanishing_curse",
                "enchantment_resistance:damage_curse")) {
            Holder<Enchantment> holder = PlanGenerator.find(lookup, id);
            if (holder != null && (holder.value().canEnchant(gear)
                    || gear.is(net.minecraft.world.item.Items.BOOK))) {
                int weight = Math.max(1, holder.value().getWeight());
                curses.add(holder);
                weights.add(weight);
                total += weight;
            }
        }
        if (curses.isEmpty()) {
            return;
        }
        int roll = random.nextInt(total);
        for (int i = 0; i < curses.size(); i++) {
            roll -= weights.get(i);
            if (roll < 0) {
                gear.enchant(curses.get(i), 1);
                return;
            }
        }
        gear.enchant(curses.get(curses.size() - 1), 1);
    }

    private static int vanillaMax(HolderLookup.RegistryLookup<Enchantment> lookup, String id,
                                  int fallback) {
        Holder<Enchantment> holder = PlanGenerator.find(lookup, id);
        return holder == null ? fallback : holder.value().getMaxLevel();
    }

    private static boolean canPay(Player player, int cost) {
        return player.hasInfiniteMaterials() || player.experienceLevel >= cost;
    }

    private static boolean payLevels(Player player, int cost) {
        if (!canPay(player, cost)) {
            return false;
        }
        if (!player.hasInfiniteMaterials()) {
            player.giveExperienceLevels(-cost);
        }
        return true;
    }

    /** 槽里的青金石够不够；创造模式不消耗。 */
    private static boolean hasLapis(Player player, ItemStack lapis, int count) {
        return player.hasInfiniteMaterials()
                || (!lapis.isEmpty() && lapis.getCount() >= count);
    }

    /** 扣青金石；创造模式不扣。 */
    private static void takeLapis(Player player, ItemStack lapis, int count) {
        if (!player.hasInfiniteMaterials()) {
            lapis.shrink(count);
        }
    }
}
