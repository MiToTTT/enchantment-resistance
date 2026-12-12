package com.example.enchantmentresistance.menu;

import com.example.enchantmentresistance.enchant.BiomeBooks;
import com.example.enchantmentresistance.enchant.EnchantPlan;
import com.example.enchantmentresistance.enchant.EnchantPlans;
import com.example.enchantmentresistance.enchant.KnowledgeContext;
import com.example.enchantmentresistance.enchant.PlanService;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.net.EnchantPlanPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.util.Prediction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;

import java.util.List;
import java.util.Set;

/**
 * 附魔台的菜单。
 *
 * <p>两页：附魔页四个槽（0 智识之书 / 1 通用 / 2 装备 / 3 青金石），
 * 制书页两个槽（4 输入普通书 / 5 产物）。两页的槽都在同一个容器里，
 * 服务端那份存在方块实体上，关界面不丢。
 *
 * <p>数据槽：0 书架数、1 是否制书页、2 产物下标（-1 无）、3 进度 0–1000、4 是否生产中。
 */
public class EnchantTableMenu extends AbstractContainerMenu {

    public static final int SLOT_COUNT = 4;
    public static final int CRAFT_INPUT = 4;
    public static final int CRAFT_OUTPUT = 5;
    public static final int CONTAINER_SIZE = 6;

    public static final int MENU_WIDTH = 176;
    public static final int MENU_HEIGHT = 172;

    public static final int DATA_BOOKSHELVES = 0;
    public static final int DATA_CRAFT_MODE = 1;
    public static final int DATA_PRODUCT = 2;
    public static final int DATA_PROGRESS = 3;
    public static final int DATA_PRODUCING = 4;
    public static final int DATA_KNOWLEDGE_TIER = 5;
    public static final int DATA_ERROR_RATE = 6;

    /** 菜单按钮 id：切换附魔 / 制书页。 */
    public static final int BUTTON_TOGGLE_CRAFT = 30;

    private static final Set<Item> ONE_SHOT_CONSUMABLES = Set.of(
            Items.PUFFERFISH,
            Items.NAUTILUS_SHELL,
            Items.HEART_OF_THE_SEA,
            Items.BLUE_ICE,
            Items.GHAST_TEAR,
            Items.ENDER_EYE
    );

    private final Container container;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final boolean persistent;
    private Level serverLevel;
    private EnchantTableProduction production;
    /** 服务端算出来的产物书 id；没有对应书时为 null。 */
    private String productKey;

    /**
     * 客机：服务端推过来的方案；服务端：上次已经推给客机的那一份，用来判断要不要再发。
     */
    private EnchantPlan clientPlan;

    /** 打开界面的玩家：启动制书时要把附魔页的东西还给他。 */
    private final Player owner;

