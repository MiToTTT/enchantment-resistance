package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.enchant.PlanGenerator;
import com.example.enchantmentresistance.item.KnowledgeBookLines;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.menu.ChunkForceLeases;
import com.example.enchantmentresistance.menu.ForcedChunkOwner;
import com.example.enchantmentresistance.menu.LecternMenuPos;
import com.example.enchantmentresistance.ritual.CommissionBoard;
import com.example.enchantmentresistance.ritual.CommissionData;
import com.example.enchantmentresistance.ritual.LecternBoard;
import com.example.enchantmentresistance.ritual.LecternLibrary;
import com.example.enchantmentresistance.ritual.LibraryRegistries;
import com.example.enchantmentresistance.ritual.LibraryRegistry;
import com.example.enchantmentresistance.ritual.LibraryScale;
import com.example.enchantmentresistance.ritual.ProductKind;
import com.example.enchantmentresistance.ritual.RitualDefinition;
import com.example.enchantmentresistance.ritual.RitualCost;
import com.example.enchantmentresistance.ritual.RitualCost;
import com.example.enchantmentresistance.ritual.RitualFailure;
import com.example.enchantmentresistance.ritual.RitualOrders;
import com.example.enchantmentresistance.ritual.RitualRecord;
import com.example.enchantmentresistance.ritual.RitualType;
import com.example.enchantmentresistance.ritual.SuccessChance;
import com.example.enchantmentresistance.ritual.VillageKnowledge;
import net.minecraft.world.ContainerHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 讲台：图书馆状态（登记、知识等级、积累进度、书架统计）+ 委托板。
 *
 * <p>状态存在方块实体自己的存档字段里，客机靠原版方块实体的同步包拿到。
 * 委托数据以「渲染好的文字 + 成本串 + 产物编码」存下来，方便同步和存档。
 */
