package com.example.enchantmentresistance.client.screen;

import com.example.enchantmentresistance.client.BoardMemory;
import com.example.enchantmentresistance.client.BoardStateClient;
import com.example.enchantmentresistance.menu.BoardMenu;
import com.example.enchantmentresistance.net.AcceptCommissionPayload;
import com.example.enchantmentresistance.net.BoardQueryPayload;
import com.example.enchantmentresistance.net.BoardStatePayload;
import com.example.enchantmentresistance.net.RegisterLibraryPayload;
import com.example.enchantmentresistance.ritual.CommissionBoard;
import com.example.enchantmentresistance.ritual.LibraryScale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * 委托板（图书馆主界面），按设计工作台「讲台-委托板」的 274 宽羊皮纸版式。
 *
 * <p>底部 9 格是讲台自己的物品栏（{@link BoardMenu}），提交祭品、取成品都在这。
 * 右侧贴着「仪式记录」面板；数据靠服务端推来的 {@link BoardStatePayload}。
 */
public class LibraryBoardScreen extends AbstractContainerScreen<BoardMenu> {

    private static final int BOARD_W = 274;
    private static final int BOARD_H = 196;
    private static final int RECORD_W = 120;
    private static final int RECORD_H = 160;
    private static final int TOTAL_W = BOARD_W + RECORD_W;
    private static final int SCREEN_H = 290;
    private static final int ROW_Y = 80;
    private static final int ROW_STEP = 22;

    private static final int PARCHMENT = 0xFFE3D3AE;
    private static final int RECORD_PARCHMENT = 0xFFD9C7A0;
    private static final int BORDER = 0xFF8C5A2B;
    private static final int INK = 0xFF3B2A18;
    private static final int MUTED = 0xFF7A6444;
    private static final int ACCENT = 0xFF8C5A2B;
    private static final int GOOD = 0xFF3A6B3E;
    private static final int BAD = 0xFF9B2B2B;
    private static final Identifier SLOT_SPRITE =
            Identifier.withDefaultNamespace("container/slot");
    private static final Identifier INVENTORY_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final Identifier VANILLA_TABLE_GUI =
            Identifier.withDefaultNamespace("textures/gui/container/enchanting_table.png");

    private String signature = "";
    private boolean recordsCollapsed = true;
    private int queryTicks;