    public EnchantTableMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, ContainerLevelAccess.NULL);
    }

    public EnchantTableMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(ModMenus.ENCHANT_TABLE, containerId);
        this.access = access;
        Container storage = access.evaluate((level, pos) ->
                        level.getBlockEntity(pos) instanceof EnchantTableStorage store
                                ? store.enchantmentResistance$slots() : null)
                .orElse(null);
        this.persistent = storage != null;
        this.container = storage != null ? storage : new SimpleContainer(CONTAINER_SIZE);
        this.data = new SimpleContainerData(7);
        this.owner = playerInventory.player;
        container.startOpen(playerInventory.player);

        // 附魔页（只在附魔页生效）
        addSlot(new RestrictedSlot(container, 0, 12, 24, KnowledgeBooks::isKnowledgeBook,
                () -> !this.craftMode()));
        addSlot(new RestrictedSlot(container, 1, 33, 24,
                stack -> KnowledgeBooks.isKnowledgeBook(stack) || isOneShotConsumable(stack),
                () -> !this.craftMode()));
        addSlot(new RestrictedSlot(container, 2, 12, 59, stack -> (stack.isEnchantable() || stack.is(Items.BOOK))
                && stack.getCount() == 1,
                () -> !this.craftMode()));
        addSlot(new RestrictedSlot(container, 3, 33, 59,
                stack -> stack.is(Items.LAPIS_LAZULI), () -> !this.craftMode()));

        // 制书页：输入（普通书）+ 输出（产物），只在制书页生效
        addSlot(new RestrictedSlot(container, CRAFT_INPUT, 57, 21,
                stack -> (stack.is(Items.BOOK)
                        && this.data.get(DATA_PRODUCT) >= 0 && !this.productionActive())
                        || stack.is(com.example.enchantmentresistance.item.GeologyItems.advanced()),
                this::craftMode, () -> !this.productionActive(), 1));
        addSlot(new RestrictedSlot(container, CRAFT_OUTPUT, 101, 21,
                stack -> !this.productionActive() && KnowledgeBooks.isKnowledgeBook(stack),
                this::craftMode, () -> !this.productionActive()));

        // 玩家背包
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 90 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 148));
        }

        addDataSlots(this.data);
        this.access.execute((level, pos) -> {
            this.serverLevel = level;
            this.data.set(DATA_BOOKSHELVES, countBookshelves(level, pos));
            this.data.set(DATA_KNOWLEDGE_TIER, knowledgeTier(level, pos));
            if (level instanceof ServerLevel server) {
                this.productKey = BiomeBooks.keyFor(server, pos);
                this.data.set(DATA_PRODUCT, indexOf(this.productKey));
            }
            if (level.getBlockEntity(pos) instanceof EnchantTableProduction producing) {
                this.production = producing;
            }
            if (level.getBlockEntity(pos) instanceof EnchantTableState state) {
                this.data.set(DATA_CRAFT_MODE, state.enchantmentResistance$craftPage() ? 1 : 0);
            }
        });
    }

    private static int indexOf(String key) {
        Item item = key == null ? null : KnowledgeBooks.get(key);
        if (item == null) {
            return -1;
        }
        List<Item> all = KnowledgeBooks.all();
        return all.indexOf(item);
    }

    private static int countBookshelves(Level level, BlockPos tablePos) {
        int count = 0;
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (EnchantingTableBlock.isValidBookShelf(level, tablePos, offset)) {
                count++;
            }
        }
        return count;
    }

    public static boolean isOneShotConsumable(ItemStack stack) {
        return !stack.isEmpty() && ONE_SHOT_CONSUMABLES.contains(stack.getItem());
    }

    public Container container() {
        return container;
    }

    public int bookshelfCount() {
        return this.data.get(DATA_BOOKSHELVES);
    }

    /** 智识书架决定的附魔等阶：0–4 个 I、5–9 个 II、10+ 个 III。 */
    public int knowledgeTier() {
        return this.data.get(DATA_KNOWLEDGE_TIER);
    }

    private static int knowledgeTier(Level level, BlockPos tablePos) {
        int count = 0;
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (EnchantingTableBlock.isValidBookShelf(level, tablePos, offset)
                    && level.getBlockState(tablePos.offset(offset))
                    .getBlock() instanceof com.example.enchantmentresistance.block.KnowledgeBookshelfBlock) {
                count++;
            }
        }
        return count >= 10 ? 3 : count >= 5 ? 2 : 1;
    }

    /** 当前是不是制书页。 */
    public boolean craftMode() {
        return this.data.get(DATA_CRAFT_MODE) != 0;
    }

    /** 这个群系有没有对应的书（产物下标 ≥ 0）。 */
    public boolean hasProduct() {
        // 注入模式：右槽放了智识之书就亮箭头，不受群系有没有制书产物影响
        if (KnowledgeBooks.isKnowledgeBook(this.container.getItem(CRAFT_OUTPUT))) {
            return true;
        }
        return this.data.get(DATA_PRODUCT) >= 0;
    }

    /** 产物书在注册表里的下标（同步给客机，用来上色）。 */
    public int productIndex() {
        return this.data.get(DATA_PRODUCT);
    }

    /** 制书进度 0–1000。 */
    public int craftProgress() {
        return this.data.get(DATA_PROGRESS);
    }

    /** 当前制书场地的错误率（0-96，>24 时不再出好词条）。 */
    public int errorRate() {
        return this.data.get(DATA_ERROR_RATE);
    }

    /** 是不是正在生产。 */
    public boolean producing() {
        return this.data.get(DATA_PRODUCING) != 0;
    }

    /** 交互校验直接读服务端方块实体，避免多玩家菜单的数据槽同步窗口。 */
    private boolean productionActive() {
        return this.production != null
                ? this.production.enchantmentResistance$producing()
                : this.producing();
    }

    /**
     * 当前玩家在槽里的装备对应的方案。
     *
     * <p>服务端读世界级管理器（真身）；客机读 {@link #clientPlan}，
     * 由服务端的同步包写入——客机永远不是方案的来源。
     */
    public EnchantPlan plan() {
        // 没书架的台子不认方案：存档里有没有都不显示、也不发
        if (this.bookshelfCount() <= 0) {
            return null;
        }
        if (this.serverLevel == null) {
            return this.clientPlan;
        }
        EnchantPlans plans = EnchantPlans.get(this.serverLevel);
        if (plans == null) {
            return null;
        }
        return plans.get(this.owner.getUUID(),
                PlanService.planKey(this.container.getItem(2), context()));
    }

    /** 客机：接收服务端推过来的方案（null 表示当前没有方案）。 */
    public void setClientPlan(EnchantPlan plan) {
        this.clientPlan = plan;
    }

    /**
     * 把当前方案推给客机。
     *
     * <p>{@link #clientPlan} 在服务端兼作「上次发出去的那一份」：方案生成、
     * 选方案、升阶、确认清除之后，下一次同步自然会发出新的一份；没变就不发。
     */
    private void syncPlan(ServerPlayer player) {
        EnchantPlan current = plan();
        if (java.util.Objects.equals(current, this.clientPlan)) {
            return;
        }
        this.clientPlan = current;
        ServerPlayNetworking.send(player, new EnchantPlanPayload(current));
    }

    private KnowledgeContext context() {
        return KnowledgeContext.of(this.container.getItem(0), this.container.getItem(1));
    }

    @Override
    public void broadcastChanges() {
        if (this.serverLevel != null) {
            this.access.execute((level, pos) -> {
                int count = countBookshelves(level, pos);
                if (count != this.data.get(DATA_BOOKSHELVES)) {
                    this.data.set(DATA_BOOKSHELVES, count);
                }
                int tier = knowledgeTier(level, pos);
                if (tier != this.data.get(DATA_KNOWLEDGE_TIER)) {
                    this.data.set(DATA_KNOWLEDGE_TIER, tier);
                }
                if (this.production != null
                        && this.data.get(DATA_ERROR_RATE) != this.production.enchantmentResistance$errorRate()) {
                    this.data.set(DATA_ERROR_RATE, this.production.enchantmentResistance$errorRate());
                }
            });
            if (this.owner instanceof ServerPlayer serverPlayer) {
                PlanService.ensure(serverPlayer, this.container.getItem(2), bookshelfCount(),
                        context());
                syncPlan(serverPlayer);
            }
            this.tickCraft();
        }
        super.broadcastChanges();
    }

    /** 制书页：放书就开始；进度从方块实体同步过来。 */
    private void tickCraft() {
        if (!this.craftMode() || this.production == null) {
            return;
        }
        if (this.production.enchantmentResistance$producing()) {
            this.data.set(DATA_PROGRESS, this.production.enchantmentResistance$progress());
            this.data.set(DATA_PRODUCING, 1);
            return;
        }
        this.data.set(DATA_PROGRESS, 0);
        this.data.set(DATA_PRODUCING, 0);

        ItemStack input = this.container.getItem(CRAFT_INPUT);
        ItemStack output = this.container.getItem(CRAFT_OUTPUT);
        // 注入模式：右槽放智识之书，左槽只放《地质学进阶》
        if (!input.isEmpty() && input.is(com.example.enchantmentresistance.item.GeologyItems.advanced())
                && KnowledgeBooks.isKnowledgeBook(output)) {
            String bookKey = KnowledgeBooks.keyOf(output);
            if (bookKey != null) {
                for (int i = 0; i < SLOT_COUNT; i++) {
                    ItemStack stack = this.container.getItem(i);
                    if (!stack.isEmpty()) {
                        ItemStack copy = stack.copy();
                        this.container.setItem(i, ItemStack.EMPTY);
                        if (this.owner != null) {
                            this.owner.getInventory().placeItemBackInInventory(copy, Prediction.SERVER_ONLY);
                        }
                    }
                }
                int total = (this.serverLevel.dimension().equals(Level.NETHER)
                        || this.serverLevel.dimension().equals(Level.END) ? 72000 : 36000) / 2;
                this.access.execute((level, pos) -> {
                    if (level instanceof ServerLevel server
                            && server.getBlockEntity(pos) instanceof EnchantTableProduction producing) {
                        producing.enchantmentResistance$start(server, pos, "inject:" + bookKey, total);
                    }
                });
                this.data.set(DATA_PROGRESS, 0);
                this.data.set(DATA_PRODUCING, 1);
                this.container.setChanged();
                return;
            }
        }
        if (this.productKey == null || !input.is(Items.BOOK)
                || !this.container.getItem(CRAFT_OUTPUT).isEmpty()) {
            return;
        }
        // 生产不可打断：先把附魔页的四格内容还给玩家，书留在输入格直到完成
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = this.container.getItem(i);
            if (!stack.isEmpty()) {
                ItemStack copy = stack.copy();
                this.container.setItem(i, ItemStack.EMPTY);
                if (this.owner != null) {
                    this.owner.getInventory().placeItemBackInInventory(copy, Prediction.SERVER_ONLY);
                }
            }
        }
        int total = this.serverLevel.dimension().equals(Level.NETHER)
                || this.serverLevel.dimension().equals(Level.END) ? 72000 : 36000;
        this.access.execute((level, pos) -> {
            if (level instanceof ServerLevel server
                    && server.getBlockEntity(pos) instanceof EnchantTableProduction producing) {
                producing.enchantmentResistance$start(server, pos, this.productKey, total);
            }
        });
        // 立即锁定输入槽，不等待下一轮菜单数据同步；多个玩家同时打开时也能读到方块实体真状态。
        this.data.set(DATA_PROGRESS, this.production.enchantmentResistance$progress());
        this.data.set(DATA_PRODUCING, this.production.enchantmentResistance$producing() ? 1 : 0);
        this.container.setChanged();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        com.example.enchantmentresistance.EnchantmentResistance.LOGGER.info(
                "enchant-table button id={} serverLevel={} craft={} producing={} outEmpty={}",
                id, this.serverLevel != null, this.craftMode(), this.productionActive(),
                this.container.getItem(CRAFT_OUTPUT).isEmpty());
        if (this.serverLevel == null) {
            return false;
        }
        if (id == BUTTON_TOGGLE_CRAFT) {
            // 生产不可打断：生产中不许切页；产物没拿走之前也不许
            if (this.productionActive()) {
                if (player instanceof ServerPlayer server) {
                    server.sendOverlayMessage(
                            Component.translatable("gui.enchantment_resistance.enchant.craft_busy"));
                }
                return false;
            }
            if (!this.container.getItem(CRAFT_OUTPUT).isEmpty()) {
                if (player instanceof ServerPlayer server) {
                    server.sendOverlayMessage(
                            Component.translatable("gui.enchantment_resistance.enchant.craft_take_output"));
                }
                return false;
            }
            boolean next = !this.craftMode();
            this.data.set(DATA_CRAFT_MODE, next ? 1 : 0);
            this.access.execute((level, pos) -> {
                if (level.getBlockEntity(pos) instanceof EnchantTableState state) {
                    state.enchantmentResistance$setCraftPage(next);
                }
            });
            return true;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        boolean handled = PlanService.handle(serverPlayer, this.container.getItem(2),
                this.container.getItem(3), id, bookshelfCount(), knowledgeTier(), context());
        if (handled) {
            // 书附魔完要变成附魔书
            ItemStack gear = this.container.getItem(2);
            if (gear.is(Items.BOOK) && !gear.getEnchantments().isEmpty()) {
                // 附魔书的附魔存在 STORED_ENCHANTMENTS，铁砧才认
                ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
                book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                        gear.getEnchantments());
                // 突破许可和「超越！」跟着书走
                if (gear.has(com.example.enchantmentresistance.enchant.ModComponents.LIMIT_BREAK)) {
                    book.set(com.example.enchantmentresistance.enchant.ModComponents.LIMIT_BREAK,
                            gear.get(com.example.enchantmentresistance.enchant.ModComponents.LIMIT_BREAK));
                }
                if (gear.has(com.example.enchantmentresistance.enchant.ModComponents.TRANSCENDENCE)) {
                    book.set(com.example.enchantmentresistance.enchant.ModComponents.TRANSCENDENCE,
                            gear.get(com.example.enchantmentresistance.enchant.ModComponents.TRANSCENDENCE));
                }
                this.container.setItem(2, book);
            }
            this.container.setChanged();
        }
        return handled;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        result = stack.copy();
        // 制书/注入期间输入和输出都锁死；空闲时可以快捷移出
        if (this.productionActive() && (index == CRAFT_INPUT || index == CRAFT_OUTPUT)) {
            return ItemStack.EMPTY;
        }
        if (index < CONTAINER_SIZE) {
            // 台子 → 背包
            if (!this.moveItemStackTo(stack, CONTAINER_SIZE, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (this.craftMode()) {
            // 注入模式：知识书进输出格（槽 5），进阶进输入格（槽 4）；普通书进制书输入格
            if (KnowledgeBooks.isKnowledgeBook(stack)) {
                if (!this.moveItemStackTo(stack, CRAFT_OUTPUT, CRAFT_OUTPUT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.is(com.example.enchantmentresistance.item.GeologyItems.advanced())) {
                if (!this.moveItemStackTo(stack, CRAFT_INPUT, CRAFT_INPUT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, CRAFT_INPUT, CRAFT_INPUT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, 0, SLOT_COUNT, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Blocks.ENCHANTING_TABLE);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
        if (!this.persistent) {
            this.access.execute((level, pos) -> clearContainer(player, this.container));
        }
    }
}
