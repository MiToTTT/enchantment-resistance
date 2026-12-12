package com.example.enchantmentresistance.client.screen;

import com.example.enchantmentresistance.EnchantmentResistance;
import com.example.enchantmentresistance.enchant.EnchantPlan;
import com.example.enchantmentresistance.enchant.PlanGenerator;
import com.example.enchantmentresistance.enchant.PlanService;
import com.example.enchantmentresistance.item.BookColors;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.menu.EnchantTableMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * 附魔台界面。
 *
 * <p>整套界面不画底图：世界先被原版压暗，上半部分直接透出世界，只有槽位、
 * 书影、青金石和右侧三行浮在上面。下半部分的玩家背包直接用原版
 * {@code enchanting_table.png} 里 y=83–166 那一段，所以背包外观跟着资源包走。
 *
 * <p>右侧三行分两层：第一层每行是一格长条，写一到两条附魔种类；点一行选方案后
 * 进入第二层，每行切成左长右短两格，长格升级、短格确认。
 *
 * <p>贴图调用用 {@code blit(pipeline, id, x, y, u, v, w, h, texW, texH)}：
 * u/v 是像素坐标，x/y 是左上角，w/h 是目标大小。
 */
public class EnchantTableScreen extends AbstractContainerScreen<EnchantTableMenu> {

    /** 玩家背包面板统一用物品栏贴图（顶边框 + 左右下边框都在里面）。 */
    private static final Identifier INVENTORY_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
    /** 书槽的底图：原版书的 1px 轮廓，和青金石槽底同一风格。 */
    private static final Identifier BOOK_BACKDROP = EnchantmentResistance.id("textures/gui/book_shadow.png");
    /** 青金石槽的底图：原版那张青金石轮廓的槽位底图，不是物品实体。 */
    private static final Identifier LAPIS_BACKDROP =
            Identifier.withDefaultNamespace("container/slot/lapis_lazuli");
    private static final Identifier SLOT_SPRITE =
            Identifier.withDefaultNamespace("container/slot");

    private static final int BOOK_SLOT_INDEX = 0;
    private static final int LAPIS_SLOT_INDEX = 3;

    /** 玩家背包那一段在原版贴图里的起点与高度。 */
    private static final int INVENTORY_TOP = 83;
    private static final int INVENTORY_HEIGHT = EnchantTableMenu.MENU_HEIGHT - INVENTORY_TOP;

    /** 右侧三行：工作台上的位置，115×19。 */
    private static final int ROW_X = 56;
    private static final int ROW_WIDTH = 115;
    private static final int ROW_HEIGHT = 19;
    private static final int[] ROW_Y = {21, 40, 59};
    /** 第二层：长格到 151，短格 152–171。 */
    private static final int LONG_WIDTH = 96;
    private static final int SHORT_X = ROW_X + LONG_WIDTH;

    private static final int ROW_BG = 0xC0141418;
    private static final int ROW_BG_DIM = 0x90000000;
    private static final int ROW_BORDER = 0xFF3A3A42;
    private static final int ROW_HOVER = 0x22FFFFFF;

    private static final int TEXT = 0xFFE6E6EA;
    private static final int TEXT_MUTED = 0xFF9A9AA4;
    private static final int CHECK_OK = 0xFF63C168;
    private static final int CHECK_NO = 0xFF55555C;

    public EnchantTableScreen(EnchantTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, EnchantTableMenu.MENU_WIDTH, EnchantTableMenu.MENU_HEIGHT);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
        // 原版这一步负责把世界压暗，不能省
        super.extractBackground(extractor, mouseX, mouseY, partialTick);

        int x = this.leftPos;
        int y = this.topPos;