    public LibraryBoardScreen(BoardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, BOARD_W, SCREEN_H);
    }

    private int boardLeft() {
        return this.leftPos;
    }

    private int panelTop() {
        return this.topPos;
    }

    private int recordLeft() {
        return boardLeft() + BOARD_W;
    }

    private BlockPos enchantmentResistance$pos() {
        return BoardMemory.lastPos();
    }

    private BoardStatePayload state() {
        return BoardStateClient.get(enchantmentResistance$pos());
    }

    @Override
    protected void init() {
        super.init();
        int left = boardLeft();
        int top = panelTop();
        addRenderableWidget(Button.builder(boardComponent("gui.enchantment_resistance.common.close"), button -> this.onClose())
                .bounds(left + 204, top + 176, 58, 14)
                .build());
        if (this.recordsCollapsed) {
            addRenderableWidget(Button.builder(Component.literal("›"),
                            button -> {
                                this.recordsCollapsed = false;
                                rebuildWidgets();
                            })
                    .bounds(recordLeft() + 6, top + 58, 12, 12)
                    .build());
        } else {
            addRenderableWidget(Button.builder(Component.literal("›"),
                            button -> {
                                this.recordsCollapsed = true;
                                rebuildWidgets();
                            })
                    .bounds(recordLeft() + 94, top + 8, 14, 14)
                    .build());
        }

        BoardStatePayload state = state();
        if (state == null) {
            enchantmentResistance$query();
            return;
        }
        if (!state.registered()) {
            addRenderableWidget(Button.builder(boardComponent("gui.enchantment_resistance.board.register"),
                            button -> enchantmentResistance$register())
                    .bounds(left + 12, top + 152, 80, 14)
                    .build());
            addRenderableWidget(Button.builder(boardComponent("gui.enchantment_resistance.board.return_lectern"),
                            button -> enchantmentResistance$returnToLectern())
                    .bounds(left + 100, top + 152, 80, 14)
                    .build());
        }
        for (int i = 0; i < 5; i++) {
            String[] record = recordParts(state, i);
            if (record == null) {
                continue;
            }
            int redo = record.length > 2 ? parseInt(record[2]) : 0;
            int status = record.length >= 5 ? parseInt(record[4])
                    : (record.length == 4 ? parseInt(record[3]) : 2);
            if (!this.recordsCollapsed && status == 0 && state.pendingCount() == 0) {
                int index = i;
                addRenderableWidget(Button.builder(boardComponent("gui.enchantment_resistance.board.redo"),
                                button -> enchantmentResistance$redo(index))
                        .bounds(recordLeft() + 80, top + 34 + i * 18, 30, 12)
                        .build());
            }
        }
        for (int row = 0; row < 4; row++) {
            if (enchantmentResistance$rowRaw(state, row).isEmpty()) {
                continue;
            }
            int index = row;
            Button reject = Button.builder(Component.literal("×"),
                            button -> enchantmentResistance$reject(index))
                    .bounds(left + 216, top + ROW_Y + row * ROW_STEP + 4, 12, 12)
                    .build();
            reject.setTooltip(net.minecraft.client.gui.components.Tooltip.create(boardComponent("gui.enchantment_resistance.board.reject")));
            addRenderableWidget(reject);
            if (state.pendingCount() == 0) {
                addRenderableWidget(Button.builder(boardComponent("gui.enchantment_resistance.board.accept"),
                                button -> enchantmentResistance$accept(index))
                        .bounds(left + 230, top + ROW_Y + row * ROW_STEP + 2, 30, 16)
                        .build());
            }
        }
        this.signature = signature(state);
    }

    private static String signature(BoardStatePayload state) {
        return state.registered() + "|" + state.level() + "|" + state.shelves() + "|"
                + state.pendingFinish() + "|" + state.row0() + "|" + state.row1() + "|"
                + state.row2() + "|" + state.row3() + "|" + state.records();
    }

    private void enchantmentResistance$query() {
        BlockPos pos = enchantmentResistance$pos();
        if (pos != null) {
            ClientPlayNetworking.send(new BoardQueryPayload(pos));
        }
    }

    private void enchantmentResistance$returnToLectern() {
        BlockPos pos = enchantmentResistance$pos();
        if (pos == null || this.minecraft == null) {
            return;
        }
        BoardMemory.remember(pos, BoardMemory.Page.READ);
        ClientPlayNetworking.send(new com.example.enchantmentresistance.net.OpenLecternPayload(pos));
    }

    private void enchantmentResistance$register() {
        BlockPos pos = enchantmentResistance$pos();
        if (pos == null || this.minecraft == null) {
            return;
        }
        ClientPlayNetworking.send(new RegisterLibraryPayload(pos));
        enchantmentResistance$query();
    }

    private void enchantmentResistance$redo(int index) {
        BlockPos pos = enchantmentResistance$pos();
        if (pos == null || this.minecraft == null) {
            return;
        }
        ClientPlayNetworking.send(new com.example.enchantmentresistance.net.RedoRecordPayload(pos, index));
        enchantmentResistance$query();
    }

    /** 解析第 i 条记录「档位|文字|重做次数」。 */
    private static String[] recordParts(BoardStatePayload state, int index) {
        if (state == null || state.records() == null || state.records().isEmpty()) {
            return null;
        }
        String[] all = state.records().split(";", 5);
        if (index >= all.length || all[index].isEmpty()) {
            return null;
        }
        return all[index].split("\\|", 5);
    }

    private void enchantmentResistance$reject(int row) {
        BlockPos pos = enchantmentResistance$pos();
        if (pos == null || this.minecraft == null) {
            return;
        }
        ClientPlayNetworking.send(new com.example.enchantmentresistance.net.RejectCommissionPayload(pos, row));
        enchantmentResistance$query();
    }

    private void enchantmentResistance$accept(int row) {
        BlockPos pos = enchantmentResistance$pos();
        if (pos == null || this.minecraft == null) {
            return;
        }
        ClientPlayNetworking.send(new AcceptCommissionPayload(pos, row));
        enchantmentResistance$query();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        BoardStatePayload state = state();
        if (state == null) {
            enchantmentResistance$query();
            return;
        }
        if (++this.queryTicks % 20 == 0) {
            enchantmentResistance$query();
        }
        if (!signature(state).equals(this.signature)) {
            rebuildWidgets();
        }
    }

    private static String enchantmentResistance$rowRaw(BoardStatePayload state, int row) {
        return switch (row) {
            case 0 -> state.row0();
            case 1 -> state.row1();
            case 2 -> state.row2();
            default -> state.row3();
        };
    }

    private static String[] parseRow(BoardStatePayload state, int row) {
        String raw = enchantmentResistance$rowRaw(state, row);
        if (raw.isEmpty()) {
            return null;
        }
        return raw.split("\\|", 5);
    }

    /** 旧存档里的「A ×1 · B ×2」统一压成「A×1·B×2」。 */
    private static String compact(String text) {
        if (text == null) {
            return "";
        }
        return text.replace(" ×", "×").replace(" · ", "·").replace(" ·", "·").replace("· ", "·");
    }

    /** 委托板所有本地化文案先解析，再经过 boardText 清洗，避免资源包字体字符污染板面。 */
    private static net.minecraft.network.chat.MutableComponent boardComponent(String key, Object... args) {
        return Component.literal(boardText(Component.translatable(key, args).getString()));
    }

    /** 板面文字统一洗：去格式码、控制/格式字符、私有区图标，避免资源包/语言改板子配色。 */
    private static String boardText(String text) {
        return localizeBoardLabels(sanitizeBoardText(text));
    }

    private static String sanitizeBoardText(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            int step = Character.charCount(cp);
            if (cp == 0xA7) {
                i += step;
                if (i < text.length()) {
                    i += Character.charCount(text.codePointAt(i));
                }
                continue;
            }
            if (Character.isISOControl(cp)
                    || Character.getType(cp) == Character.FORMAT
                    || (cp >= 0xE000 && cp <= 0xF8FF)
                    || (cp >= 0xF0000 && cp <= 0xFFFFD)
                    || (cp >= 0x100000 && cp <= 0x10FFFD)) {
                i += step;
                continue;
            }
            out.appendCodePoint(cp);
            i += step;
        }
        return out.toString();
    }

    /** 新存档用翻译 key 作为产物标签；同时兼容旧存档里的中文标签。 */
    private static String localizeBoardLabels(String text) {
        String[][] labels = {
                {"上限 III 的 III 级", "gui.enchantment_resistance.ritual.level_3_cap_3"},
                {"上限 V 的 IV 级", "gui.enchantment_resistance.ritual.level_4_cap_5"},
                {"满级 III", "gui.enchantment_resistance.ritual.max_level_3"},
                {"V 上限突破 VI", "gui.enchantment_resistance.ritual.breakthrough_6"},
                {"V 上限突破 VII", "gui.enchantment_resistance.ritual.breakthrough_7"},
                {"III 上限突破 IV", "gui.enchantment_resistance.ritual.breakthrough_4"},
                {"III 上限突破 V", "gui.enchantment_resistance.ritual.breakthrough_5"},
                {"I–II 级附魔", "gui.enchantment_resistance.ritual.tier_1_2"},
                {"III–IV 级附魔", "gui.enchantment_resistance.ritual.tier_3_4"},
                {"III 级附魔", "gui.enchantment_resistance.ritual.tier_3"},
                {"V 级附魔", "gui.enchantment_resistance.ritual.tier_5"},
                {"智识之书", "gui.enchantment_resistance.ritual.knowledge_book"},
                {"附魔金苹果", "gui.enchantment_resistance.ritual.enchanted_golden_apple"},
                {"宝藏附魔", "gui.enchantment_resistance.ritual.treasure_enchantment"},
                {"护符", "gui.enchantment_resistance.ritual.amulet"},
                {"二次呼吸 III", "gui.enchantment_resistance.ritual.second_wind_iii"},
                {"二次呼吸 IV", "gui.enchantment_resistance.ritual.second_wind_iv"},
                {"附魔书", "gui.enchantment_resistance.ritual.enchanted_book"},
                {"羊毛", "gui.enchantment_resistance.ritual.wool"},
                {"·失败", "gui.enchantment_resistance.ritual.failed_suffix"}
        };
        String result = text;
        // 1) 旧存档里的中文标签先换成当前语言
        for (String[] label : labels) {
            result = result.replace(label[0], sanitizeBoardText(Component.translatable(label[1]).getString()));
        }
        // 2) key 形式的标签
        for (String[] label : labels) {
            result = result.replace(label[1], sanitizeBoardText(Component.translatable(label[1]).getString()));
        }
        result = result.replace("gui.enchantment_resistance.ritual.enchanted_golden_apple", sanitizeBoardText(
                Component.translatable("gui.enchantment_resistance.ritual.enchanted_golden_apple").getString()));
        // 3) 裸「书×」：只处理不是「附魔书」的普通书，否则会把「附魔书×1」换成「附魔书本×1」
        String bookName = sanitizeBoardText(Component.translatable("gui.enchantment_resistance.ritual.book").getString());
        result = result.replace("书本×", java.util.regex.Matcher.quoteReplacement(bookName) + "×");
        result = result.replaceAll("(?<!附魔)书×", java.util.regex.Matcher.quoteReplacement(bookName) + "×");
        result = result.replaceAll("([a-z])([IVXLCDM]{1,4})(Enchanted Book)", "$1 $2 $3");
        return result;
    }

    /** 前台「所需材料」不显示那本普通书；悬停仍显示完整清单。 */
    private static String frontNeed(String need) {
        StringBuilder builder = new StringBuilder();
        for (String part : boardText(compact(need)).split("·")) {
            String name = part.contains("×") ? part.substring(0, part.lastIndexOf("×")) : part;
            if (name.equals("书") || name.equals("书本") || name.equals("Book")) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append("·");
            }
            builder.append(part);
        }
        return builder.toString();
    }

    /** BoardStatePayload 把天气的亲和/畏惧作为最后两个字段传输。 */
    private static String rowWeather(String[] parsed) {
        String affinity = parsed.length > 3 ? parsed[3] : "";
        String fear = parsed.length > 4 ? parsed[4] : "";
        return affinity + "|" + fear;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(extractor, mouseX, mouseY, partialTick);
        int left = boardLeft();
        int top = panelTop();
        drawPanel(extractor, left, top, BOARD_W, BOARD_H, PARCHMENT);

        var pose = extractor.pose();
        pose.pushMatrix();
        pose.scale(2.0F, 2.0F);
        extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.library_title"), (int) ((left + 12) / 2.0F),
                (int) ((top + 6) / 2.0F), INK, false);
        pose.popMatrix();
        extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.library_subtitle"), left + 12, top + 24,
                MUTED, false);
        extractor.fill(left + 12, top + 36, left + 263, top + 37, BORDER);

        // 讲台物品栏：分隔线 + 原版快捷栏底图（跟材质包走）
        extractor.fill(left + 12, top + 170, left + 263, top + 171, 0x338C5A2B);
        extractor.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_TEXTURE,
                left + 12, top + 175, 8, 142, 162, 18, 256, 256);
        // 玩家背包：原版物品栏贴图 + 自己拼的面板顶边（上边框 3px + 3px 灰底）
        extractor.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_TEXTURE,
                left + 49, top + 198, 0, 0, 176, 6, 256, 256);
        extractor.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_TEXTURE,
                left + 49, top + 204, 0, 83, 176, 83, 256, 256);

        BoardStatePayload state = state();
        if (state == null) {
            extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.loading"), left + 12, top + 60,
                    MUTED, false);
            drawRecordPanel(extractor);
            return;
        }
        if (!state.registered()) {
            drawRecordPanel(extractor);
            return;
        }

        Component levelLabel = boardComponent("gui.enchantment_resistance.board.knowledge_level");
        extractor.text(this.font, levelLabel, left + 12, top + 40, INK, false);
        int levelX = left + 12 + this.font.width(levelLabel) + 6;
        for (int i = 0; i < 5; i++) {
            int px = levelX + i * 10;
            boolean filled = i < state.level();
            extractor.fill(px, top + 41, px + 8, top + 49, filled ? ACCENT : 0x338C5A2B);
            extractor.fill(px, top + 41, px + 8, top + 42, BORDER);
            extractor.fill(px, top + 48, px + 8, top + 49, BORDER);
            extractor.fill(px, top + 41, px + 1, top + 49, BORDER);
            extractor.fill(px + 7, top + 41, px + 8, top + 49, BORDER);
        }
        extractor.text(this.font, Component.literal(roman(state.level()) + " / V"),
                levelX + 5 * 10 + 2, top + 40, INK, false);

        // 规模：分母是升到下一级需要的书架数
        Component scaleLabel = boardComponent("gui.enchantment_resistance.board.library_scale");
        extractor.text(this.font, scaleLabel, left + 12, top + 54, INK, false);
        int threshold = state.level() >= 5
                ? LibraryScale.THRESHOLDS[LibraryScale.THRESHOLDS.length - 1]
                : LibraryScale.THRESHOLDS[Math.min(state.level(), LibraryScale.THRESHOLDS.length - 1)];
        int barLeft = left + 12 + this.font.width(scaleLabel) + 6;
        int barWidth = Math.max(40, 110 - Math.max(0, this.font.width(scaleLabel) - 48));
        extractor.fill(barLeft, top + 55, barLeft + barWidth, top + 63, 0x338C5A2B);
        int filled = Math.min(barWidth, threshold <= 0 ? barWidth : state.shelves() * barWidth / Math.max(1, threshold));
        if (filled > 0) {
            extractor.fill(barLeft, top + 55, barLeft + filled, top + 63, ACCENT);
        }
        extractor.text(this.font, Component.literal(state.shelves() + " / " + threshold),
                barLeft + barWidth + 4, top + 54, INK, false);

        // 状态：一颗宝石
        Component statusLabel = boardComponent("gui.enchantment_resistance.board.status");
        extractor.text(this.font, statusLabel, left + 12, top + 68, INK, false);
        boolean warning = !LibraryScale.supports(state.shelves(), state.level() + 1);
        int iconX = left + 12 + this.font.width(statusLabel) + 8;
        drawDiamond(extractor, iconX, top + 72, 4, 0xFF5A4A2A);
        drawDiamond(extractor, iconX, top + 72, 3, warning ? BAD : GOOD);
        int statusX = iconX + 10;
        int statusMax = (left + 263) - statusX;
        extractor.text(this.font, Component.literal(this.font.plainSubstrByWidth(
                boardText(statusLine(state)), statusMax)), statusX, top + 68, MUTED, false);

        // 四条委托：左侧材料，右侧天气依赖
        for (int row = 0; row < 4; row++) {
            String[] parsed = parseRow(state, row);
            if (parsed == null) {
                continue;
            }
            int rowTop = top + ROW_Y + row * ROW_STEP;
            extractor.fill(left + 12, rowTop, left + 263, rowTop + 20, 0x1A8C5A2B);
            extractor.fill(left + 12, rowTop, left + 263, rowTop + 1, 0x338C5A2B);
            extractor.fill(left + 191, rowTop + 2, left + 226, rowTop + 18, 0x0F8C5A2B);
            extractor.fill(left + 190, rowTop + 2, left + 191, rowTop + 18, 0x338C5A2B);
            extractor.text(this.font, Component.literal(roman(parseInt(parsed[0]))),
                    left + 20, rowTop + 6, ACCENT, false);
            extractor.text(this.font, Component.literal(boardText(compact(parsed[1]))), left + 34, rowTop + 2,
                    INK, false);
            String need = parsed.length > 2 ? parsed[2] : "";
            extractor.text(this.font, Component.literal(this.font.plainSubstrByWidth(frontNeed(need), 150)),
                    left + 34, rowTop + 12, MUTED, false);
            String weather = rowWeather(parsed);
            String[] w = weather.split("\\|", 2);
            if (w.length > 0 && !w[0].isEmpty()) {
                extractor.text(this.font, Component.literal(weatherGlyph(w[0])),
                        left + 196, rowTop + 6, GOOD, false);
            }
            if (w.length > 1 && !w[1].isEmpty()) {
                extractor.text(this.font, Component.literal(weatherGlyph(w[1])),
                        left + 208, rowTop + 6, BAD, false);
            }
        }
        extractor.fill(left + 248, top + 4, left + 262, top + 18, 0x338C5A2B);
        extractor.text(this.font, Component.literal("?"), left + 252, top + 7, INK, false);

        drawRecordPanel(extractor);
        drawTooltips(extractor, mouseX, mouseY, state);
    }

    /** 悬停详情：材料需求、天气依赖、仪式记录。 */
    private void drawTooltips(GuiGraphicsExtractor extractor, int mouseX, int mouseY,
                               BoardStatePayload state) {
        if (state == null) {
            return;
        }
        int left = boardLeft();
        int top = panelTop();
        for (int row = 0; row < 4; row++) {
            String[] parsed = parseRow(state, row);
            if (parsed == null) {
                continue;
            }
            int rowTop = top + ROW_Y + row * ROW_STEP;
            String need = parsed.length > 2 ? parsed[2] : "";
            if (inside(mouseX, mouseY, left + 12, rowTop, left + 190, rowTop + 20)) {
                extractor.setComponentTooltipForNextFrame(this.font, needTooltip(need), mouseX, mouseY);
                return;
            }
            if (inside(mouseX, mouseY, left + 190, rowTop, left + 214, rowTop + 20)) {
                String weather = rowWeather(parsed);
                extractor.setTooltipForNextFrame(Component.literal(boardText(weatherTooltip(weather))),
                        mouseX, mouseY);
                return;
            }
        }
        if (inside(mouseX, mouseY, left + 248, top + 4, left + 262, top + 18)) {
            extractor.setComponentTooltipForNextFrame(this.font, List.of(
                    boardComponent("gui.enchantment_resistance.board.record_hint"),
                    boardComponent("gui.enchantment_resistance.board.alternatives_hint")), mouseX, mouseY);
            return;
        }
        if (!this.recordsCollapsed) {
            String[] records = state.records() == null ? new String[0] : state.records().split(";", 5);
            for (int i = 0; i < records.length; i++) {
                if (records[i].isEmpty()) {
                    continue;
                }
                int rowTop = top + 34 + i * 18;
                if (inside(mouseX, mouseY, recordLeft() + 8, rowTop,
                        recordLeft() + RECORD_W - 8, rowTop + 14)) {
                    extractor.setComponentTooltipForNextFrame(this.font, recordTooltip(records[i]),
                            mouseX, mouseY);
                    return;
                }
            }
        }
    }

    private static String weatherTooltip(String weather) {
        String[] parts = weather.split("\\|", 2);
        StringBuilder builder = new StringBuilder();
        if (parts.length > 0 && !parts[0].isEmpty()) {
            builder.append(boardText(boardComponent("gui.enchantment_resistance.board.weather_affinity").getString())).append(weatherName(parts[0]));
        }
        if (parts.length > 1 && !parts[1].isEmpty()) {
            if (builder.length() > 0) {
                builder.append(" / ");
            }
            builder.append(boardText(boardComponent("gui.enchantment_resistance.board.weather_fear").getString())).append(weatherName(parts[1]));
        }
        return builder.length() == 0 ? boardText(boardComponent("gui.enchantment_resistance.board.no_weather").getString()) : builder.toString();
    }

    private static String weatherName(String code) {
        return switch (code) {
            case "CLEAR" -> boardText(boardComponent("gui.enchantment_resistance.weather.clear_short").getString());
            case "RAIN" -> boardText(boardComponent("gui.enchantment_resistance.weather.rain_short").getString());
            case "SNOW" -> boardText(boardComponent("gui.enchantment_resistance.weather.snow_short").getString());
            case "THUNDER" -> boardText(boardComponent("gui.enchantment_resistance.weather.thunder_short").getString());
            default -> code;
        };
    }

    /** 仪式记录的悬停说明：一栏一行；所需材料每组一行。 */
    private static List<Component> recordTooltip(String record) {
        String[] parts = record.split("\\|", 5);
        String tier = parts.length > 0 ? parts[0] : "";
        String label = parts.length > 1 ? parts[1] : "";
        int redo = parts.length > 2 ? parseInt(parts[2]) : 0;
        String need = parts.length > 3 ? parts[3] : "";
        int status = parts.length > 4 ? parseInt(parts[4]) : 2;
        List<Component> lines = new ArrayList<>();
        lines.add(boardComponent("gui.enchantment_resistance.board.product").append(Component.literal(boardText(compact(label)))));
        if (!tier.isEmpty()) {
            lines.add(boardComponent("gui.enchantment_resistance.board.ritual_tier").append(Component.literal(roman(parseInt(tier)))));
        }
        if (redo > 0) {
            lines.add(boardComponent("gui.enchantment_resistance.board.redo_count", redo));
        }
        if (!need.isEmpty()) {
            lines.addAll(needTooltip(need));
        }
        if (status == 1) {
            lines.add(boardComponent("gui.enchantment_resistance.board.too_expensive"));
        } else if (status == 2) {
            lines.add(boardComponent("gui.enchantment_resistance.board.cannot_redo"));
        } else {
            lines.add(boardComponent("gui.enchantment_resistance.board.can_redo"));
        }
        return lines;
    }

    /**
     * 需求清单按组分行：第一行「所需：」，之后一组一行。
     *
     * <p>组内用 {@code /} 连写的等价替代留在同一行——它们是一组，
     * 交其中任意一种都算数。
     */
    private static List<Component> needTooltip(String need) {
        List<Component> lines = new ArrayList<>();
        lines.add(boardComponent("gui.enchantment_resistance.board.required"));
        for (String part : boardText(compact(need)).split("·")) {
            if (!part.isBlank()) {
                lines.add(Component.literal(part));
            }
        }
        return lines;
    }


    private static boolean inside(int mouseX, int mouseY, int left, int top, int right, int bottom) {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    private static String[] records(BoardStatePayload state) {
        String raw = state == null ? "" : state.records();
        return raw == null || raw.isEmpty() ? new String[0] : raw.split(";", 5);
    }

    private void drawPanel(GuiGraphicsExtractor extractor, int left, int top, int width, int height,
                           int fill) {
        extractor.fill(left, top, left + width, top + height, fill);
        extractor.fill(left, top, left + width, top + 1, BORDER);
        extractor.fill(left, top + height - 1, left + width, top + height, BORDER);
        extractor.fill(left, top, left + 1, top + height, BORDER);
        extractor.fill(left + width - 1, top, left + width, top + height, BORDER);
    }

    private void drawRecordPanel(GuiGraphicsExtractor extractor) {
        int left = recordLeft();
        int top = panelTop();
        if (this.recordsCollapsed) {
            // 收起态：工作台里的 24×76 竖直窄条，竖排「仪式记录」+ 展开箭头
            drawPanel(extractor, left, top, 24, 76, RECORD_PARCHMENT);
            extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.record_tab_1"), left + 6, top + 8, INK, false);
            extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.record_tab_2"), left + 6, top + 20, INK, false);
            extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.record_tab_3"), left + 6, top + 32, INK, false);
            extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.record_tab_4"), left + 6, top + 44, INK, false);
            return;
        }
        drawPanel(extractor, left, top, RECORD_W, RECORD_H, RECORD_PARCHMENT);
        extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.records"), left + 8, top + 6, INK, false);
        extractor.fill(left + 8, top + 26, left + RECORD_W - 8, top + 27, BORDER);
        String[] records = records(state());
        boolean empty = true;
        for (String record : records) {
            if (record != null && !record.isEmpty()) {
                empty = false;
                break;
            }
        }
        if (empty) {
            extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.no_records"), left + 12, top + 36,
                    MUTED, false);
            return;
        }
        for (int i = 0; i < 5; i++) {
            String line = i < records.length ? records[i] : "";
            int rowTop = top + 34 + i * 18;
            extractor.fill(left + 8, rowTop, left + RECORD_W - 8, rowTop + 14, 0x1A8C5A2B);
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\|", 5);
            String tier = parts.length > 0 ? parts[0] : "";
            String label = parts.length > 1 ? parts[1] : line;
            int redo = parts.length > 2 ? parseInt(parts[2]) : 0;
            String text = redo > 0 ? label + "×" + redo : label;
            extractor.text(this.font, Component.literal(this.font.plainSubstrByWidth(boardText(text), 44)),
                    left + 12, rowTop + 3, MUTED, false);
            if (!tier.isEmpty()) {
                extractor.text(this.font, Component.literal(roman(parseInt(tier))),
                        left + 58, rowTop + 3, ACCENT, false);
            }
            int status = parts.length >= 5 ? parseInt(parts[4])
                    : (parts.length == 4 ? parseInt(parts[3]) : 2);
            if (status == 1) {
                extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.too_expensive"),
                        left + 66, rowTop + 3, BAD, false);
            } else if (status == 2) {
                extractor.text(this.font, boardComponent("gui.enchantment_resistance.board.cannot_redo"),
                        left + 66, rowTop + 3, BAD, false);
            }
        }
    }

    private static void drawDiamond(GuiGraphicsExtractor extractor, int cx, int cy, int radius,
                                    int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int width = radius - Math.abs(dy);
            extractor.fill(cx - width, cy + dy, cx + width + 1, cy + dy + 1, color);
        }
    }

    private static String weatherGlyph(String type) {
        return switch (type) {
            case "CLEAR" -> "☀";
            case "RAIN" -> "☂";
            case "SNOW" -> "❄";
            case "THUNDER" -> "⚡";
            default -> "?";
        };
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            return 0;
        }
    }

    private String statusLine(BoardStatePayload state) {
        if (state.pendingFinish() > 0) {
            long now = this.minecraft != null && this.minecraft.level != null
                    ? this.minecraft.level.getGameTime() : 0;
            long hours = Math.max(0, state.pendingFinish() - now) / 1000;
            return boardComponent("gui.enchantment_resistance.board.pending_hours", hours).getString();
        }
        if (!LibraryScale.supports(state.shelves(), state.level() + 1)) {
            return boardComponent("gui.enchantment_resistance.board.shelves_paused").getString();
        }
        long ticks = state.accumulated();
        long days = ticks / CommissionBoard.DAY_TICKS;
        long hours = (ticks % CommissionBoard.DAY_TICKS) / 1000;
        return boardComponent("gui.enchantment_resistance.board.accumulating", days, hours).getString();
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor extractor, int mouseX, int mouseY) {
        // 标题与文字都在 extractBackground 里画，这里不画默认标题
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
