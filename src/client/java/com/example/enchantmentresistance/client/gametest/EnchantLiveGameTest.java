package com.example.enchantmentresistance.client.gametest;

import com.example.enchantmentresistance.client.screen.EnchantTableScreen;
import com.example.enchantmentresistance.enchant.EnchantPlan;
import com.example.enchantmentresistance.enchant.EnchantPlans;
import com.example.enchantmentresistance.enchant.KnowledgeContext;
import com.example.enchantmentresistance.enchant.PlanGenerator;
import com.example.enchantmentresistance.enchant.PlanService;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.menu.EnchantTableMenu;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;

import java.util.HashSet;
import java.util.Set;

/**
 * 真链路目检：摆台子 → 服务端开菜单 → 塞物品 → 鼠标点第一层 / 升阶 / 确认 → 查结果。
 *
 * <p>和 {@link EnchantScreenGameTest} 的区别：那个用客户端合成菜单，只验渲染；
 * 这个走真正的服务端菜单和按钮包，把整套流程从头到尾跑一遍。
 */
public class EnchantLiveGameTest implements FabricClientGameTest {

    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 166;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(20);
            context.getInput().resizeWindow(1280, 720);
            context.waitTicks(5);

            var server = world.getServer();
            var connection = world.getConnection();

            // 摆附魔台 + 一圈书架（贴着玩家脚边放，地面是空气的地方才会被算成有效书架）
            BlockPos table = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ServerLevel level = player.level();
                BlockPos pos = player.blockPosition().offset(0, 0, 3);
                level.setBlockAndUpdate(pos, Blocks.ENCHANTING_TABLE.defaultBlockState());
                for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
                    // 智识书架：附魔等阶要靠它，测试要走 I→II→III 就摆满
                    level.setBlockAndUpdate(pos.offset(offset),
                            com.example.enchantmentresistance.block.KnowledgeBookshelfBlock.block().defaultBlockState());
                }
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, p) -> new EnchantTableMenu(id, inventory,
                                ContainerLevelAccess.create(level, pos)),
                        Component.literal("附魔")));
                return pos;
            });

            context.waitForScreen(EnchantTableScreen.class);

            // 书、镐子、青金石、经验
            server.runOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                if (player.containerMenu instanceof EnchantTableMenu menu) {
                    menu.container().setItem(0, new ItemStack(KnowledgeBooks.get("badlands")));
                    menu.container().setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
                    menu.container().setItem(3, new ItemStack(Items.LAPIS_LAZULI, 64));
                }
                player.giveExperienceLevels(30);
            });
            context.waitTicks(10);
            context.takeScreenshot("enchant-live-layer1");

            // 物品应该落在方块实体上，而不是菜单里临时的那份
            boolean onBlockEntity = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                var be = level.getBlockEntity(table);
                return be instanceof com.example.enchantmentresistance.menu.EnchantTableStorage storage
                        && storage.enchantmentResistance$slots().getItem(2).is(Items.DIAMOND_PICKAXE);
            });
            if (!onBlockEntity) {
                throw new AssertionError("附魔台没有把物品存在方块实体上");
            }

            // 智识之书要能放进雕纹书架；智识书架配方要能加载
            boolean bookshelfData = server.computeOnServer(minecraft -> {
                boolean tag = new ItemStack(KnowledgeBooks.get("forest"))
                        .is(net.minecraft.tags.ItemTags.BOOKSHELF_BOOKS);
                boolean recipe = minecraft.getRecipeManager().byKey(
                                ResourceKey.create(Registries.RECIPE,
                                        com.example.enchantmentresistance.EnchantmentResistance
                                                .id("knowledge_bookshelf")))
                        .isPresent();
                boolean axe = com.example.enchantmentresistance.block.KnowledgeBookshelfBlock.block()
                        .defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE);
                return tag && recipe && axe;
            });
            if (!bookshelfData) {
                throw new AssertionError("智识之书不在雕纹书架标签里，或智识书架配方/斧类挖掘标签没加载");
            }

            // 方案挂在（玩家，物品类型）上：取出来、再放一把同类型的新镐，不能重抽
            EnchantPlan pickaxePlan = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                EnchantPlans plans = EnchantPlans.get(player.level());
                EnchantPlan plan = plans == null ? null
                        : plans.getAny(player.getUUID(), "minecraft:diamond_pickaxe");
                if (player.containerMenu instanceof EnchantTableMenu menu) {
                    menu.container().setItem(2, ItemStack.EMPTY);
                }
                return plan;
            });
            if (pickaxePlan == null) {
                throw new AssertionError("放上镐子后管理器里没有生成方案");
            }
            context.waitTicks(5);
            server.runOnServer(minecraft -> {
                if (connection.getServerPlayer().containerMenu instanceof EnchantTableMenu menu) {
                    menu.container().setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
                }
            });
            context.waitTicks(5);
            boolean stable = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                EnchantPlans plans = EnchantPlans.get(player.level());
                return plans != null
                        && plans.getAny(player.getUUID(), "minecraft:diamond_pickaxe") == pickaxePlan;
            });
            if (!stable) {
                throw new AssertionError("取出再放回同类型装备后方案被重抽了");
            }

            // 不同物品类型各自独立，互不串方案
            server.runOnServer(minecraft -> {
                if (connection.getServerPlayer().containerMenu instanceof EnchantTableMenu menu) {
                    menu.container().setItem(2, new ItemStack(Items.DIAMOND_SWORD));
                }
            });
            context.waitTicks(5);
            boolean independent = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                EnchantPlans plans = EnchantPlans.get(player.level());
                return plans != null
                        && plans.getAny(player.getUUID(), "minecraft:diamond_sword") != null
                        && plans.getAny(player.getUUID(), "minecraft:diamond_pickaxe") == pickaxePlan;
            });
            if (!independent) {
                throw new AssertionError("换物品类型后方案没有各自独立");
            }
            server.runOnServer(minecraft -> {
                if (connection.getServerPlayer().containerMenu instanceof EnchantTableMenu menu) {
                    menu.container().setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
                }
            });
            context.waitTicks(5);

            // 存盘往返：管理器编成 NBT 再读回来，方案不丢
            boolean roundTrip = server.computeOnServer(minecraft -> {
                java.util.UUID id = java.util.UUID.nameUUIDFromBytes(
                        "plan-storage".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                EnchantPlan plan = new EnchantPlan(
                        java.util.List.of(new EnchantPlan.Candidate(
                                "minecraft:efficiency", "minecraft:unbreaking", 8)),
                        0,
                        java.util.List.of(new EnchantPlan.Option(1, 3, java.util.List.of(
                                new EnchantPlan.Entry("minecraft:efficiency", 2),
                                new EnchantPlan.Entry("minecraft:unbreaking", 1)))));
                EnchantPlans data = new EnchantPlans();
                data.put(id, "minecraft:diamond_pickaxe", plan);
                var tag = EnchantPlans.CODEC
                        .encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow();
                EnchantPlans decoded = EnchantPlans.CODEC
                        .parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow();
                return plan.equals(decoded.get(id, "minecraft:diamond_pickaxe"))
                        && decoded.get(id, "minecraft:diamond_axe") == null;
            });
            if (!roundTrip) {
                throw new AssertionError("附魔方案存盘往返后内容不对");
            }

            // 第一层：点第一行选方案
            clickGui(context, 100, 30);
            context.waitTicks(10);
            context.takeScreenshot("enchant-live-layer2");

            // 第二层：点长格升一阶，再点短格确认
            clickGui(context, 100, 30);
            context.waitTicks(8);
            clickGui(context, 161, 30);
            context.waitTicks(10);

            boolean enchanted = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                return !player.containerMenu.getSlot(2).getItem().getEnchantments().isEmpty();
            });
            if (!enchanted) {
                throw new AssertionError("确认之后物品上没有附魔");
            }

            // 经验：30 − 升阶 5 − 确认 3 = 22
            int levels = server.computeOnServer(minecraft ->
                    connection.getServerPlayer().experienceLevel);
            if (levels != 22) {
                throw new AssertionError("经验应为 22，实际 " + levels);
            }

            // 完成即清：只清这位玩家这件物品类型的记录
            boolean cleared = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                EnchantPlans plans = EnchantPlans.get(player.level());
                return plans != null
                        && plans.getAny(player.getUUID(), "minecraft:diamond_pickaxe") == null;
            });
            if (!cleared) {
                throw new AssertionError("完成附魔后没有清除方案记录");
            }

            // 没书架的附魔台不认方案：存档里有记录也不能操作
            boolean noShelfRejects = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ItemStack gear = new ItemStack(Items.DIAMOND_SWORD);
                EnchantPlan plan = new EnchantPlan(
                        java.util.List.of(new EnchantPlan.Candidate(
                                "minecraft:sharpness", "minecraft:unbreaking", 7)),
                        0,
                        java.util.List.of(new EnchantPlan.Option(3, 5,
                                java.util.List.of(new EnchantPlan.Entry("minecraft:sharpness", 4)))));
                EnchantPlans plans = EnchantPlans.get(player.level());
                if (plans == null) {
                    return false;
                }
                plans.put(player.getUUID(), PlanService.planKey(gear, KnowledgeContext.of()), plan);
                boolean handled = PlanService.handle(player, gear,
                        new ItemStack(Items.LAPIS_LAZULI, 64), 20, 0, 3, KnowledgeContext.of());
                plans.remove(player.getUUID(), PlanService.planKey(gear, KnowledgeContext.of()));
                return !handled;
            });
            if (!noShelfRejects) {
                throw new AssertionError("没书架的附魔台不该接受方案操作");
            }

            // 没书时盔甲只剩耐久一条，方案也应该只有一条
            boolean single = server.computeOnServer(minecraft -> {
                var lookup = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var plan = PlanGenerator.initial(lookup,
                        new ItemStack(Items.DIAMOND_CHESTPLATE), 12, KnowledgeContext.of(),
                        RandomSource.create(1));
                return plan != null && plan.candidates().get(0).second().isEmpty();
            });
            if (!single) {
                throw new AssertionError("没书时盔甲方案应只有耐久一条");
            }

            // 寒冬书要带上弹射物保护
            boolean hasProjectile = server.computeOnServer(minecraft -> {
                var lookup = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var winter = KnowledgeContext.of(new ItemStack(KnowledgeBooks.get("winter")));
                var pool = PlanGenerator.pool(lookup, new ItemStack(Items.DIAMOND_CHESTPLATE), winter);
                return pool.stream().anyMatch(holder -> holder.unwrapKey()
                        .map(key -> "minecraft:projectile_protection".equals(key.identifier().toString()))
                        .orElse(false));
            });
            if (!hasProjectile) {
                throw new AssertionError("寒冬书里没有弹射物保护");
            }

            // I 阶总和被锁在「内置总和 − 2」以下，且能滚出不同的值
            boolean varied = server.computeOnServer(minecraft -> {
                var lookup = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var gear = new ItemStack(Items.DIAMOND_PICKAXE);
                var candidate = new EnchantPlan.Candidate(
                        "minecraft:efficiency", "minecraft:unbreaking", 10);
                Set<Integer> sums = new HashSet<>();
                for (int seed = 0; seed < 20; seed++) {
                    var options = PlanGenerator.deal(lookup, gear, candidate,
                            KnowledgeContext.of(), RandomSource.create(seed));
                    for (var option : options) {
                        if (option.sum() > 8 || option.sum() < option.entries().size()) {
                            throw new AssertionError("I 阶总和越界: " + option.sum());
                        }
                        sums.add(option.sum());
                    }
                }
                return sums.size() > 1;
            });
            if (!varied) {
                throw new AssertionError("等级总和没在上限以内随机");
            }

            // 内置总和：上限 12 时区间应是 [4, 12]
            boolean bandOk = server.computeOnServer(minecraft -> {
                var lookup = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var gear = new ItemStack(Items.DIAMOND_PICKAXE);
                for (int seed = 0; seed < 60; seed++) {
                    var plan = PlanGenerator.initial(lookup, gear, 12, KnowledgeContext.of(),
                            RandomSource.create(seed));
                    for (var candidate : plan.candidates()) {
                        if (candidate.builtIn() < 4 || candidate.builtIn() > 12) {
                            throw new AssertionError("内置总和越界: " + candidate.builtIn());
                        }
                    }
                }
                return true;
            });
            if (!bandOk) {
                throw new AssertionError("内置总和区间不对");
            }

            // 无等级附魔（精准采集）占 3 级
            boolean weighted = server.computeOnServer(minecraft -> {
                var lookup = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var gear = new ItemStack(Items.DIAMOND_PICKAXE);
                var knowledge = KnowledgeContext.of(new ItemStack(KnowledgeBooks.get("badlands")));
                var silk = PlanGenerator.find(lookup, "minecraft:silk_touch");
                if (silk == null || PlanGenerator.weightOf(silk) != 3) {
                    throw new AssertionError("精准采集的权重不是 3");
                }
                int silkSeen = 0;
                for (int seed = 0; seed < 60; seed++) {
                    var plan = PlanGenerator.initial(lookup, gear, 12, knowledge,
                            RandomSource.create(seed));
                    if (plan == null) {
                        continue;
                    }
                    for (var candidate : plan.candidates()) {
                        var options = PlanGenerator.deal(lookup, gear, candidate, knowledge,
                                RandomSource.create(seed));
                        for (var option : options) {
                            int cost = 0;
                            for (var entry : option.entries()) {
                                var holder = PlanGenerator.find(lookup, entry.enchantment());
                                int weight = holder == null ? 1 : PlanGenerator.weightOf(holder);
                                cost += weight * entry.level();
                                if (entry.enchantment().equals("minecraft:silk_touch")) {
                                    silkSeen++;
                                }
                            }
                            if (option.sum() < cost) {
                                throw new AssertionError("总和 " + option.sum()
                                        + " 小于实际占用 " + cost);
                            }
                        }
                    }
                }
                return silkSeen > 0;
            });
            if (!weighted) {
                throw new AssertionError("没抽到精准采集，样本不够");
            }

            // +1 与突破：锋利 6 → +1 → 7，超过 V，应打上「超越！」
            server.runOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                if (player.containerMenu instanceof EnchantTableMenu menu) {
                    ItemStack book = new ItemStack(KnowledgeBooks.get("badlands"));
                    com.example.enchantmentresistance.item.KnowledgeBookItem.setData(book,
                            new com.example.enchantmentresistance.item.KnowledgeData(0,
                                    java.util.List.of("minecraft:sharpness"),
                                    java.util.List.of(new com.example.enchantmentresistance.item.KnowledgeData.Breakthrough(
                                            "minecraft:sharpness", 7))));
                    menu.container().setItem(0, book);

                    ItemStack gear = new ItemStack(Items.DIAMOND_SWORD);
                    putPlan(player, gear, new EnchantPlan(
                            java.util.List.of(new EnchantPlan.Candidate(
                                    "minecraft:sharpness", "minecraft:unbreaking", 7)),
                            0,
                            java.util.List.of(new EnchantPlan.Option(3, 6,
                                    java.util.List.of(new EnchantPlan.Entry(
                                            "minecraft:sharpness", 6))))));
                    menu.container().setItem(2, gear);
                }
            });
            context.waitTicks(8);
            clickGui(context, 161, 30);
            context.waitTicks(10);

            boolean boosted = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ItemStack gear = player.containerMenu.getSlot(2).getItem();
                var transcendence = gear.get(com.example.enchantmentresistance.enchant.ModComponents.TRANSCENDENCE);
                boolean sharp = gear.getEnchantments().keySet().stream().anyMatch(holder ->
                        holder.unwrapKey().map(key -> key.identifier().toString()
                                .equals("minecraft:sharpness")).orElse(false)
                                && gear.getEnchantments().getLevel(holder) == 7);
                return sharp && transcendence != null
                        && transcendence.enchantments().contains("minecraft:sharpness");
            });
            if (!boosted) {
                throw new AssertionError("+1 / 突破 / 超越 没有生效");
            }

            // 错误知识 IIII：必出一条诅咒
            server.runOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                if (player.containerMenu instanceof EnchantTableMenu menu) {
                    ItemStack book = new ItemStack(KnowledgeBooks.get("badlands"));
                    com.example.enchantmentresistance.item.KnowledgeBookItem.setData(book,
                            com.example.enchantmentresistance.item.KnowledgeData.CLEAN.withError(4));
                    menu.container().setItem(0, book);

                    ItemStack gear = new ItemStack(Items.DIAMOND_SWORD);
                    putPlan(player, gear, new EnchantPlan(
                            java.util.List.of(new EnchantPlan.Candidate(
                                    "minecraft:sharpness", "minecraft:unbreaking", 9)),
                            0,
                            java.util.List.of(new EnchantPlan.Option(3, 5,
                                    java.util.List.of(new EnchantPlan.Entry(
                                            "minecraft:sharpness", 5))))));
                    menu.container().setItem(2, gear);
                }
            });
            context.waitTicks(8);
            clickGui(context, 161, 30);
            context.waitTicks(10);

            boolean cursed = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ItemStack gear = player.containerMenu.getSlot(2).getItem();
                boolean hasCurse = gear.getEnchantments().keySet().stream().anyMatch(holder ->
                        holder.unwrapKey().map(key -> {
                            String id = key.identifier().toString();
                            return id.equals("minecraft:binding_curse")
                                    || id.equals("minecraft:vanishing_curse")
                                    || id.equals("enchantment_resistance:damage_curse");
                        }).orElse(false));
                // 顶替轨道也可能抽到诅咒，这里只要求「至少出一条诅咒」
                return hasCurse;
            });
            if (!cursed) {
                throw new AssertionError("错误知识 IIII 应必出一条诅咒");
            }

            // 切到制书页
            clickGui(context, 158, 8);
            context.waitTicks(8);
            boolean craftMode = server.computeOnServer(minecraft ->
                    connection.getServerPlayer().containerMenu instanceof EnchantTableMenu menu
                            && menu.craftMode());
            if (!craftMode) {
                throw new AssertionError("制书按钮没有切页");
            }
            context.takeScreenshot("enchant-craft");

            // 制书页的 shift 快捷转移：背包 ↔ 输入格
            boolean craftQuickMove = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                if (!(player.containerMenu instanceof EnchantTableMenu menu)) {
                    return false;
                }
                // 群系不一定有产物书；这里只测快捷转移，临时把产物下标打开
                menu.setData(EnchantTableMenu.DATA_PRODUCT, 0);
                int from = -1;
                for (int i = 0; i < menu.slots.size(); i++) {
                    var candidate = menu.getSlot(i);
                    if (candidate.container == player.getInventory() && candidate.getContainerSlot() == 0) {
                        from = i;
                        break;
                    }
                }
                if (from < 0) {
                    return false;
                }
                // 一组书快捷转移：输入格只收 1 本，剩下的留在背包
                player.getInventory().setItem(0, new ItemStack(Items.BOOK, 5));
                menu.clicked(from, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, player);
                var in = menu.container().getItem(EnchantTableMenu.CRAFT_INPUT);
                boolean movedOneIn = in.is(Items.BOOK) && in.getCount() == 1;
                int left = player.getInventory().getItem(0).getCount();
                // 再快捷转移一次：输入格已满 1 本，不该叠进去
                menu.clicked(from, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, player);
                boolean stillOne = menu.container().getItem(EnchantTableMenu.CRAFT_INPUT).getCount() == 1;
                menu.clicked(EnchantTableMenu.CRAFT_INPUT, 0,
                        net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, player);
                boolean movedOut = menu.container().getItem(EnchantTableMenu.CRAFT_INPUT).isEmpty();
                return movedOneIn && left == 4 && stillOne && movedOut;
            });
            if (!craftQuickMove) {
                throw new AssertionError("制书页 shift 快捷转移：背包和输入格之间不工作");
            }

            // 悬停到切换按钮上，看提示文案
            hoverGui(context, 158, 8);
            context.waitTicks(3);
            context.takeScreenshot("enchant-craft-hover");

            // 制书后端：先验证输出格阻塞时不会提前解锁/消耗输入，再验证交付。
            server.runOnServer(minecraft -> {
                var nether = minecraft.getLevel(net.minecraft.world.level.Level.NETHER);
                var pos = new BlockPos(0, 70, 0);
                nether.setBlockAndUpdate(pos, Blocks.ENCHANTING_TABLE.defaultBlockState());
                if (nether.getBlockEntity(pos) instanceof com.example.enchantmentresistance.menu.EnchantTableStorage storage
                        && nether.getBlockEntity(pos) instanceof com.example.enchantmentresistance.menu.EnchantTableProduction p) {
                    storage.enchantmentResistance$slots().setItem(4, new ItemStack(Items.BOOK));
                    storage.enchantmentResistance$slots().setItem(5, new ItemStack(Items.COBBLESTONE));
                    p.enchantmentResistance$start(nether, pos, "nether", 2);
                    p.enchantmentResistance$finishNow();
                    p.enchantmentResistance$tick(nether, pos);
                    if (!p.enchantmentResistance$producing()) {
                        throw new AssertionError("输出格阻塞时生产状态提前结束");
                    }
                    if (!storage.enchantmentResistance$slots().getItem(4).is(Items.BOOK)) {
                        throw new AssertionError("输出格阻塞时输入书被提前消耗");
                    }
                    storage.enchantmentResistance$slots().setItem(5, ItemStack.EMPTY);
                    p.enchantmentResistance$tick(nether, pos);
                }
            });
            boolean produced = server.computeOnServer(minecraft -> {
                var nether = minecraft.getLevel(net.minecraft.world.level.Level.NETHER);
                return nether.getBlockEntity(new BlockPos(0, 70, 0))
                        instanceof com.example.enchantmentresistance.menu.EnchantTableStorage storage
                        && storage.enchantmentResistance$slots().getItem(5).is(KnowledgeBooks.get("nether"))
                        && storage.enchantmentResistance$slots().getItem(4).isEmpty()
                        && !(nether.getBlockEntity(new BlockPos(0, 70, 0))
                        instanceof com.example.enchantmentresistance.menu.EnchantTableProduction p && p.enchantmentResistance$producing());
            });
            if (!produced) {
                throw new AssertionError("制书没有正确交付下界之书或输入未消耗");
            }

            // 拆除仍在生产的附魔台：按设计不掉内容，但必须撤销本任务添加的强制加载。
            boolean removalReleased = server.computeOnServer(minecraft -> {
                var nether = minecraft.getLevel(net.minecraft.world.level.Level.NETHER);
                var pos = new BlockPos(32, 70, 0); // 独立区块，避免和上一项测试共享强制加载状态
                nether.setBlockAndUpdate(pos, Blocks.ENCHANTING_TABLE.defaultBlockState());
                if (!(nether.getBlockEntity(pos) instanceof com.example.enchantmentresistance.menu.EnchantTableStorage storage)
                        || !(nether.getBlockEntity(pos) instanceof com.example.enchantmentresistance.menu.EnchantTableProduction p)) {
                    return false;
                }
                storage.enchantmentResistance$slots().setItem(4, new ItemStack(Items.BOOK));
                p.enchantmentResistance$start(nether, pos, "nether", 200);
                long chunkKey = net.minecraft.world.level.ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
                boolean forcedDuring = nether.getForceLoadedChunks().contains(chunkKey);
                nether.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                boolean forcedAfter = nether.getForceLoadedChunks().contains(chunkKey);
                return forcedDuring && !forcedAfter;
            });
            if (!removalReleased) {
                throw new AssertionError("拆除生产中的附魔台后没有正确释放强制加载");
            }

            // 同一 chunk 内两台附魔台并行制书：先完成的一台不能解除另一台仍在使用的强制加载。
            boolean sharedLeaseReleased = server.computeOnServer(minecraft -> {
                var nether = minecraft.getLevel(net.minecraft.world.level.Level.NETHER);
                var first = new BlockPos(64, 70, 64);
                var second = new BlockPos(66, 70, 64);
                nether.setBlockAndUpdate(first, Blocks.ENCHANTING_TABLE.defaultBlockState());
                nether.setBlockAndUpdate(second, Blocks.ENCHANTING_TABLE.defaultBlockState());
                if (!(nether.getBlockEntity(first) instanceof com.example.enchantmentresistance.menu.EnchantTableStorage firstStorage)
                        || !(nether.getBlockEntity(first) instanceof com.example.enchantmentresistance.menu.EnchantTableProduction firstProduction)
                        || !(nether.getBlockEntity(second) instanceof com.example.enchantmentresistance.menu.EnchantTableStorage secondStorage)
                        || !(nether.getBlockEntity(second) instanceof com.example.enchantmentresistance.menu.EnchantTableProduction secondProduction)) {
                    return false;
                }
                firstStorage.enchantmentResistance$slots().setItem(4, new ItemStack(Items.BOOK));
                secondStorage.enchantmentResistance$slots().setItem(4, new ItemStack(Items.BOOK));
                firstProduction.enchantmentResistance$start(nether, first, "nether", 2);
                secondProduction.enchantmentResistance$start(nether, second, "nether", 2);
                long chunkKey = net.minecraft.world.level.ChunkPos.pack(first.getX() >> 4, first.getZ() >> 4);
                boolean forcedWithBoth = nether.getForceLoadedChunks().contains(chunkKey);
                firstProduction.enchantmentResistance$finishNow();
                secondProduction.enchantmentResistance$finishNow();
                firstProduction.enchantmentResistance$tick(nether, first);
                boolean forcedAfterFirst = nether.getForceLoadedChunks().contains(chunkKey);
                secondProduction.enchantmentResistance$tick(nether, second);
                boolean forcedAfterBoth = nether.getForceLoadedChunks().contains(chunkKey);
                return forcedWithBoth && forcedAfterFirst && !forcedAfterBoth;
            });
            if (!sharedLeaseReleased) {
                throw new AssertionError("同一区块内的并行制书任务没有正确共享强制加载租约");
            }

            // 讲台：建立图书馆，再在范围里建第二座
            BlockPos lecternPos = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ServerLevel level = player.level();
                BlockPos pos = player.blockPosition().offset(3, 0, 3);
                level.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState());
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            BlockPos shelf = pos.offset(dx, dy, dz);
                            if (!shelf.equals(pos) && level.getBlockState(shelf).isAir()) {
                                level.setBlockAndUpdate(shelf, Blocks.BOOKSHELF.defaultBlockState());
                            }
                        }
                    }
                }
                player.openMenu((net.minecraft.world.level.block.entity.LecternBlockEntity)
                        level.getBlockEntity(pos));
                return pos;
            });
            context.waitTicks(10);
            // 走真实路径：客机发「建立图书馆」自定义包
            context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                    .send(new com.example.enchantmentresistance.net.RegisterLibraryPayload(lecternPos)));
            context.waitTicks(10);
            String libraryState = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                if (!(level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternLibrary state)) {
                    return "no-interface";
                }
                return "reg=" + state.enchantmentResistance$registered() + " lvl=" + state.enchantmentResistance$level()
                        + " shelves=" + state.enchantmentResistance$shelves() + " failed=" + state.enchantmentResistance$registerFailed();
            });
            if (!libraryState.startsWith("reg=true")) {
                throw new AssertionError("建立图书馆失败: " + libraryState);
            }

            // 讲台的图书馆规模：智识书架一个顶仨
            boolean shelfWeight = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ServerLevel level = player.level();
                if (!(level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternLibrary library)) {
                    return false;
                }
                library.enchantmentResistance$tickAndSync(level, lecternPos);
                int before = library.enchantmentResistance$shelves();
                BlockPos extra = lecternPos.offset(4, 0, 0);
                level.setBlockAndUpdate(extra,
                        com.example.enchantmentresistance.block.KnowledgeBookshelfBlock.block().defaultBlockState());
                library.enchantmentResistance$tickAndSync(level, lecternPos);
                int after = library.enchantmentResistance$shelves();
                return after == before + 3;
            });
            if (!shelfWeight) {
                throw new AssertionError("讲台检索书架时，智识书架没有按 3 个计");
            }

            boolean boardRows = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                if (!(level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternBoard board)) {
                    return false;
                }
                // 正常是每 2 天一条，测试里手动补一条
                board.enchantmentResistance$debugFill();
                return !board.enchantmentResistance$rowResult(0).isEmpty();
            });
            if (!boardRows) {
                throw new AssertionError("委托板没有生成委托");
            }

            // 截一张委托板的图
            context.setScreen(() -> {
                var client = net.minecraft.client.Minecraft.getInstance();
                com.example.enchantmentresistance.client.BoardMemory.setLastPos(lecternPos);
                var menu = new com.example.enchantmentresistance.menu.BoardMenu(0, client.player.getInventory());
                return new com.example.enchantmentresistance.client.screen.LibraryBoardScreen(menu,
                        client.player.getInventory(), net.minecraft.network.chat.Component.literal("图书馆"));
            });
            context.waitTicks(5);
            context.takeScreenshot("library-board");

            // 让一位图书管理员认领讲台（否则仪式开不了）
            boolean librarianClaimed = server.computeOnServer(minecraft -> {
                ServerLevel level = connection.getServerPlayer().level();
                var villager = new net.minecraft.world.entity.npc.villager.Villager(
                        net.minecraft.world.entity.EntityTypes.VILLAGER, level);
                villager.setPos(lecternPos.getX() + 0.5, lecternPos.getY() + 1, lecternPos.getZ() + 0.5);
                if (villager == null) {
                    return false;
                }
                var profession = level.registryAccess()
                        .lookupOrThrow(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION)
                        .getOrThrow(net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN);
                villager.setNoAi(true);
                villager.setVillagerData(villager.getVillagerData().withProfession(profession));
                villager.getBrain().setMemory(
                        net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE,
                        net.minecraft.core.GlobalPos.of(level.dimension(), lecternPos));
                villager.setPos(lecternPos.getX() + 0.5, lecternPos.getY(), lecternPos.getZ() + 0.5);
                level.addFreshEntity(villager);
                return true;
            });
            if (!librarianClaimed) {
                throw new AssertionError("测试里没能造出图书管理员");
            }
            context.waitTicks(5);

            // 接一条委托：按成本串发材料，再发接受包
            boolean materialsGiven = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                var level = player.level();
                if (!(level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternBoard board)) {
                    return false;
                }
                String cost = board.enchantmentResistance$rowCost(0);
                if (cost == null || cost.isEmpty()) {
                    return false;
                }
                if (!(level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.menu.LecternInventory lecternInventory)) {
                    return false;
                }
                var container = lecternInventory.enchantmentResistance$inventory();
                int slot = 0;
                for (String part : cost.split(";")) {
                    // 一条账目可能写成「甲=n/乙=m」的等价替代，给材料时取第一种写法就够
                    String first = part.split("/", 2)[0];
                    int eq = first.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    String id = first.substring(0, eq);
                    int count = Integer.parseInt(first.substring(eq + 1));
                    net.minecraft.resources.Identifier identifier = id.contains(":")
                            ? net.minecraft.resources.Identifier.parse(id)
                            : net.minecraft.resources.Identifier.withDefaultNamespace(id);
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .get(identifier)
                            .map(ref -> ref.value())
                            .orElse(net.minecraft.world.item.Items.AIR);
                    if (item != net.minecraft.world.item.Items.AIR && slot < container.getContainerSize()) {
                        container.setItem(slot++, new net.minecraft.world.item.ItemStack(item, count));
                    }
                }
                return true;
            });
            if (!materialsGiven) {
                throw new AssertionError("拿不到委托成本");
            }
            context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                    .send(new com.example.enchantmentresistance.net.AcceptCommissionPayload(lecternPos, 0)));
            context.waitTicks(10);
            boolean pendingStarted = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                return level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternBoard board
                        && board.enchantmentResistance$pendingFinish() > 0;
            });
            if (!pendingStarted) {
                throw new AssertionError("接受委托后没有进入进行中");
            }

            // 讲台必须有服务端 ticker，否则“到点提醒”永远不会触发
            boolean lecternTicker = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                var block = Blocks.LECTERN;
                return block instanceof net.minecraft.world.level.block.EntityBlock entityBlock
                        && entityBlock.getTicker(level, block.defaultBlockState(),
                                net.minecraft.world.level.block.entity.BlockEntityTypes.LECTERN) != null;
            });
            if (!lecternTicker) {
                throw new AssertionError("讲台没有服务端 ticker，委托到点提醒不会触发");
            }

            // 仪式期间必须强制加载讲台区块，否则玩家走远后区块卸载，到点不会提醒
            boolean chunkForced = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                long key = net.minecraft.world.level.ChunkPos.pack(
                        lecternPos.getX() >> 4, lecternPos.getZ() >> 4);
                return level.getForceLoadedChunks().contains(key);
            });
            if (!chunkForced) {
                throw new AssertionError("仪式进行中没有强制加载讲台区块");
            }

            // 到点直接结算：接单人在线时 ticker 到点就结算，不用打开讲台
            boolean resolveRequested = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                if (level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternLibrary library) {
                    library.enchantmentResistance$resolveNow(level, lecternPos);
                    return true;
                }
                return false;
            });
            if (!resolveRequested) {
                throw new AssertionError("找不到测试讲台");
            }
            context.waitTicks(5);
            boolean settled = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                return level.getBlockEntity(lecternPos)
                        instanceof com.example.enchantmentresistance.ritual.LecternBoard board
                        && board.enchantmentResistance$pendingFinish() == 0;
            });
            if (!settled) {
                throw new AssertionError("到点没有自动结算");
            }
            boolean chunkReleased = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                long key = net.minecraft.world.level.ChunkPos.pack(
                        lecternPos.getX() >> 4, lecternPos.getZ() >> 4);
                return !level.getForceLoadedChunks().contains(key);
            });
            if (!chunkReleased) {
                throw new AssertionError("仪式结算后没有释放讲台区块强制加载");
            }

            boolean duplicateBlocked = server.computeOnServer(minecraft -> {
                var level = connection.getServerPlayer().level();
                BlockPos second = lecternPos.offset(5, 0, 0);
                level.setBlockAndUpdate(second, Blocks.LECTERN.defaultBlockState());
                if (!(level.getBlockEntity(second)
                        instanceof com.example.enchantmentresistance.ritual.LecternLibrary secondLibrary)) {
                    return false;
                }
                secondLibrary.enchantmentResistance$register(level, second);
                return !secondLibrary.enchantmentResistance$registered() && secondLibrary.enchantmentResistance$registerFailed();
            });
            if (!duplicateBlocked) {
                throw new AssertionError("同范围内第二座图书馆不该建成");
            }

            // 上次看的是委托板时，讲台应直接开委托板菜单（避免先开讲台再换屏的两下闪）
            boolean directBoard = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                var be = player.level().getBlockEntity(lecternPos);
                if (!(be instanceof com.example.enchantmentresistance.ritual.LecternLibrary library)
                        || !(be instanceof net.minecraft.world.MenuProvider provider)) {
                    return false;
                }
                library.enchantmentResistance$setBoardPage(true);
                var menu = provider.createMenu(0, player.getInventory(), player);
                boolean board = menu instanceof com.example.enchantmentresistance.menu.BoardMenu;
                library.enchantmentResistance$setBoardPage(false);
                return board;
            });
            if (!directBoard) {
                throw new AssertionError("上次是委托板时，讲台应直接开委托板菜单");
            }

            // 越共：在树叶下潜行 1 秒 → 隐身；站起立刻失效
            server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                ServerLevel level = player.level();
                var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var holder = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("enchantment_resistance", "viet_cong")));
                var helmet = new ItemStack(Items.LEATHER_HELMET);
                var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                mutable.set(holder, 1);
                helmet.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        mutable.toImmutable());
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, helmet);
                var head = player.blockPosition().above(2);
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            level.setBlockAndUpdate(head.offset(dx, -dy, dz),
                                    Blocks.OAK_LEAVES.defaultBlockState());
                        }
                    }
                }
                player.setShiftKeyDown(true);
                return true;
            });
            // 轮询到隐身（最多 40 tick），避免固定等待的时序抖动
            boolean leafInvisible = false;
            for (int i = 0; i < 20 && !leafInvisible; i++) {
                context.waitTicks(2);
                leafInvisible = server.computeOnServer(minecraft ->
                        connection.getServerPlayer().hasEffect(
                                com.example.enchantmentresistance.EnchantmentResistance.VIET_CONG_EFFECT));
            }
            if (!leafInvisible) {
                throw new AssertionError("越共：树叶下潜行 1 秒后应隐身");
            }
            // 站起：宽限结束后消失（轮询，最多 40 tick）
            server.runOnServer(minecraft -> connection.getServerPlayer().setShiftKeyDown(false));
            boolean leafCleared = false;
            for (int i = 0; i < 20 && !leafCleared; i++) {
                context.waitTicks(2);
                leafCleared = server.computeOnServer(minecraft ->
                        !connection.getServerPlayer().hasEffect(
                                com.example.enchantmentresistance.EnchantmentResistance.VIET_CONG_EFFECT));
            }
            if (!leafCleared) {
                throw new AssertionError("越共：宽限耗尽后应结束隐身");
            }
            // 宽限结束后重新潜行：重新蓄力，最多 60 tick 内应隐身
            server.runOnServer(minecraft -> connection.getServerPlayer().setShiftKeyDown(true));
            boolean recharged = false;
            for (int i = 0; i < 30 && !recharged; i++) {
                context.waitTicks(2);
                recharged = server.computeOnServer(minecraft ->
                        connection.getServerPlayer().hasEffect(
                                com.example.enchantmentresistance.EnchantmentResistance.VIET_CONG_EFFECT));
            }
            if (!recharged) {
                throw new AssertionError("越共：重新蓄力后应隐身");
            }
            server.runOnServer(minecraft -> connection.getServerPlayer().setShiftKeyDown(false));

            // 雪行：附魔靴能走细雪，普通靴不行
            boolean snowWalk = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                var lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var holder = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("enchantment_resistance", "snow_walker")));
                var boots = new ItemStack(Items.IRON_BOOTS);
                var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                mutable.set(holder, 1);
                boots.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        mutable.toImmutable());
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots);
                boolean withEnchant = net.minecraft.world.level.block.PowderSnowBlock
                        .canEntityWalkOnPowderSnow(player);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,
                        new ItemStack(Items.IRON_BOOTS));
                boolean withoutEnchant = net.minecraft.world.level.block.PowderSnowBlock
                        .canEntityWalkOnPowderSnow(player);
                return withEnchant && !withoutEnchant;
            });
            if (!snowWalk) {
                throw new AssertionError("雪行：附魔靴应能走细雪，普通靴不该能");
            }

            // 深海驾驭者：同件上的深海探索者被剥掉，驾驭者保留
            boolean deepSeaStrip = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                var lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var rider = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("enchantment_resistance",
                                "deep_sea_strider")));
                var strider = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft",
                                "depth_strider")));
                var boots = new ItemStack(Items.DIAMOND_BOOTS);
                var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                mutable.set(rider, 3);
                mutable.set(strider, 3);
                boots.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        mutable.toImmutable());
                com.example.enchantmentresistance.enchant.DeepSeaStrider.stripDepthStrider(boots);
                var after = boots.getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                boolean onlyRider = after.getLevel(rider) == 3 && after.getLevel(strider) == 0;
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots);
                return onlyRider;
            });
            if (!deepSeaStrip) {
                throw new AssertionError("深海驾驭者：应剥掉同件上的深海探索者且保留驾驭者");
            }
            context.waitTicks(10);
            boolean deepSeaAttribute = server.computeOnServer(minecraft ->
                    connection.getServerPlayer().getAttributeValue(
                            net.minecraft.world.entity.ai.attributes.Attributes
                                    .WATER_MOVEMENT_EFFICIENCY) >= 0.9D);
            if (!deepSeaAttribute) {
                throw new AssertionError("深海驾驭者：应提供同级深海探索者的水属性");
            }

            // 铁砧：三种组合 + 费用记录
            boolean anvilOk = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                var lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var rider = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("enchantment_resistance",
                                "deep_sea_strider")));
                var strider = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft",
                                "depth_strider")));
                var menu = new net.minecraft.world.inventory.AnvilMenu(0, player.getInventory(),
                        net.minecraft.world.inventory.ContainerLevelAccess.NULL);
                // a: 探索者 III 靴 + 驾驭者 I 书
                var aBoots = new ItemStack(Items.DIAMOND_BOOTS);
                var aMutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                aMutable.set(strider, 3);
                aBoots.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        aMutable.toImmutable());
                var aBook = new ItemStack(Items.ENCHANTED_BOOK);
                var aBookMutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                aBookMutable.set(rider, 1);
                aBook.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                        aBookMutable.toImmutable());
                menu.getSlot(0).set(aBoots);
                menu.getSlot(1).set(aBook);
                menu.createResult();
                var aResult = menu.getSlot(2).getItem();
                int aCost = menu.getCost();

                // b: 驾驭者 III 靴 + 探索者 I 书
                var bBoots = new ItemStack(Items.DIAMOND_BOOTS);
                var bMutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                bMutable.set(rider, 3);
                bBoots.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        bMutable.toImmutable());
                var bBook = new ItemStack(Items.ENCHANTED_BOOK);
                var bBookMutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                bBookMutable.set(strider, 1);
                bBook.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                        bBookMutable.toImmutable());
                menu.getSlot(0).set(bBoots);
                menu.getSlot(1).set(bBook);
                menu.createResult();
                var bResult = menu.getSlot(2).getItem();
                int bCost = menu.getCost();

                // c: 驾驭者 III + 驾驭者 I
                var cBoots = new ItemStack(Items.DIAMOND_BOOTS);
                var cMutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                cMutable.set(rider, 3);
                cBoots.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        cMutable.toImmutable());
                var cBook = new ItemStack(Items.ENCHANTED_BOOK);
                var cBookMutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                cBookMutable.set(rider, 1);
                cBook.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                        cBookMutable.toImmutable());
                menu.getSlot(0).set(cBoots);
                menu.getSlot(1).set(cBook);
                menu.createResult();
                var cResult = menu.getSlot(2).getItem();
                int cCost = menu.getCost();

                boolean aOk = aResult.getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(rider) == 1
                        && aResult.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(strider) == 0;
                // b：探索者书不能覆盖驾驭者 → 结果只保留驾驭者 III，费用按最终结果算
                boolean bOk = bResult.getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(rider) == 3
                        && bResult.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(strider) == 0
                        && bCost == 0;
                boolean cOk = cResult.getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(rider) == 3;
                com.example.enchantmentresistance.EnchantmentResistance.LOGGER.info("anvil: a={} b={} c={} costs a={} b={} c={}", aOk, bOk, cOk,
                        aCost, bCost, cCost);
                return aOk && bOk && cOk;
            });
            if (!anvilOk) {
                throw new AssertionError("铁砧：三种深海驾驭者组合的结果不符合预期");
            }

            // 突破许可：铁砧能把等级推过 V；没有许可就被原版上限挡住
            boolean limitBreakAnvil = server.computeOnServer(minecraft -> {
                ServerPlayer player = connection.getServerPlayer();
                var lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var sharpness = lookup.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "sharpness")));
                java.util.Map<String, Integer> permission = java.util.Map.of("minecraft:sharpness", 7);

                ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                var swordEnchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                swordEnchants.set(sharpness, 5);
                sword.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, swordEnchants.toImmutable());
                sword.set(com.example.enchantmentresistance.enchant.ModComponents.LIMIT_BREAK,
                        new com.example.enchantmentresistance.enchant.LimitBreak(permission));

                ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
                var bookEnchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                bookEnchants.set(sharpness, 5);
                book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, bookEnchants.toImmutable());

                var menu = new net.minecraft.world.inventory.AnvilMenu(0, player.getInventory(),
                        net.minecraft.world.inventory.ContainerLevelAccess.NULL);
                menu.getSlot(0).set(sword);
                menu.getSlot(1).set(book);
                menu.createResult();
                ItemStack result = menu.getSlot(2).getItem();
                int level = result.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(sharpness);
                int keptCap = com.example.enchantmentresistance.enchant.LimitBreaks.of(result)
                        .getOrDefault("minecraft:sharpness", 0);
                boolean transcendence = result.getOrDefault(
                                com.example.enchantmentresistance.enchant.ModComponents.TRANSCENDENCE,
                                com.example.enchantmentresistance.item.Transcendence.EMPTY)
                        .enchantments().contains("minecraft:sharpness");

                ItemStack plain = new ItemStack(Items.DIAMOND_SWORD);
                var plainEnchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                plainEnchants.set(sharpness, 5);
                plain.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, plainEnchants.toImmutable());
                var plainMenu = new net.minecraft.world.inventory.AnvilMenu(1, player.getInventory(),
                        net.minecraft.world.inventory.ContainerLevelAccess.NULL);
                plainMenu.getSlot(0).set(plain);
                plainMenu.getSlot(1).set(book.copy());
                plainMenu.createResult();
                int plainLevel = plainMenu.getSlot(2).getItem().getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(sharpness);

                // 仪式出的 VII 突破书：可以把自己的上限传给普通剑
                ItemStack ritualBook = new ItemStack(Items.ENCHANTED_BOOK);
                var ritualEnchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                ritualEnchants.set(sharpness, 7);
                ritualBook.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                        ritualEnchants.toImmutable());
                ritualBook.set(com.example.enchantmentresistance.enchant.ModComponents.RITUAL_BREAK, true);

                ItemStack plain2 = new ItemStack(Items.DIAMOND_SWORD);
                var plain2Enchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                plain2Enchants.set(sharpness, 5);
                plain2.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, plain2Enchants.toImmutable());
                var ritualMenu = new net.minecraft.world.inventory.AnvilMenu(2, player.getInventory(),
                        net.minecraft.world.inventory.ContainerLevelAccess.NULL);
                ritualMenu.getSlot(0).set(plain2);
                ritualMenu.getSlot(1).set(ritualBook);
                ritualMenu.createResult();
                ItemStack ritualResult = ritualMenu.getSlot(2).getItem();
                int ritualLevel = ritualResult.getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(sharpness);
                int ritualCap = com.example.enchantmentresistance.enchant.LimitBreaks.of(ritualResult)
                        .getOrDefault("minecraft:sharpness", 0);

                // 没有仪式标记的 VII 书（比如附魔台做的书）不能把上限传出去
                ItemStack fakeBook = ritualBook.copy();
                fakeBook.remove(com.example.enchantmentresistance.enchant.ModComponents.RITUAL_BREAK);
                ItemStack plain3 = new ItemStack(Items.DIAMOND_SWORD);
                var plain3Enchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                plain3Enchants.set(sharpness, 5);
                plain3.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, plain3Enchants.toImmutable());
                var fakeMenu = new net.minecraft.world.inventory.AnvilMenu(3, player.getInventory(),
                        net.minecraft.world.inventory.ContainerLevelAccess.NULL);
                fakeMenu.getSlot(0).set(plain3);
                fakeMenu.getSlot(1).set(fakeBook);
                fakeMenu.createResult();
                ItemStack fakeResult = fakeMenu.getSlot(2).getItem();
                int fakeLevel = fakeResult.getOrDefault(
                        net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(sharpness);
                int fakeCap = com.example.enchantmentresistance.enchant.LimitBreaks.of(fakeResult)
                        .getOrDefault("minecraft:sharpness", 0);

                com.example.enchantmentresistance.EnchantmentResistance.LOGGER.info(
                        "limit break anvil: level={} cap={} transcendence={} plainLevel={} ritual={}/{} fake={}/{}",
                        level, keptCap, transcendence, plainLevel, ritualLevel, ritualCap, fakeLevel, fakeCap);
                return level == 6 && keptCap == 7 && transcendence && plainLevel == 5
                        && ritualLevel == 7 && ritualCap == 7 && fakeLevel == 5 && fakeCap == 0;
            });
            if (!limitBreakAnvil) {
                throw new AssertionError("突破许可没有让铁砧推过 V，或仪式书的继承/普通书的封堵不对");
            }
        }
    }

    /** 直接把一份方案写进世界级管理器，替代「把方案挂在装备组件上」的旧做法。 */
    private static void putPlan(ServerPlayer player, ItemStack gear, EnchantPlan plan) {
        EnchantPlans plans = EnchantPlans.get(player.level());
        if (plans == null) {
            throw new AssertionError("附魔方案管理器不存在");
        }
        KnowledgeContext context = player.containerMenu instanceof EnchantTableMenu menu
                ? KnowledgeContext.of(menu.getSlot(0).getItem(), menu.getSlot(1).getItem())
                : KnowledgeContext.of();
        plans.put(player.getUUID(), PlanService.planKey(gear, context), plan);
    }

    /** 按 GUI 坐标点一下（自动换算成窗口坐标）。 */
    private static void clickGui(ClientGameTestContext context, double guiX, double guiY) {
        hoverGui(context, guiX, guiY);
        context.getInput().pressMouse(0);
        context.getInput().releaseMouse(0);
    }

    /** 把光标挪到 GUI 坐标上，不点击。 */
    private static void hoverGui(ClientGameTestContext context, double guiX, double guiY) {
        double[] windowPoint = context.computeOnClient(client -> {
            var window = client.getWindow();
            int scale = window.getGuiScale();
            int left = (window.getGuiScaledWidth() - GUI_WIDTH) / 2;
            int top = (window.getGuiScaledHeight() - GUI_HEIGHT) / 2;
            return new double[]{(left + guiX) * scale, (top + guiY) * scale};
        });
        // 指针只能在 gametest 线程动，不能在 client 线程
        context.getInput().setCursorPos(windowPoint[0], windowPoint[1]);
        context.waitTick();
    }
}