        // 玩家背包：拼接出的完整面板——顶部边框 3px + 3px 灰底，再接原版的 y=83 段
        extractor.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_TEXTURE,
                x, y + INVENTORY_TOP, 0.0F, 0.0F, 176, 6, 256, 256);
        extractor.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_TEXTURE,
                x, y + INVENTORY_TOP + 6,
                0.0F, INVENTORY_TOP,
                EnchantTableMenu.MENU_WIDTH, INVENTORY_HEIGHT - 6,
                256, 256);

        // 槽框：只画当前页生效的槽
        for (int i = 0; i < EnchantTableMenu.CONTAINER_SIZE; i++) {
            Slot slot = this.menu.getSlot(i);
            if (!slot.isActive()) {
                continue;
            }
            extractor.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE,
                    x + slot.x - 1, y + slot.y - 1, 18, 18);
        }

        if (this.menu.craftMode()) {
            // 制书页：输入槽垫书形底，加箭头和进度条
            Slot input = this.menu.getSlot(EnchantTableMenu.CRAFT_INPUT);
            extractor.blit(RenderPipelines.GUI_TEXTURED, BOOK_BACKDROP,
                    x + input.x, y + input.y,
                    0.0F, 0.0F,
                    16, 16,
                    16, 16);
            // 输出槽也垫书形底：注入时这里放要强化的智识之书
            Slot output = this.menu.getSlot(EnchantTableMenu.CRAFT_OUTPUT);
            extractor.blit(RenderPipelines.GUI_TEXTURED, BOOK_BACKDROP,
                    x + output.x, y + output.y,
                    0.0F, 0.0F,
                    16, 16,
                    16, 16);
            drawCraft(extractor, x, y);
        } else {
            // 书槽：原版书的轮廓底图
            Slot book = this.menu.getSlot(BOOK_SLOT_INDEX);
            extractor.blit(RenderPipelines.GUI_TEXTURED, BOOK_BACKDROP,
                    x + book.x, y + book.y,
                    0.0F, 0.0F,
                    16, 16,
                    16, 16);

            // 青金石槽：原版那张青金石轮廓的槽位底图（和锻造台材料格一个路子）
            Slot lapis = this.menu.getSlot(LAPIS_SLOT_INDEX);
            extractor.blitSprite(RenderPipelines.GUI_TEXTURED, LAPIS_BACKDROP,
                    x + lapis.x, y + lapis.y, 16, 16);

            drawRows(extractor, x, y, mouseX, mouseY);
        }
        drawModeButton(extractor, x, y, mouseX, mouseY);
    }

    /** 制书页：箭头 + 进度条。 */
    private void drawCraft(GuiGraphicsExtractor extractor, int x, int y) {
        int ax = x + 78;
        int ay = y + 27;
        boolean ok = this.menu.hasProduct();
        int color = ok ? 0xFF9A9AA4 : 0xFF6B4A4A;
        // 箭杆
        extractor.fill(ax, ay + 3, ax + 12, ay + 5, color);
        // 箭头：4 层三角，尖端 1 像素
        for (int i = 0; i < 4; i++) {
            int half = 3 - i;
            extractor.fill(ax + 12 + i, ay + 4 - half, ax + 13 + i, ay + 5 + half, color);
        }
        if (!ok) {
            int cx = ax + 3;
            int cy = ay - 1;
            for (int i = 0; i < 8; i++) {
                extractor.fill(cx + i, cy + i, cx + i + 2, cy + i + 2, 0xFFB03030);
                extractor.fill(cx + 7 - i, cy + i, cx + 9 - i, cy + i + 2, 0xFFB03030);
            }
        }

        int px = x + 44;
        int py = y + 57;
        int pw = 87;
        extractor.fill(px, py, px + pw, py + 8, 0xFF141418);
        int filled = this.menu.craftProgress() * pw / 1000;
        if (filled > 0) {
            // 注入模式没有群系产物，用金色；普通制书用群系色
            int barColor = this.menu.productIndex() >= 0
                    ? BookColors.argbAt(this.menu.productIndex())
                    : 0xFFFFAA00;
            extractor.fill(px, py, px + filled, py + 8, barColor);
        }

        // 场地错误率：>24 时好词条（+1 / 突破）不再判定
        int rate = this.menu.errorRate();
        boolean bad = rate > 24;
        extractor.text(this.font,
                Component.translatable("gui.enchantment_resistance.enchant.error_rate", rate),
                x + 12, y + 68, bad ? 0xFFB03030 : 0xFF9A9AA4, false);
    }

    /** 右上角的「制书 / 附魔」切换按钮。 */
    private void drawModeButton(GuiGraphicsExtractor extractor, int x, int y, int mouseX, int mouseY) {
        int bx = x + 141;
        int by = y;
        int bw = 35;
        int bh = 16;
        boolean hovered = inside(mouseX, mouseY, bx, by, bx + bw, by + bh);
        extractor.fill(bx, by, bx + bw, by + bh, hovered ? 0xD0303038 : 0xC01A1A20);
        extractor.fill(bx, by, bx + bw, by + 1, ROW_BORDER);
        extractor.fill(bx, by + bh - 1, bx + bw, by + bh, ROW_BORDER);
        extractor.fill(bx, by, bx + 1, by + bh, ROW_BORDER);
        extractor.fill(bx + bw - 1, by, bx + bw, by + bh, ROW_BORDER);
        extractor.centeredText(this.font,
                Component.translatable(this.menu.craftMode() ? "gui.enchantment_resistance.enchant.mode_enchant" : "gui.enchantment_resistance.enchant.mode_book"),
                bx + bw / 2, by + 4, TEXT);
    }

    /** 右侧三行：有方案就画方案，没方案就画空面板。 */
    /** 缺知识只看附魔台和书架：一台书架都没有才提示（有没有书不影响）。 */
    private boolean enchantmentResistance$noKnowledge() {
        return this.menu.bookshelfCount() == 0;
    }

    private void drawRows(GuiGraphicsExtractor extractor, int x, int y, int mouseX, int mouseY) {
        EnchantPlan plan = this.menu.plan();
        boolean noKnowledge = this.enchantmentResistance$noKnowledge();

        for (int i = 0; i < ROW_Y.length; i++) {
            int top = y + ROW_Y[i];
            boolean hovered = inside(mouseX, mouseY, x + ROW_X, top, x + ROW_X + ROW_WIDTH, top + ROW_HEIGHT);

            if (plan == null) {
                cell(extractor, x + ROW_X, top, ROW_WIDTH, ROW_HEIGHT, noKnowledge, false);
                continue;
            }

            if (!plan.hasChosen()) {
                if (i >= plan.candidates().size()) {
                    cell(extractor, x + ROW_X, top, ROW_WIDTH, ROW_HEIGHT, noKnowledge, false);
                    continue;
                }
                cell(extractor, x + ROW_X, top, ROW_WIDTH, ROW_HEIGHT, false, hovered);
                EnchantPlan.Candidate candidate = plan.candidates().get(i);
                String label = candidate.second().isEmpty()
                        ? name(candidate.first())
                        : name(candidate.first()) + " · " + name(candidate.second());
                extractor.text(this.font, Component.literal(label),
                        x + ROW_X + 4, top + 6, TEXT, false);
            } else {
                if (i >= plan.options().size()) {
                    cell(extractor, x + ROW_X, top, ROW_WIDTH, ROW_HEIGHT, noKnowledge, false);
                    continue;
                }
                EnchantPlan.Option option = plan.options().get(i);
                boolean longHovered = inside(mouseX, mouseY,
                        x + ROW_X, top, x + SHORT_X, top + ROW_HEIGHT);
                boolean shortHovered = inside(mouseX, mouseY,
                        x + SHORT_X, top, x + ROW_X + ROW_WIDTH, top + ROW_HEIGHT);

                cell(extractor, x + ROW_X, top, LONG_WIDTH, ROW_HEIGHT, false, longHovered);
                cell(extractor, x + SHORT_X, top, ROW_WIDTH - LONG_WIDTH, ROW_HEIGHT, false, shortHovered);

                String first = topEntry(option);
                extractor.text(this.font, Component.literal(first),
                        x + ROW_X + 4, top + 1, TEXT, false);

                String second = tierLine(option);
                extractor.text(this.font, Component.literal(second),
                        x + ROW_X + 4, top + 10, TEXT_MUTED, false);

                boolean affordable = canAfford(option);
                drawCheck(extractor, x + SHORT_X + 2, top + 2, affordable ? CHECK_OK : CHECK_NO);
            }
        }
    }

    /** 一格：底 + 边框 + 悬停提亮。 */
    private void cell(GuiGraphicsExtractor extractor, int left, int top, int width, int height,
                      boolean dimmed, boolean hovered) {
        int right = left + width;
        int bottom = top + height;
        extractor.fill(left, top, right, bottom, ROW_BG);
        extractor.fill(left, top, right, top + 1, ROW_BORDER);
        extractor.fill(left, bottom - 1, right, bottom, ROW_BORDER);
        extractor.fill(left, top, left + 1, bottom, ROW_BORDER);
        extractor.fill(right - 1, top, right, bottom, ROW_BORDER);
        if (dimmed) {
            extractor.fill(left + 1, top + 1, right - 1, bottom - 1, ROW_BG_DIM);
        } else if (hovered) {
            extractor.fill(left + 1, top + 1, right - 1, bottom - 1, ROW_HOVER);
        }
    }

    /** 勾：怕字体里没有 ✔ 这个字，用方块手画一个。 */
    private void drawCheck(GuiGraphicsExtractor extractor, int x, int y, int color) {
        int[][] points = {
                {4, 8}, {5, 9}, {6, 10}, {7, 11},
                {8, 10}, {9, 9}, {10, 8}, {11, 7}, {12, 6}, {13, 5}
        };
        for (int[] point : points) {
            extractor.fill(x + point[0], y + point[1],
                    x + point[0] + 2, y + point[1] + 2, color);
        }
    }

    /** 第二层第一行：工作台规定只显示等级最高的那一条，其余的在背后。 */
    private String topEntry(EnchantPlan.Option option) {
        EnchantPlan.Entry best = null;
        for (EnchantPlan.Entry entry : option.entries()) {
            if (best == null || entry.level() > best.level()) {
                best = entry;
            }
        }
        return best == null ? "" : fullName(best);
    }

    /** 第二层第二行：当前阶级 + 下一动作的花费。 */
    private String tierLine(EnchantPlan.Option option) {
        int tier = option.tier();
        if (tier < 3 && tier + 1 > this.menu.knowledgeTier()) {
            return Component.translatable("gui.enchantment_resistance.enchant.shelves_required", tier == 1 ? 5 : 10).getString();
        }
        if (tier >= 3) {
            return Component.translatable("gui.enchantment_resistance.enchant.tier_full").getString();
        }
        int cost = tier == 1 ? PlanService.UPGRADE_I_TO_II : PlanService.UPGRADE_II_TO_III;
        String next = tier == 1 ? "I→II" : "II→III";
        return next + Component.translatable("gui.enchantment_resistance.enchant.tier_required", cost).getString();
    }

    private boolean canAfford(EnchantPlan.Option option) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return false;
        }
        if (this.minecraft.player.hasInfiniteMaterials()) {
            return true;
        }
        // 短格是确认，费用固定是 CONFIRM（与升阶费用无关）
        int cost = PlanService.CONFIRM;
        return this.minecraft.player.experienceLevel >= cost;
    }

    private String fullName(EnchantPlan.Entry entry) {
        Holder<Enchantment> holder = PlanGenerator.find(lookup(), entry.enchantment());
        if (holder == null) {
            return entry.enchantment();
        }
        return Enchantment.getFullname(holder, entry.level()).getString();
    }

    private String name(String id) {
        Holder<Enchantment> holder = PlanGenerator.find(lookup(), id);
        return holder == null ? id : holder.value().description().getString();
    }

    private HolderLookup.RegistryLookup<Enchantment> lookup() {
        return this.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
    }

    private static boolean inside(int mouseX, int mouseY, int left, int top, int right, int bottom) {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        com.example.enchantmentresistance.EnchantmentResistance.LOGGER.info(
                "EnchantTableScreen.mouseClicked button={} gameMode={} x={} y={} left={} top={}",
                event.button(), this.minecraft != null && this.minecraft.gameMode != null,
                event.x(), event.y(), this.leftPos, this.topPos);
        // 26.3 起鼠标键码改用 InputConstants：左键 = 1（不再是 GLFW 的 0）
        if (event.button() == 1 && this.minecraft != null && this.minecraft.gameMode != null) {
            double mouseX = event.x();
            double mouseY = event.y();
            // 右上角的制书/附魔切换
            if (inside((int) mouseX, (int) mouseY,
                    this.leftPos + 141, this.topPos,
                    this.leftPos + 176, this.topPos + 16)) {
                com.example.enchantmentresistance.EnchantmentResistance.LOGGER.info(
                        "enchant-table client clicked mode button, containerId={}", this.menu.containerId);
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId,
                        EnchantTableMenu.BUTTON_TOGGLE_CRAFT);
                return true;
            }
            if (this.menu.craftMode()) {
                return super.mouseClicked(event, doubleClick);
            }
            EnchantPlan plan = this.menu.plan();
            if (plan != null) {
                for (int i = 0; i < ROW_Y.length; i++) {
                    int top = this.topPos + ROW_Y[i];
                    if (inside((int) mouseX, (int) mouseY,
                            this.leftPos + ROW_X, top,
                            this.leftPos + ROW_X + ROW_WIDTH, top + ROW_HEIGHT)) {
                        int id;
                        if (!plan.hasChosen()) {
                            id = i;
                        } else if (mouseX >= this.leftPos + SHORT_X) {
                            id = 20 + i;
                        } else {
                            id = 10 + i;
                        }
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
                        playClick(id);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** 只有升阶和确认有声音：确认是原版附魔台的音效。 */
    private void playClick(int id) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        if (id >= 20 && id <= 22) {
            this.minecraft.player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
        } else if (id >= 10 && id <= 12) {
            this.minecraft.player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.7F, 1.3F);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor extractor, int mouseX, int mouseY) {
        boolean overModeButton = inside(mouseX, mouseY,
                this.leftPos + 141, this.topPos, this.leftPos + 176, this.topPos + 16);
        if (this.menu.craftMode()) {
            // 制书页不写标题；悬停切换按钮时给一句回附魔页
            if (overModeButton) {
                extractor.text(this.font, Component.translatable("gui.enchantment_resistance.enchant.back_to_enchant"), 8, 6, TEXT_MUTED, false);
            }
            return;
        }
        if (overModeButton) {
            // 悬停提示占标题的位置，避免盖到右上角的「制书」按钮
            String hint = this.font.plainSubstrByWidth(
                    Component.translatable("gui.enchantment_resistance.enchant.make_book_hint").getString(), 124);
            extractor.text(this.font, Component.literal(hint), 8, 6, TEXT_MUTED, false);
        } else {
            extractor.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TEXT, false);
        }

        if (this.menu.plan() == null && this.enchantmentResistance$noKnowledge()) {
            // extractLabels 的坐标系已经平移到 GUI 左上角，所以这里用相对坐标
            int midY = ROW_Y[1] + (ROW_HEIGHT - this.font.lineHeight) / 2;
            extractor.centeredText(this.font,
                    Component.translatable("gui.enchantment_resistance.enchant.no_knowledge"),
                    ROW_X + ROW_WIDTH / 2, midY, 0xFFFFFFFF);
        }
    }
}
