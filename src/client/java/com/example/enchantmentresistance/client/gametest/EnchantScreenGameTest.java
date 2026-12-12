package com.example.enchantmentresistance.client.gametest;

import com.example.enchantmentresistance.client.screen.EnchantTableScreen;
import com.example.enchantmentresistance.enchant.EnchantPlan;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.menu.EnchantTableMenu;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * 附魔台界面的目检。
 *
 * <p>不靠手点：造一个带方案的合成菜单，直接开界面、截两张图（第一层/第二层）。
 * 只在 {@code -Dfabric.client.gametest} 下跑。
 */
public class EnchantScreenGameTest implements FabricClientGameTest {

    private static final List<EnchantPlan.Candidate> CANDIDATES = List.of(
            new EnchantPlan.Candidate("minecraft:efficiency", "minecraft:unbreaking", 9),
            new EnchantPlan.Candidate("minecraft:fortune", "minecraft:sharpness", 9),
            new EnchantPlan.Candidate("minecraft:protection", "minecraft:thorns", 8)
    );

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(20);
            // 默认的测试窗口太矮，176×166 的界面会被切掉下半截；拉到能放下整块面板
            context.getInput().resizeWindow(1280, 720);
            context.waitTicks(5);

            // 第一层：三个候选方案，只显示两种附魔
            context.setScreen(() -> buildScreen(new EnchantPlan(CANDIDATES, -1, List.of())));
            context.waitTicks(10);
            context.takeScreenshot("enchant-layer1");

            // 第二层：三个选项，带阶级和等级
            context.setScreen(() -> buildScreen(new EnchantPlan(CANDIDATES, 0, List.of(
                    new EnchantPlan.Option(2, 7, List.of(
                            new EnchantPlan.Entry("minecraft:efficiency", 4),
                            new EnchantPlan.Entry("minecraft:unbreaking", 2))),
                    new EnchantPlan.Option(1, 3, List.of(
                            new EnchantPlan.Entry("minecraft:sharpness", 3))),
                    new EnchantPlan.Option(3, 9, List.of(
                            new EnchantPlan.Entry("minecraft:protection", 4)))
            ))));
            context.waitTicks(10);
            context.takeScreenshot("enchant-layer2");

            // 没有书架时，即使有方案也不显示
            boolean noShelfHidden = context.computeOnClient(client -> {
                EnchantTableMenu noShelf = new EnchantTableMenu(0, client.player.getInventory());
                noShelf.setClientPlan(new EnchantPlan(CANDIDATES, -1, List.of()));
                return noShelf.plan() == null;
            });
            if (!noShelfHidden) {
                throw new AssertionError("没书架时不应显示方案");
            }
        }
    }

    /** 造一个带方案的合成菜单，书目和书架数只是为了让界面走有方案的分支。 */
    private static EnchantTableScreen buildScreen(EnchantPlan plan) {
        Minecraft client = Minecraft.getInstance();
        EnchantTableMenu menu = new EnchantTableMenu(0, client.player.getInventory());
        menu.setData(EnchantTableMenu.DATA_BOOKSHELVES, 8);
        // 客机菜单的方案来自服务端同步包；这里直接喂给它，等价于收到包之后的状态
        menu.setClientPlan(plan);
        menu.container().setItem(2, new ItemStack(Items.DIAMOND_SWORD));

        // 书放通用槽，让书槽空着——方便看槽底的轮廓图
        menu.container().setItem(1, new ItemStack(KnowledgeBooks.get("badlands")));

        return new EnchantTableScreen(menu, client.player.getInventory(), Component.literal("附魔"));
    }
}