@Mixin(LecternBlockEntity.class)
public abstract class LecternBlockEntityMixin implements LecternLibrary, LecternBoard,
        com.example.enchantmentresistance.menu.LecternInventory, ForcedChunkOwner {

    /** 调试用：忽略书架规模，直接把有效等级顶起来（不存盘）。 */
    /** 上次跑委托刷新计时的时间，用来在没规模时把计时暂停（不存盘）。 */
    @Unique
    private long enchantmentResistance$boardTick;


    @Unique
    private com.example.enchantmentresistance.menu.EnchantSlots enchantmentResistance$inventory;



    @Unique
    private boolean enchantmentResistance$boardPage;

    @Unique
    private com.example.enchantmentresistance.ritual.PendingRituals enchantmentResistance$pending;

    @Unique
    private com.example.enchantmentresistance.ritual.LibraryState enchantmentResistance$library;

    @Unique
    private com.example.enchantmentresistance.ritual.CommissionBoardState enchantmentResistance$board;

    /** 仪式进行期间对讲台区块持有的强制加载租约。 */
    @Unique
    private boolean enchantmentResistance$ownsForcedChunk;

    @Unique
    private boolean enchantmentResistance$forceLeaseActive;

    /** 失败后等玩家回村再说的台词（存在讲台里，回来时 ticker 发）。 */
    @Unique
    private String enchantmentResistance$noticeOwner = "";

    @Unique
    private String enchantmentResistance$noticeText = "";

    @Unique
    private static final double enchantmentResistance$NOTICE_RADIUS = 64.0;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void enchantmentResistance$initArrays(BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                    CallbackInfo ci) {
        this.enchantmentResistance$board = new com.example.enchantmentresistance.ritual.CommissionBoardState();
        this.enchantmentResistance$inventory = new com.example.enchantmentresistance.menu.EnchantSlots(
                (BlockEntity) (Object) this, 9);
        this.enchantmentResistance$pending = new com.example.enchantmentresistance.ritual.PendingRituals();
        this.enchantmentResistance$library = new com.example.enchantmentresistance.ritual.LibraryState();
        this.enchantmentResistance$boardPage = false;
        this.enchantmentResistance$noticeOwner = "";
        this.enchantmentResistance$noticeText = "";
    }



    // ---------------------------------------------------------------- 图书馆

    @Override
    public boolean enchantmentResistance$registered() {
        return this.enchantmentResistance$library.registered;
    }

    @Override
    public int enchantmentResistance$level() {
        return enchantmentResistance$effectiveLevel();
    }

    /** 有效知识等级 = min(存下来的等级, 书架能撑到的等级)。书架拆了不会掉进度，但会失去等级。 */
    @Unique
    private int enchantmentResistance$effectiveLevel() {
        return LibraryScale.effectiveLevel(this.enchantmentResistance$library.level, this.enchantmentResistance$library.shelves,
                this.enchantmentResistance$library.scaleOverride);
    }

    @Override
    public long enchantmentResistance$accumulated() {
        return this.enchantmentResistance$library.accumulated;
    }

    @Override
    public int enchantmentResistance$shelves() {
        return this.enchantmentResistance$library.shelves;
    }

    @Override
    public boolean enchantmentResistance$registerFailed() {
        return this.enchantmentResistance$library.failed;
    }

    @Override
    public void enchantmentResistance$tickAndSync(ServerLevel level, BlockPos pos) {
        this.enchantmentResistance$library.shelves = countShelves(level, pos);
        if (this.enchantmentResistance$library.registered) {
            VillageKnowledge knowledge = VillageKnowledge.of(this.enchantmentResistance$library.level,
                    this.enchantmentResistance$library.accumulated, this.enchantmentResistance$library.lastTick);
            knowledge.advanceTo(level.getGameTime(), this.enchantmentResistance$library.shelves);
            this.enchantmentResistance$library.level = knowledge.level();
            this.enchantmentResistance$library.accumulated = knowledge.accumulatedTicks();
            this.enchantmentResistance$library.lastTick = level.getGameTime();
            tickBoard(level, pos);
        }
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        level.sendBlockUpdated(pos, self.getBlockState(), self.getBlockState(), 3);
    }

    @Override
    public void enchantmentResistance$resolveNow(ServerLevel level, BlockPos pos) {
        for (int i = 0; i < this.enchantmentResistance$pending.finish.length; i++) {
            if (this.enchantmentResistance$pending.finish[i] > 0) {
                this.enchantmentResistance$pending.finish[i] = 1;
            }
        }
        // 把"下一条委托出现"的时间也拨到过去：下一 tick 刷新出一条新委托
        this.enchantmentResistance$board.boardRefresh = 1;
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        level.sendBlockUpdated(pos, self.getBlockState(), self.getBlockState(), 3);
    }

    @Override
    public void enchantmentResistance$skipDays(ServerLevel level, BlockPos pos, int days) {
        this.enchantmentResistance$library.lastTick -= (long) days * CommissionBoard.DAY_TICKS;
        this.enchantmentResistance$tickAndSync(level, pos);
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        level.sendBlockUpdated(pos, self.getBlockState(), self.getBlockState(), 3);
    }

    @Override
    public void enchantmentResistance$setKnowledge(ServerLevel level, BlockPos pos, int knowledgeLevel) {
        this.enchantmentResistance$library.level = Math.max(1, Math.min(5, knowledgeLevel));
        this.enchantmentResistance$library.scaleOverride = this.enchantmentResistance$library.level;
        this.enchantmentResistance$library.accumulated = 0;
        this.enchantmentResistance$library.lastTick = level.getGameTime();
        if (this.enchantmentResistance$library.registered) {
            LibraryRegistries.of(level).setLevelAt(pos.getX(), pos.getZ(), this.enchantmentResistance$library.level,
                    level.getGameTime());
            LibraryRegistries.markDirty(level);
        }
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        level.sendBlockUpdated(pos, self.getBlockState(), self.getBlockState(), 3);
    }

    @Override
    public void enchantmentResistance$register(ServerLevel level, BlockPos pos) {
        if (this.enchantmentResistance$library.registered) {
            return;
        }
        LibraryRegistry.Result result = LibraryRegistries.of(level)
                .register(pos.getX(), pos.getZ(), VillageKnowledge.fresh(level.getGameTime()));
        if (result == LibraryRegistry.Result.CREATED) {
            this.enchantmentResistance$library.registered = true;
            this.enchantmentResistance$library.level = 1;
            this.enchantmentResistance$library.accumulated = 0;
            this.enchantmentResistance$library.lastTick = level.getGameTime();
            this.enchantmentResistance$library.failed = false;
            LibraryRegistries.markDirty(level);
            tickBoard(level, pos);
        } else {
            this.enchantmentResistance$library.failed = true;
        }
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        level.sendBlockUpdated(pos, self.getBlockState(), self.getBlockState(), 3);
    }

    /** 水平 ±23、垂直 −6..+16（47×23×47）里的书架数；智识书架一个顶仨。 */
    @Unique
    private static int countShelves(Level level, BlockPos center) {
        int count = 0;
        for (int dx = -23; dx <= 23; dx++) {
            for (int dy = -6; dy <= 16; dy++) {
                for (int dz = -23; dz <= 23; dz++) {
                    var state = level.getBlockState(center.offset(dx, dy, dz));
                    if (state.is(net.minecraft.tags.BlockTags.ENCHANTMENT_POWER_PROVIDER)) {
                        count += state.getBlock()
                                instanceof com.example.enchantmentresistance.block.KnowledgeBookshelfBlock ? 3 : 1;
                    }
                }
            }
        }
        return count;
    }

    // ---------------------------------------------------------------- 委托板

    @Override
    public String enchantmentResistance$rowResult(int row) {
        return row >= 0 && row < 4 ? this.enchantmentResistance$board.rowResult[row] : "";
    }

    @Override
    public String enchantmentResistance$rowNeed(int row) {
        return row >= 0 && row < 4 ? this.enchantmentResistance$board.rowNeed[row] : "";
    }

    @Override
    public int enchantmentResistance$rowTier(int row) {
        return row >= 0 && row < 4 ? this.enchantmentResistance$board.rowTier[row] : 0;
    }

    @Override
    public String enchantmentResistance$rowCost(int row) {
        return row >= 0 && row < 4 ? this.enchantmentResistance$board.rowCost[row] : "";
    }

    @Override
    public void enchantmentResistance$setBoardPage(boolean boardPage) {
        this.enchantmentResistance$boardPage = boardPage;
        ((BlockEntity) (Object) this).setChanged();
    }

    @Override
    public String enchantmentResistance$record(int index) {
        return index >= 0 && index < 5 ? this.enchantmentResistance$board.recordLines[index] : "";
    }

    @Override
    public net.minecraft.world.Container enchantmentResistance$inventory() {
        return this.enchantmentResistance$inventory;
    }

    /** 重做状态：0 可重做 / 1 过于昂贵（某种材料超一组）/ 2 不可再演（次数到顶）。 */
    @Override
    public int enchantmentResistance$recordStatus(int index) {
        if (index < 0 || index >= 5 || this.enchantmentResistance$board.recordProduct[index].isEmpty()) {
            return 2;
        }
        if (this.enchantmentResistance$board.recordRedo[index] >= RitualRecord.MAX_REDOS) {
            return 2;
        }
        float multiplier = (float) Math.pow(RitualRecord.REDO_MULTIPLIER,
                this.enchantmentResistance$board.recordRedo[index] + 1);
        if (tooHeavy(parseCost(this.enchantmentResistance$board.recordCost[index]).scale(multiplier))) {
            return 1;
        }
        return 0;
    }

    /** 重做一条记录：材料 ×1.5^(重做次数+1)，成功率 +5%/次，最多 4 次。 */
    @Override
    public boolean enchantmentResistance$redo(ServerPlayer player, int index) {
        if (index < 0 || index >= 5 || this.enchantmentResistance$board.recordProduct[index].isEmpty()) {
            return false;
        }
        if (this.enchantmentResistance$board.recordRedo[index] >= RitualRecord.MAX_REDOS) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.cannot_redo"));
            return false;
        }
        if (this.enchantmentResistance$recordStatus(index) == 1) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.too_expensive"));
            return false;
        }
        if (this.enchantmentResistance$pendingCount() > 0) {
            return false;
        }
        String[] redoParts = this.enchantmentResistance$board.recordLines[index].split("\\|", 2);
        int redoTier = redoParts.length > 0 ? safeInt(redoParts[0]) : 0;
        if (redoTier > CommissionBoard.maxRitualTier(enchantmentResistance$effectiveLevel())) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.library_too_small"));
            return false;
        }
        if (!enchantmentResistance$claimedByLibrarian((ServerLevel) player.level(),
                ((BlockEntity) (Object) this).getBlockPos())) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.librarian_required"));
            return false;
        }
        int redo = this.enchantmentResistance$board.recordRedo[index];
        float multiplier = (float) Math.pow(RitualRecord.REDO_MULTIPLIER, redo + 1);
        RitualCost.Plan scaled = parseCost(this.enchantmentResistance$board.recordCost[index]).scale(multiplier);
        int[] chosen = chooseGroups(scaled);
        if (chosen == null) {
            player.sendSystemMessage(shortfallComponent(scaled));
            return false;
        }
        payGroups(scaled, chosen);
        String[] line = this.enchantmentResistance$board.recordLines[index].split("\\|", 3);
        int pend = 0;
        this.enchantmentResistance$pending.finish[pend] = player.level().getGameTime() + CommissionBoard.REFRESH_INTERVAL;
        this.enchantmentResistance$pending.product[pend] = this.enchantmentResistance$board.recordProduct[index];
        this.enchantmentResistance$pending.result[pend] = line.length > 1 ? line[1] : "";
        this.enchantmentResistance$pending.tier[pend] = line.length > 0 ? safeInt(line[0]) : 0;
        this.enchantmentResistance$pending.cost[pend] = this.enchantmentResistance$board.recordCost[index];
        this.enchantmentResistance$pending.redo[pend] = redo + 1;
        this.enchantmentResistance$pending.record[pend] = false;
        this.enchantmentResistance$board.recordRedo[index] = redo + 1;
        player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.redo_started"));
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        if (player.level() instanceof ServerLevel server) {
            server.sendBlockUpdated(self.getBlockPos(), self.getBlockState(),
                    self.getBlockState(), 3);
        }
        return true;
    }

    @Unique
    private static int safeInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            return 0;
        }
    }

    @Override
    public boolean enchantmentResistance$reject(int row) {
        if (row < 0 || row >= 4 || this.enchantmentResistance$board.rowResult[row].isEmpty()) {
            return false;
        }
        this.enchantmentResistance$board.rowResult[row] = "";
        this.enchantmentResistance$board.rowNeed[row] = "";
        this.enchantmentResistance$board.rowCost[row] = "";
        this.enchantmentResistance$board.rowProduct[row] = "";
        this.enchantmentResistance$board.rowWeather[row] = "";
        this.enchantmentResistance$board.rowTier[row] = 0;
        refillRow(row);
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        if (self.getLevel() instanceof ServerLevel server) {
            server.sendBlockUpdated(self.getBlockPos(), self.getBlockState(),
                    self.getBlockState(), 3);
        }
        return true;
    }

    /** 测试/调试：立刻补一条委托。 */
    public void enchantmentResistance$debugFill() {
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() instanceof ServerLevel level && this.enchantmentResistance$library.registered) {
            produceOne(level, self.getBlockPos());
        }
    }

    @Override
    public String enchantmentResistance$rowWeather(int row) {
        return row >= 0 && row < 4 ? this.enchantmentResistance$board.rowWeather[row] : "";
    }

    @Override
    public long enchantmentResistance$pendingFinish() {
        long earliest = 0;
        for (long finish : this.enchantmentResistance$pending.finish) {
            if (finish > 0 && (earliest == 0 || finish < earliest)) {
                earliest = finish;
            }
        }
        return earliest;
    }

    @Override
    public int enchantmentResistance$pendingCount() {
        int count = 0;
        for (long finish : this.enchantmentResistance$pending.finish) {
            if (finish > 0) {
                count++;
            }
        }
        return count;
    }

    @Override
    public String enchantmentResistance$pendingResult() {
        long earliest = Long.MAX_VALUE;
        String result = "";
        for (int i = 0; i < 3; i++) {
            if (this.enchantmentResistance$pending.finish[i] > 0 && this.enchantmentResistance$pending.finish[i] < earliest) {
                earliest = this.enchantmentResistance$pending.finish[i];
                result = this.enchantmentResistance$pending.result[i];
            }
        }
        return result;
    }

    /** 固定 2 天加一条；板满就进「讲台内部」缓存（最多一条）。 */
    @Unique
    private void tickBoard(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        if (this.enchantmentResistance$boardTick == 0) {
            this.enchantmentResistance$boardTick = now;
        }
        long delta = now - this.enchantmentResistance$boardTick;
        this.enchantmentResistance$boardTick = now;
        if (this.enchantmentResistance$board.boardRefresh == 0) {
            this.enchantmentResistance$board.boardRefresh = now + CommissionBoard.REFRESH_INTERVAL;
            return;
        }
        // 书架撑不起图书馆：连委托都不该刷，计时暂停（进度不丢，补回书架继续）
        if (enchantmentResistance$effectiveLevel() <= 0) {
            this.enchantmentResistance$board.boardRefresh += Math.max(0, delta);
            return;
        }
        int guard = 0;
        while (now >= this.enchantmentResistance$board.boardRefresh && guard++ < 64) {
            this.enchantmentResistance$board.boardRefresh += CommissionBoard.REFRESH_INTERVAL;
            produceOne(level, pos);
        }
    }

    /** 加一条：先补板上的空位，满了就进缓存。 */
    @Unique
    private void produceOne(ServerLevel level, BlockPos pos) {
        int slots = Math.min(4, CommissionBoard.slotCount(enchantmentResistance$effectiveLevel()));
        int row = -1;
        for (int i = 0; i < slots; i++) {
            if (this.enchantmentResistance$board.rowResult[i].isEmpty()) {
                row = i;
                break;
            }
        }
        Random random = new Random(level.getRandom().nextLong());
        if (row >= 0) {
            CommissionData data = rollCommission(level, pos, row, random);
            if (data != null) {
                applyRow(row, data);
            }
        } else if (this.enchantmentResistance$board.pending.size() < CommissionBoard.MAX_PENDING) {
            CommissionData data = rollCommission(level, pos, random.nextInt(Math.max(1, slots)), random);
            if (data != null) {
                this.enchantmentResistance$board.pending.add(data);
            }
        }
    }

    /** 板上空出位置时，缓存那条立刻顶上。 */
    @Unique
    private void refillRow(int row) {
        if (!this.enchantmentResistance$board.pending.isEmpty()) {
            applyRow(row, this.enchantmentResistance$board.pending.remove(0));
        }
    }

    @Unique
    private void applyRow(int row, CommissionData data) {
        this.enchantmentResistance$board.rowResult[row] = data.result();
        this.enchantmentResistance$board.rowNeed[row] = data.need();
        this.enchantmentResistance$board.rowCost[row] = data.cost();
        this.enchantmentResistance$board.rowProduct[row] = data.product();
        this.enchantmentResistance$board.rowWeather[row] = data.weather();
        this.enchantmentResistance$board.rowTier[row] = data.tier();
        this.enchantmentResistance$board.rowCount[row] = data.count();
    }

    /** 按槽位掷一条委托：0 号是保底最高档，其余是低阶槽。 */
    @Unique
    private CommissionData rollCommission(ServerLevel level, BlockPos pos, int index, Random random) {
        int topTier = CommissionBoard.maxRitualTier(enchantmentResistance$effectiveLevel());
        int tier;
        if (index == CommissionBoard.guaranteedSlotIndex() || topTier <= 1) {
            tier = topTier;
        } else {
            // 非保底槽：50% 当前最高，另外 50% 由更低等级平分
            tier = random.nextFloat() < 0.5F ? topTier : 1 + random.nextInt(topTier - 1);
        }
        RitualDefinition definition = CommissionBoard.rollOfTier(random, tier);
        RitualOrders.Order order = null;
        for (int attempt = 0; attempt < 8 && order == null; attempt++) {
            order = RitualOrders.roll(random, definition);
        }
        if (order == null) {
            return null;
        }
        int count = 1;
        for (RitualDefinition.Required required : order.essentials()) {
            if (required.itemId().equals("golden_apple")) {
                count = required.count();
            }
        }
        String[] concrete = concreteProduct(random, level, definition.product(), count);
        var tableBiome = com.example.enchantmentresistance.enchant.DominantBiome.of(level,
                new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4), pos.getY());
        com.example.enchantmentresistance.ritual.WeatherAffinity weather =
                com.example.enchantmentresistance.ritual.WeatherAffinity.roll(random,
                        tableBiome.value().hasPrecipitation(),
                        tableBiome.value().coldEnoughToSnow(pos, level.getSeaLevel()));
        String weatherCode = (weather.affinity() == null ? "" : weather.affinity().name())
                + "|" + (weather.fear() == null ? "" : weather.fear().name());
        RitualCost.Plan plan = RitualCost.withAlternatives(random, order, enchantmentResistance$effectiveLevel());
        return new CommissionData(concrete[0], formatCost(plan), encodeCost(plan), concrete[1],
                weatherCode, definition.tier(), count);
    }

    @Unique
    private static int productIndex(RitualDefinition definition) {
        RitualType.ProductOption[] options = definition.type().products();
        for (int i = 0; i < options.length; i++) {
            if (options[i] == definition.product()) {
                return i;
            }
        }
        return 0;
    }

    @Unique
    private static String encodeCost(RitualCost.Plan cost) {
        return cost.encode();
    }

    @Unique
    private static RitualCost.Plan parseCost(String encoded) {
        return RitualCost.parse(encoded);
    }

    @Unique
    private static String formatCost(RitualCost.Plan cost) {
        return cost.format(LecternBlockEntityMixin::itemName);
    }

    /** 每组挑一个付得起的写法；有一组一种都付不起就返回 null。 */
    @Unique
    private int[] chooseGroups(RitualCost.Plan plan) {
        return RitualCost.choose(plan, this::countInInventory);
    }

    @Unique
    private Component shortfallComponent(RitualCost.Plan plan) {
        return RitualCost.shortfallComponent(plan, this::countInInventory,
                LecternBlockEntityMixin::itemNameComponent);
    }

    @Unique
    private static Component itemNameComponent(String id) {
        if ("#minecraft:wool".equals(id)) {
            return Component.translatable("gui.enchantment_resistance.ritual.wool");
        }
        if (id.startsWith("#")) {
            return Component.literal(id.substring(1));
        }
        Item item = itemOf(id);
        return item == Items.AIR ? Component.literal(id) : new ItemStack(item).getHoverName();
    }

    @Unique
    private void payGroups(RitualCost.Plan plan, int[] chosen) {
        for (int g = 0; g < chosen.length; g++) {
            RitualCost.Option option = plan.groups().get(g).options().get(chosen[g]);
            removeFromInventory(option.itemId(), option.count());
        }
    }

    /** 重做后任何一种写法都超过一组才算「过于昂贵」。 */
    @Unique
    private static boolean tooHeavy(RitualCost.Plan plan) {
        for (RitualCost.Group group : plan.groups()) {
            boolean allTooHeavy = true;
            for (RitualCost.Option option : group.options()) {
                Item item = itemOf(option.itemId());
                int max = item == Items.AIR ? 64 : new ItemStack(item).getMaxStackSize();
                if (option.count() <= max) {
                    allTooHeavy = false;
                    break;
                }
            }
            if (allTooHeavy) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static Item itemOf(String id) {
        Identifier identifier = id.contains(":") ? Identifier.tryParse(id) : Identifier.withDefaultNamespace(id);
        if (identifier == null) {
            return Items.AIR;
        }
        return BuiltInRegistries.ITEM.get(identifier).map(ref -> ref.value()).orElse(Items.AIR);
    }

    @Unique
    private static String itemName(String id) {
        if ("#minecraft:wool".equals(id)) {
            return "gui.enchantment_resistance.ritual.wool";
        }
        if (id.startsWith("#")) {
            return id.substring(1);
        }
        Item item = itemOf(id);
        return item == Items.AIR ? id : new ItemStack(item).getHoverName().getString();
    }

    /** 客机点「委托」：交材料、开始计时。 */
    public boolean enchantmentResistance$accept(ServerPlayer player, int row) {
        if (!this.enchantmentResistance$library.registered || row < 0 || row >= 4 || this.enchantmentResistance$board.rowResult[row].isEmpty()) {
            return false;
        }
        // 仪式一次只能进行一场
        if (this.enchantmentResistance$pendingCount() > 0) {
            return false;
        }
        // 只有被认领的讲台（注册表里这一格就是图书馆）才能接委托
        BlockPos selfPos = ((BlockEntity) (Object) this).getBlockPos();
        boolean claimed = false;
        if (player.level() instanceof ServerLevel server) {
            for (LibraryRegistry.Library library : LibraryRegistries.of(server).libraries()) {
                if (library.x() == selfPos.getX() && library.z() == selfPos.getZ()) {
                    claimed = true;
                    break;
                }
            }
        }
        if (!claimed) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.not_registered"));
            return false;
        }
        // 仪式必须由村民把讲台当工作方块（图书管理员）才能进行
        if (!enchantmentResistance$claimedByLibrarian((ServerLevel) player.level(), selfPos)) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.librarian_required"));
            return false;
        }
        // 书架规模撑不起这一档：拆了书架就得先补回来
        if (this.enchantmentResistance$board.rowTier[row] > CommissionBoard.maxRitualTier(enchantmentResistance$effectiveLevel())) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.library_too_small"));
            return false;
        }
        int pendingSlot = 0;
        RitualCost.Plan cost = parseCost(this.enchantmentResistance$board.rowCost[row]);
        int[] chosen = chooseGroups(cost);
        if (chosen == null) {
            player.sendSystemMessage(shortfallComponent(cost));
            return false;
        }
        payGroups(cost, chosen);
        long now = player.level().getGameTime();
        this.enchantmentResistance$pending.finish[pendingSlot] = now + CommissionBoard.REFRESH_INTERVAL;
        this.enchantmentResistance$pending.product[pendingSlot] = this.enchantmentResistance$board.rowProduct[row] + "|"
                + this.enchantmentResistance$board.rowWeather[row] + "|" + this.enchantmentResistance$board.rowTier[row];
        this.enchantmentResistance$pending.result[pendingSlot] = this.enchantmentResistance$board.rowResult[row];
        this.enchantmentResistance$pending.tier[pendingSlot] = this.enchantmentResistance$board.rowTier[row];
        this.enchantmentResistance$pending.cost[pendingSlot] = this.enchantmentResistance$board.rowCost[row];
        this.enchantmentResistance$pending.redo[pendingSlot] = 0;
        this.enchantmentResistance$pending.owner[pendingSlot] = player.getUUID().toString();
        // 额外放一本书与笔，才会把这次仪式记进仪式记录
        this.enchantmentResistance$pending.record[pendingSlot] = takeOne(Items.WRITABLE_BOOK);
        // 仪式期间强制加载讲台区块，让到点提醒不依赖玩家是否在附近
        if (player.level() instanceof ServerLevel server) {
            this.enchantmentResistance$ownsForcedChunk = ChunkForceLeases.acquire(server, selfPos);
            this.enchantmentResistance$forceLeaseActive = true;
        }
        this.enchantmentResistance$board.rowResult[row] = "";
        this.enchantmentResistance$board.rowNeed[row] = "";
        this.enchantmentResistance$board.rowCost[row] = "";
        this.enchantmentResistance$board.rowProduct[row] = "";
        this.enchantmentResistance$board.rowTier[row] = 0;
        refillRow(row);
        player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.commission_queued"));
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        if (player.level() instanceof ServerLevel server) {
            server.sendBlockUpdated(self.getBlockPos(), self.getBlockState(),
                    self.getBlockState(), 3);
        }
        return true;
    }

    @Unique
    private int countInInventory(String id) {
        int total = 0;
        for (int i = 0; i < this.enchantmentResistance$inventory.getContainerSize(); i++) {
            ItemStack stack = this.enchantmentResistance$inventory.getItem(i);
            if (matches(id, stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @Unique
    private void removeFromInventory(String id, int amount) {
        int left = amount;
        for (int i = 0; i < this.enchantmentResistance$inventory.getContainerSize() && left > 0; i++) {
            ItemStack stack = this.enchantmentResistance$inventory.getItem(i);
            if (!matches(id, stack)) {
                continue;
            }
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
    }

    /** 从讲台物品栏里拿一件指定物品（书与笔）。 */
    @Unique
    private boolean takeOne(Item item) {
        for (int i = 0; i < this.enchantmentResistance$inventory.getContainerSize(); i++) {
            ItemStack stack = this.enchantmentResistance$inventory.getItem(i);
            if (!stack.isEmpty() && stack.is(item)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean matches(String id, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (id.startsWith("#")) {
            Identifier tagId = Identifier.tryParse(id.substring(1));
            return tagId != null && stack.is(TagKey.create(Registries.ITEM, tagId));
        }
        return idOf(stack).equals(id.contains(":") ? id : "minecraft:" + id);
    }

    @Unique
    private static String idOf(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    /** 有没有村民把这座讲台当作工作方块（图书管理员）。 */
    @Unique
    private static boolean enchantmentResistance$claimedByLibrarian(ServerLevel level, BlockPos pos) {
        var box = net.minecraft.world.phys.AABB.ofSize(
                net.minecraft.world.phys.Vec3.atCenterOf(pos), 257.0, 257.0, 257.0);
        for (var villager : level.getEntitiesOfClass(
                net.minecraft.world.entity.npc.villager.Villager.class, box)) {
            var site = villager.getBrain().getMemory(
                    net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE);
            if (site.isPresent() && site.get().pos().equals(pos)) {
                return true;
            }
        }
        return false;
    }

    /** 打开讲台时补算：只处理到点时没能结算的（离线 / 区块没加载）。 */
    @Unique
    private void resolvePending(ServerPlayer player, ServerLevel level) {
        boolean changed = false;
        for (int slot = 0; slot < 3; slot++) {
            if (!pendingReady(slot, level)) {
                continue;
            }
            String owner = this.enchantmentResistance$pending.owner[slot];
            if (!owner.isEmpty() && !owner.equals(player.getUUID().toString())) {
                continue;
            }
            resolveSlot(player, level, slot, new Random(level.getRandom().nextLong()), false);
            changed = true;
        }
        if (changed) {
            markBoardChanged(level);
        }
    }

    /** 到点直接结算：接单人在线时由强制加载的讲台区块触发。 */
    @Override
    public void enchantmentResistance$tickPending(ServerLevel level, BlockPos pos) {
        // 失败台词：玩家回到村口（讲台 64 格内）再说
        if (this.enchantmentResistance$noticeText != null && !this.enchantmentResistance$noticeText.isEmpty()
                && this.enchantmentResistance$noticeOwner != null) {
            ServerPlayer noticePlayer = null;
            try {
                noticePlayer = level.getServer().getPlayerList().getPlayer(
                        java.util.UUID.fromString(this.enchantmentResistance$noticeOwner));
            } catch (IllegalArgumentException ignored) {
            }
            if (noticePlayer != null && noticePlayer.level() == level
                    && noticePlayer.blockPosition().distSqr(pos) <= enchantmentResistance$NOTICE_RADIUS * enchantmentResistance$NOTICE_RADIUS) {
                String notice = switch (this.enchantmentResistance$noticeText) {
                    case "很抱歉，仪式失败了……我们什么也没保住" -> "gui.enchantment_resistance.ritual.failure.nothing";
                    case "很抱歉，仪式失败了……我们也不知道这结果是个什么东西" -> "gui.enchantment_resistance.ritual.failure.deviation";
                    case "很抱歉，仪式失败了……这东西我们不敢碰，你自己看吧" -> "gui.enchantment_resistance.ritual.failure.cursed";
                    default -> this.enchantmentResistance$noticeText;
                };
                noticePlayer.sendSystemMessage(notice.startsWith("gui.enchantment_resistance.")
                        ? Component.translatable(notice) : Component.literal(notice));
                this.enchantmentResistance$noticeOwner = "";
                this.enchantmentResistance$noticeText = "";
                ((BlockEntity) (Object) this).setChanged();
            }
        }
        boolean changed = false;
        for (int slot = 0; slot < 3; slot++) {
            if (!pendingReady(slot, level)) {
                continue;
            }
            String owner = this.enchantmentResistance$pending.owner[slot];
            if (owner.isEmpty()) {
                continue; // 旧存档：留给打开时补算
            }
            ServerPlayer player;
            try {
                player = level.getServer().getPlayerList().getPlayer(java.util.UUID.fromString(owner));
            } catch (IllegalArgumentException ignored) {
                player = null;
            }
            if (player == null) {
                continue;
            }
            resolveSlot(player, level, slot, new Random(level.getRandom().nextLong()), true);
            changed = true;
        }
        if (changed) {
            markBoardChanged(level);
        }
    }

    @Unique
    private boolean pendingReady(int slot, ServerLevel level) {
        return this.enchantmentResistance$pending.finish[slot] > 0
                && level.getGameTime() >= this.enchantmentResistance$pending.finish[slot];
    }

    @Unique
    private void markBoardChanged(ServerLevel level) {
        BlockEntity self = (BlockEntity) (Object) this;
        self.setChanged();
        level.sendBlockUpdated(self.getBlockPos(), self.getBlockState(),
                self.getBlockState(), 3);
    }

    /** 结算一个槽位；notify 只在“到点直接结算”时发消息，打开补算不发。 */
    @Unique
    private void resolveSlot(ServerPlayer player, ServerLevel level, int slot,
                             Random random, boolean notify) {
        String[] parts = this.enchantmentResistance$pending.product[slot].split("\\|");
        String kind = parts.length > 0 ? parts[0] : "";
        int metadataOffset = "enchant".equals(kind) ? 3 : 2;
        com.example.enchantmentresistance.ritual.WeatherType affinity = weatherOf(parts, metadataOffset);
        com.example.enchantmentresistance.ritual.WeatherType fear = weatherOf(parts, metadataOffset + 1);
        com.example.enchantmentresistance.ritual.WeatherType current = currentWeather(level,
                ((BlockEntity) (Object) this).getBlockPos());
        float delta = 0f;
        if (affinity != null && affinity == current) {
            delta += SuccessChance.WEATHER_AFFINITY;
        }
        if (fear != null && fear == current) {
            delta += SuccessChance.WEATHER_FEAR;
        }
        float chance = SuccessChance.total(enchantmentResistance$effectiveLevel(),
                this.enchantmentResistance$pending.redo[slot], delta);
        boolean success = SuccessChance.roll(random, chance);
        String failureLine = "";
        if (success) {
            giveConcrete(player, level, parts, random);
            com.example.enchantmentresistance.Advancements.award(player, "first_ritual");
            if (fear != null && fear == current) {
                com.example.enchantmentresistance.Advancements.award(player, "feared_weather");
            }
        } else {
            com.example.enchantmentresistance.Advancements.award(player, "failed_ritual");
            int productLevel = "enchant".equals(kind) && parts.length > 2 ? safeInt(parts[2]) : 1;
            RitualFailure.Result result = RitualFailure.roll(random, syntheticOption(kind, productLevel));
            failureLine = RitualFailure.villagerLine(result.kind());
            if (result.kind() == RitualFailure.Kind.CURSED_BOOK
                    || result.kind() == RitualFailure.Kind.CURSED_ITEM) {
                for (RitualFailure.Item item : result.items()) {
                    Item output = itemOf(item.itemId());
                    if (output == Items.AIR) {
                        continue;
                    }
                    ItemStack stack = new ItemStack(output, Math.max(1, item.count()));
                    Holder<net.minecraft.world.item.enchantment.Enchantment> curse =
                            randomRitualCurse(level, stack, random);
                    if (curse != null) {
                        if (stack.is(Items.ENCHANTED_BOOK)) {
                            net.minecraft.world.item.enchantment.ItemEnchantments.Mutable stored =
                                    new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                                            net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                            stored.set(curse, 1);
                            stack.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                                    stored.toImmutable());
                        } else {
                            stack.enchant(curse, 1);
                        }
                    }
                    storeStack(stack);
                }
            } else {
                for (RitualFailure.Item item : result.items()) {
                    if ("enchanted_book".equals(item.itemId())) {
                        storeStack(enchantmentResistance$randomEnchantedBook(level, productLevel, random));
                    } else {
                        storeItem(item.itemId(), item.count());
                    }
                }
            }
            // 失败返还辛苦费，其他材料不退
            int emeraldFee = parseCost(this.enchantmentResistance$pending.cost[slot])
                    .countOf("minecraft:emerald");
            if (emeraldFee > 0) {
                storeItem("minecraft:emerald", emeraldFee);
            }
        }
        if (notify) {
            player.sendSystemMessage(Component.translatable("gui.enchantment_resistance.ritual.finished"));
        }
        if (!failureLine.isEmpty()) {
            BlockPos selfPos = ((BlockEntity) (Object) this).getBlockPos();
            if (player.blockPosition().distSqr(selfPos) <= enchantmentResistance$NOTICE_RADIUS * enchantmentResistance$NOTICE_RADIUS) {
                player.sendSystemMessage(Component.translatable(failureLine));
            } else {
                String owner = this.enchantmentResistance$pending.owner[slot];
                this.enchantmentResistance$noticeOwner = owner == null || owner.isEmpty()
                        ? player.getUUID().toString() : owner;
                this.enchantmentResistance$noticeText = failureLine;
                ((BlockEntity) (Object) this).setChanged();
            }
        }
        if (this.enchantmentResistance$pending.record[slot]) {
            int tierIndex = metadataOffset + 2;
            String tier = parts.length > tierIndex ? parts[tierIndex] : "";
            String label = (this.enchantmentResistance$pending.result[slot] == null ? ""
                    : this.enchantmentResistance$pending.result[slot]) + (success ? "" : "·失败");
            for (int i = 4; i > 0; i--) {
                this.enchantmentResistance$board.recordLines[i] = this.enchantmentResistance$board.recordLines[i - 1];
                this.enchantmentResistance$board.recordProduct[i] = this.enchantmentResistance$board.recordProduct[i - 1];
                this.enchantmentResistance$board.recordCost[i] = this.enchantmentResistance$board.recordCost[i - 1];
                this.enchantmentResistance$board.recordRedo[i] = this.enchantmentResistance$board.recordRedo[i - 1];
            }
            this.enchantmentResistance$board.recordLines[0] = tier + "|" + label + "|"
                    + this.enchantmentResistance$pending.redo[slot]
                    + "|" + formatCost(parseCost(this.enchantmentResistance$pending.cost[slot]));
            this.enchantmentResistance$board.recordProduct[0] = this.enchantmentResistance$pending.product[slot];
            this.enchantmentResistance$board.recordCost[0] = this.enchantmentResistance$pending.cost[slot];
            this.enchantmentResistance$board.recordRedo[0] = this.enchantmentResistance$pending.redo[slot];
        }
        this.enchantmentResistance$pending.clear(slot);
        if (this.enchantmentResistance$forceLeaseActive) {
            ChunkForceLeases.release(level, ((BlockEntity) (Object) this).getBlockPos(),
                    this.enchantmentResistance$ownsForcedChunk);
            this.enchantmentResistance$forceLeaseActive = false;
            this.enchantmentResistance$ownsForcedChunk = false;
        }
    }
    @Unique
    private static com.example.enchantmentresistance.ritual.WeatherType weatherOf(String[] parts, int index) {
        if (index >= parts.length || parts[index].isEmpty()) {
            return null;
        }
        try {
            return com.example.enchantmentresistance.ritual.WeatherType.valueOf(parts[index]);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /** 当前天气：晴 / 雨（雪）/ 雷暴。 */
    @Unique
    private static com.example.enchantmentresistance.ritual.WeatherType currentWeather(ServerLevel level, BlockPos pos) {
        if (level.isThundering()) {
            return com.example.enchantmentresistance.ritual.WeatherType.THUNDER;
        }
        if (level.isRaining()) {
            return level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel())
                    ? com.example.enchantmentresistance.ritual.WeatherType.SNOW
                    : com.example.enchantmentresistance.ritual.WeatherType.RAIN;
        }
        return com.example.enchantmentresistance.ritual.WeatherType.CLEAR;
    }

    /** 宝藏档的附魔池：原版宝藏附魔 + 本模组的三件自制宝藏附魔。 */
    @Unique
    private static final List<String> TREASURE = List.of(
            "minecraft:mending", "minecraft:frost_walker",
            "minecraft:soul_speed", "minecraft:swift_sneak",
            "enchantment_resistance:amulet", "enchantment_resistance:second_wind", "enchantment_resistance:void_protection");

    /** 普通仪式产物里永远不出现的附魔：宝藏附魔 + 变体专属附魔。 */
    @Unique
    private static final List<String> RITUAL_EXCLUDED = List.of(
            "minecraft:mending", "minecraft:frost_walker",
            "minecraft:soul_speed", "minecraft:swift_sneak",
            "enchantment_resistance:deep_sea_strider", "enchantment_resistance:viet_cong", "enchantment_resistance:snow_walker");

    /** 生成一条具体成品：显示文字 + 编码。 */
    @Unique
    private static String[] concreteProduct(Random random, ServerLevel level,
                                            RitualType.ProductOption product, int count) {
        if (product.kind() == ProductKind.GOLDEN_APPLE) {
            return new String[]{"gui.enchantment_resistance.ritual.enchanted_golden_apple×" + count, "apple|" + count};
        }
        if (product.kind() == ProductKind.KNOWLEDGE_BOOK) {
            // 异界之书只从 1/2048 的野外战利品出，仪式不产
            List<Item> books = KnowledgeBooks.all().stream()
                    .filter(item -> item != KnowledgeBooks.get("otherworld"))
                    .toList();
            Item book = books.get(random.nextInt(books.size()));
            String key = book instanceof com.example.enchantmentresistance.item.KnowledgeBookItem knowledge
                    ? knowledge.key() : "";
            return new String[]{new ItemStack(book).getHoverName().getString() + "×1", "book|" + key};
        }
        String enchantmentId;
        int enchantmentLevel;
        String fixedId = switch (product.label()) {
            case "gui.enchantment_resistance.ritual.amulet" -> "enchantment_resistance:amulet";
            case "gui.enchantment_resistance.ritual.second_wind_iii", "gui.enchantment_resistance.ritual.second_wind_iv" -> "enchantment_resistance:second_wind";
            default -> null;
        };
        if (fixedId != null) {
            enchantmentId = fixedId;
            enchantmentLevel = product.label().endsWith("second_wind_iii") ? 3 : product.label().endsWith("second_wind_iv") ? 4 : 1;
        } else if (product.label().equals("gui.enchantment_resistance.ritual.treasure_enchantment")) {
            // 最高档宝藏：不含护符，二次呼吸出满级 V，其余宝藏 1 级
            List<String> pool = new ArrayList<>();
            for (String id : TREASURE) {
                if (!"enchantment_resistance:amulet".equals(id)) {
                    pool.add(id);
                }
            }
            enchantmentId = pool.get(random.nextInt(pool.size()));
            enchantmentLevel = "enchantment_resistance:second_wind".equals(enchantmentId) ? 5 : 1;
        } else {
            // 按产物档的原版上限分类过滤：V 档只出 V/IV，III 档只出 III；突破档另算
            List<String> allowed = new ArrayList<>();
            for (String id : enchantPool()) {
                int vanillaMax = vanillaMax(level, id);
                if (vanillaMax < product.minVanilla()) {
                    continue;
                }
                if (product.maxVanilla() > 0 && vanillaMax > product.maxVanilla()) {
                    continue;
                }
                allowed.add(id);
            }
            List<String> pool = allowed.isEmpty() ? enchantPool() : allowed;
            enchantmentId = pool.get(random.nextInt(pool.size()));
            int min = Math.max(1, product.minLevel());
            int max = Math.max(min, product.maxLevel());
            int rolled = min + random.nextInt(max - min + 1);
            // 非突破档钳到该附魔的原版上限；突破档才允许超过
            enchantmentLevel = product.breakthrough() ? rolled : Math.min(rolled, vanillaMax(level, enchantmentId));
        }
        String name = enchantName(level, enchantmentId);
        return new String[]{name + roman(enchantmentLevel) + "附魔书×1",
                "enchant|" + enchantmentId + "|" + enchantmentLevel};
    }

    @Unique
    private static int vanillaMax(ServerLevel level, String id) {
        var holder = PlanGenerator.find(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), id);
        return holder == null ? 1 : holder.value().getMaxLevel();
    }

    @Unique
    private static List<String> enchantPool() {
        List<String> pool = new ArrayList<>();
        for (String key : List.of("ocean", "forest", "winter", "desert", "badlands", "nether", "end",
                "otherworld", "deepsea", "jungle", "extremecold")) {
            for (String id : KnowledgeBookLines.of(key)) {
                if (!pool.contains(id) && !RITUAL_EXCLUDED.contains(id)) {
                    pool.add(id);
                }
            }
        }
        return pool;
    }

    @Unique
    private static String enchantName(ServerLevel level, String id) {
        var holder = PlanGenerator.find(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), id);
        return holder == null ? id : holder.value().description().getString();
    }

    @Unique
    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            default -> String.valueOf(level);
        };
    }

    /** 把具体成品发给玩家。 */
    @Unique
    private void giveConcrete(ServerPlayer player, ServerLevel level, String[] parts,
                              Random random) {
        switch (parts[0]) {
            case "apple" -> storeItem("enchanted_golden_apple",
                    parts.length > 1 ? Integer.parseInt(parts[1]) : 1);
            case "book" -> {
                Item item = KnowledgeBooks.get(parts.length > 1 ? parts[1] : "");
                if (item != null) {
                    storeStack(new ItemStack(item));
                }
            }
            case "enchant" -> {
                var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var holder = PlanGenerator.find(lookup, parts[1]);
                if (holder != null) {
                    ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
                    int enchantmentLevel = Math.max(1, Integer.parseInt(parts[2]));
                    // 附魔书的附魔存 STORED_ENCHANTMENTS，铁砧才认
                    net.minecraft.world.item.enchantment.ItemEnchantments.Mutable mutable =
                            new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                                    net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    mutable.set(holder, enchantmentLevel);
                    book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                            mutable.toImmutable());
                    // 仪式出的突破书：它的突破上限可以传给装备（普通书不行）
                    if (enchantmentLevel > holder.value().getMaxLevel()) {
                        book.set(com.example.enchantmentresistance.enchant.ModComponents.RITUAL_BREAK, true);
                    }
                    storeStack(book);
                    // 「念念不忘……」只认经验修补
                    if ("minecraft:mending".equals(parts[1])) {
                        com.example.enchantmentresistance.Advancements.award(player, "treasure");
                    }
                }
            }
            default -> {
            }
        }
    }

    /** 失败产物的诅咒：附魔书可抽绑定/消失诅咒，装备只抽能作用于该物品的诅咒。 */
    @Unique
    private static Holder<net.minecraft.world.item.enchantment.Enchantment> randomRitualCurse(
            ServerLevel level, ItemStack stack, Random random) {
        var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        List<Holder<net.minecraft.world.item.enchantment.Enchantment>> candidates = new ArrayList<>();
        for (String id : List.of("minecraft:binding_curse", "minecraft:vanishing_curse")) {
            Holder<net.minecraft.world.item.enchantment.Enchantment> holder = PlanGenerator.find(lookup, id);
            if (holder != null && (stack.is(Items.ENCHANTED_BOOK) || holder.value().canEnchant(stack))) {
                candidates.add(holder);
            }
        }
        return candidates.isEmpty() ? null : candidates.get(random.nextInt(candidates.size()));
    }

    /** 失败判定只需要产物种类。 */
    @Unique
    private static RitualType.ProductOption syntheticOption(String kind, int level) {
        return switch (kind) {
            case "apple" -> RitualType.ProductOption.goldenApple();
            case "book" -> RitualType.ProductOption.knowledgeBook();
            default -> RitualType.ProductOption.enchant("gui.enchantment_resistance.ritual.enchanted_book", level, level);
        };
    }

    /** 偏差产物：随机附魔书，等级沿用订单。 */
    @Unique
    private static ItemStack enchantmentResistance$randomEnchantedBook(ServerLevel level, int bookLevel, Random random) {
        List<String> pool = enchantPool();
        String id = pool.get(random.nextInt(pool.size()));
        var holder = PlanGenerator.find(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), id);
        ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
        if (holder != null) {
            var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                    net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
            mutable.set(holder, Math.max(1, bookLevel));
            stack.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                    mutable.toImmutable());
        }
        return stack;
    }

    /** 产物落入讲台物品栏；塞不下就掉在讲台脚下。 */
    @Unique
    private void storeStack(ItemStack stack) {
        ItemStack rest = this.enchantmentResistance$inventory.addItem(stack);
        if (rest.isEmpty()) {
            return;
        }
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() instanceof ServerLevel level) {
            BlockPos pos = self.getBlockPos();
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, rest);
        }
    }

    @Unique
    private void storeItem(String id, int count) {
        Item item = itemOf(id);
        if (item != Items.AIR) {
            storeStack(new ItemStack(item, Math.max(1, count)));
        }
    }

    // ---------------------------------------------------------------- 存档

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void enchantmentResistance$save(ValueOutput output, CallbackInfo ci) {
        ContainerHelper.saveAllItems(output.child("the_demo_items"),
                this.enchantmentResistance$inventory.getItems());
        this.enchantmentResistance$library.save(output);
        output.putBoolean("the_demo_board_page", this.enchantmentResistance$boardPage);
        output.putBoolean("the_demo_owns_forced_chunk", this.enchantmentResistance$ownsForcedChunk);
        output.putString("the_demo_notice_owner",
                this.enchantmentResistance$noticeOwner == null ? "" : this.enchantmentResistance$noticeOwner);
        output.putString("the_demo_notice_text",
                this.enchantmentResistance$noticeText == null ? "" : this.enchantmentResistance$noticeText);
        this.enchantmentResistance$pending.save(output);
        this.enchantmentResistance$board.save(output);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void enchantmentResistance$load(ValueInput input, CallbackInfo ci) {
        ContainerHelper.loadAllItems(input.childOrEmpty("the_demo_items"),
                this.enchantmentResistance$inventory.getItems());
        this.enchantmentResistance$library.load(input);
        this.enchantmentResistance$boardPage = input.getBooleanOr("the_demo_board_page", false);
        this.enchantmentResistance$pending.load(input);
        this.enchantmentResistance$board.load(input);
        this.enchantmentResistance$ownsForcedChunk =
                input.getBooleanOr("the_demo_owns_forced_chunk", false);
        String noticeOwner = input.getStringOr("the_demo_notice_owner", "");
        String noticeText = input.getStringOr("the_demo_notice_text", "");
        this.enchantmentResistance$noticeOwner = noticeOwner == null ? "" : noticeOwner;
        this.enchantmentResistance$noticeText = noticeText == null ? "" : noticeText;
        boolean hasPending = false;
        for (int i = 0; i < 3; i++) {
            if (this.enchantmentResistance$pending.finish[i] > 0) {
                hasPending = true;
                break;
            }
        }
        if (hasPending && ((BlockEntity) (Object) this).getLevel() instanceof ServerLevel server) {
            BlockPos pos = ((BlockEntity) (Object) this).getBlockPos();
            this.enchantmentResistance$ownsForcedChunk = ChunkForceLeases.restore(server, pos,
                    this.enchantmentResistance$ownsForcedChunk);
            this.enchantmentResistance$forceLeaseActive = true;
        }
    }

    @Override
    public void enchantmentResistance$releaseForcedChunk(ServerLevel level, BlockPos pos) {
        if (!this.enchantmentResistance$forceLeaseActive) {
            return;
        }
        ChunkForceLeases.release(level, pos, this.enchantmentResistance$ownsForcedChunk);
        this.enchantmentResistance$forceLeaseActive = false;
        this.enchantmentResistance$ownsForcedChunk = false;
    }

    @Override
    public void enchantmentResistance$setForcedChunkOwner(boolean owner) {
        if (owner && !this.enchantmentResistance$ownsForcedChunk) {
            this.enchantmentResistance$ownsForcedChunk = true;
            ((BlockEntity) (Object) this).setChanged();
        }
    }

    // ---------------------------------------------------------------- 同步

    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
                .create((BlockEntity) (Object) this);
    }

    @Inject(method = "createMenu", at = @At("RETURN"), cancellable = true)
    private void enchantmentResistance$tagMenuWithPos(int id, Inventory inventory, Player player,
                                        CallbackInfoReturnable<AbstractContainerMenu> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        BlockPos pos = self.getBlockPos();
        if (this.enchantmentResistance$boardPage && player.level() instanceof ServerLevel server) {
            // 上次看的是委托板：直接开委托板菜单，避免先开讲台再换屏的两下闪
            cir.setReturnValue(new com.example.enchantmentresistance.menu.BoardMenu(id, inventory,
                    this.enchantmentResistance$inventory,
                    net.minecraft.world.inventory.ContainerLevelAccess.create(server, pos), pos));
            if (player instanceof ServerPlayer serverPlayer) {
                // 先推坐标：委托板屏幕靠 BoardMemory.lastPos 查询状态
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer,
                        new com.example.enchantmentresistance.net.LecternPosPayload(pos, true));
                resolvePending(serverPlayer, server);
            }
            this.enchantmentResistance$tickAndSync(server, pos);
            return;
        }
        AbstractContainerMenu menu = cir.getReturnValue();
        if (menu instanceof LecternMenuPos holder) {
            holder.enchantmentResistance$setPos(pos);
        }
        if (player.level() instanceof ServerLevel server) {
            ServerPlayer serverPlayer = player instanceof ServerPlayer p ? p : null;
            if (serverPlayer != null) {
                // 把坐标显式推给客机：菜单数据同步不保险
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer,
                        new com.example.enchantmentresistance.net.LecternPosPayload(pos, this.enchantmentResistance$boardPage));
                resolvePending(serverPlayer, server);
            }
            this.enchantmentResistance$tickAndSync(server, pos);
        }
    }
}
