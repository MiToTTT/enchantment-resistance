package com.example.enchantmentresistance.mixin;

import com.example.enchantmentresistance.enchant.PlanGenerator;
import com.example.enchantmentresistance.enchant.ProductionRolls;
import com.example.enchantmentresistance.item.KnowledgeBookItem;
import com.example.enchantmentresistance.item.KnowledgeBookLines;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.item.KnowledgeData;
import com.example.enchantmentresistance.menu.EnchantSlots;
import com.example.enchantmentresistance.menu.ChunkForceLeases;
import com.example.enchantmentresistance.menu.EnchantTableProduction;
import com.example.enchantmentresistance.menu.EnchantTableStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 给附魔台方块实体挂六格物品栏（附魔四格 + 制书输入/输出）和制书进度，并存盘。
 *
 * <p>制书概率全部走工作台：变体 5% / 2.5% / 2.5%；自产错误知识按 5×5 区块里
 * 异群系区块每块 4%、上限 96%，每满 24% 一条判定字段、每条 9/16；好词条
 * （等级+1 12%、突破上限 5%（随机 +1/+2），各自独立）要求错误率 ≤ 24%。
 */
@Mixin(EnchantingTableBlockEntity.class)
public abstract class EnchantingTableBlockEntityMixin implements EnchantTableStorage, EnchantTableProduction, com.example.enchantmentresistance.menu.EnchantTableState {

    @Unique
    private final EnchantSlots enchantmentResistance$container =
            new EnchantSlots((BlockEntity) (Object) this, 6);

    @Unique
    private int enchantmentResistance$ticks;

    @Unique
    private int enchantmentResistance$total;

    @Unique
    private String enchantmentResistance$product = "";

    /** 上次打开的页面：true = 制书页。 */
    @Unique
    private boolean enchantmentResistance$craftPage;

    @Override
    public boolean enchantmentResistance$craftPage() {
        return this.enchantmentResistance$craftPage;
    }

    @Override
    public void enchantmentResistance$setCraftPage(boolean craft) {
        this.enchantmentResistance$craftPage = craft;
        ((BlockEntity) (Object) this).setChanged();
    }

    /** 附近有图书管理员/牧师时制书加速 25%。 */
    @Unique
    private boolean enchantmentResistance$accelerated;

    /** 加速余数：每 4 个真实 tick 额外推进 1 个生产 tick。 */
    @Unique
    private int enchantmentResistance$accelerationRemainder;

    /** 8 格内有没有图书管理员或牧师。 */
    @Unique
    private static boolean enchantmentResistance$hasVillager(ServerLevel level, BlockPos pos) {
        net.minecraft.world.phys.AABB box = net.minecraft.world.phys.AABB.ofSize(
                net.minecraft.world.phys.Vec3.atCenterOf(pos), 17.0, 17.0, 17.0);
        for (net.minecraft.world.entity.npc.villager.Villager villager
                : level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, box)) {
            var key = villager.getVillagerData().profession().unwrapKey().orElse(null);
            if (key != null
                    && (key.equals(net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN)
                    || key.equals(net.minecraft.world.entity.npc.villager.VillagerProfession.CLERIC))) {
                return true;
            }
        }
        return false;
    }

    /** 生产开始时算好的区块错误率（0–96）。 */
    @Unique
    private int enchantmentResistance$errorRate;

    /** 由错误率判出来的错误知识级数（0–4）。 */
    @Unique
    private int enchantmentResistance$errorLevel;

    /** 本任务是否持有同区块租约组的持久化所有权标记。 */
    @Unique
    private boolean enchantmentResistance$ownsForcedChunk;

    /** 当前方块实体是否已向运行时租约管理器登记。 */
    @Unique
    private boolean enchantmentResistance$forceLeaseActive;

    @Override
    public EnchantSlots enchantmentResistance$slots() {
        return this.enchantmentResistance$container;
    }

    @Override
    public void enchantmentResistance$finishNow() {
        if (!this.enchantmentResistance$product.isEmpty() && this.enchantmentResistance$total > 0) {
            this.enchantmentResistance$ticks = this.enchantmentResistance$total;
        }
    }

    @Override
    public boolean enchantmentResistance$producing() {
        // 这是生产生命周期状态，不是“计时器还在走”。
        // 进度到顶但输出格被占用时，输入仍必须锁定，拆除规则也仍应视为生产中。
        return !this.enchantmentResistance$product.isEmpty();
    }

    @Override
    public int enchantmentResistance$progress() {
        return this.enchantmentResistance$total <= 0 ? 0 : (int) Math.min(1000L,
                (long) this.enchantmentResistance$ticks * 1000L / this.enchantmentResistance$total);
    }

    @Override
    public String enchantmentResistance$productKey() {
        return this.enchantmentResistance$product;
    }

    @Override
    public int enchantmentResistance$errorRate() {
        return this.enchantmentResistance$errorRate;
    }

    @Override
    public void enchantmentResistance$start(ServerLevel level, BlockPos pos, String productKey, int totalTicks) {
        this.enchantmentResistance$product = productKey;
        this.enchantmentResistance$ticks = 0;
        this.enchantmentResistance$total = Math.max(1, totalTicks);
        this.enchantmentResistance$accelerationRemainder = 0;
        this.enchantmentResistance$accelerated = enchantmentResistance$hasVillager(level, pos);
        // 注入不需要错误知识；跳过 7×7 区块扫描，避免在家里/未加载区块处同步加载卡死
        if (!productKey.startsWith("inject:")) {
            this.enchantmentResistance$scanErrorKnowledge(level, pos);
        }
        this.enchantmentResistance$ownsForcedChunk = ChunkForceLeases.acquire(level, pos);
        this.enchantmentResistance$forceLeaseActive = true;
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 0.7F);
        ((BlockEntity) (Object) this).setChanged();
    }

    /** 7×7 区块：主群系与中心块主群系没有共享群系 tag 的区块 +2%；下界 / 末地不产生错误知识。 */
    @Unique
    private void enchantmentResistance$scanErrorKnowledge(ServerLevel level, BlockPos pos) {
        this.enchantmentResistance$errorLevel = 0;
        if (level.dimension().equals(Level.NETHER) || level.dimension().equals(Level.END)) {
            return;
        }
        ChunkPos centerChunk = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        Holder<Biome> centerBiome = com.example.enchantmentresistance.enchant.DominantBiome
                .of(level, centerChunk, pos.getY());
        java.util.Set<net.minecraft.tags.TagKey<Biome>> centerTags = centerBiome.tags()
                .collect(java.util.stream.Collectors.toSet());
        int different = 0;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                ChunkPos chunk = new ChunkPos(centerChunk.x() + dx, centerChunk.z() + dz);
                Holder<Biome> biome = com.example.enchantmentresistance.enchant.DominantBiome
                        .of(level, chunk, pos.getY());
                if (biome.tags().noneMatch(centerTags::contains)) {
                    different++;
                }
            }
        }
        this.enchantmentResistance$errorRate = Math.min(96, different * 2);
        int fields = Math.min(4, this.enchantmentResistance$errorRate / 24);
        for (int i = 0; i < fields; i++) {
            if (level.getRandom().nextFloat() < 9.0F / 16.0F) {
                this.enchantmentResistance$errorLevel++;
            }
        }
    }

    private static String biomeId(Holder<Biome> biome) {
        return biome.unwrapKey().map(key -> key.identifier().toString()).orElse("");
    }

    /** 释放本任务的区块租约；同区块其他任务仍在运行时不会提前解除强制加载。 */
    @Unique
    private void enchantmentResistance$releaseForcedChunk(ServerLevel level, BlockPos pos) {
        if (this.enchantmentResistance$forceLeaseActive) {
            ChunkForceLeases.release(level, pos, this.enchantmentResistance$ownsForcedChunk);
        }
        this.enchantmentResistance$forceLeaseActive = false;
        this.enchantmentResistance$ownsForcedChunk = false;
    }

    @Override
    public void enchantmentResistance$onRemoved(ServerLevel level, BlockPos pos) {
        this.enchantmentResistance$releaseForcedChunk(level, pos);
    }

    @Override
    public void enchantmentResistance$setForcedChunkOwner(boolean owner) {
        if (owner && !this.enchantmentResistance$ownsForcedChunk) {
            this.enchantmentResistance$ownsForcedChunk = true;
            ((BlockEntity) (Object) this).setChanged();
        }
    }

    /** 书外观的同步计时。 */
    @Unique
    private int enchantmentResistance$bookSyncTicks;

    @Override
    public void enchantmentResistance$tick(ServerLevel level, BlockPos pos) {
        // 书的外观每 10 tick 同步一次给附近玩家
        if (++this.enchantmentResistance$bookSyncTicks % 10 == 0) {
            this.enchantmentResistance$syncBookVisual(level, pos);
        }
        if (this.enchantmentResistance$product.isEmpty()) {
            this.enchantmentResistance$tryAutoCraft(level, pos);
            return;
        }
        // 每 20 个真实游戏 tick 检查一次附近有没有图书管理员/牧师。
        if (level.getGameTime() % 20L == 0L) {
            this.enchantmentResistance$accelerated = enchantmentResistance$hasVillager(level, pos);
        }
        if (this.enchantmentResistance$ticks < this.enchantmentResistance$total) {
            int advance = 1;
            if (this.enchantmentResistance$accelerated) {
                // 4 个真实 tick 共推进 5 个生产 tick，严格对应 25% 加速。
                if (++this.enchantmentResistance$accelerationRemainder >= 4) {
                    advance = 2;
                    this.enchantmentResistance$accelerationRemainder = 0;
                }
            } else {
                this.enchantmentResistance$accelerationRemainder = 0;
            }
            this.enchantmentResistance$ticks = Math.min(this.enchantmentResistance$total, this.enchantmentResistance$ticks + advance);
        }
        // 生产时冒附魔粒子 + 类型色的尘埃
        if (this.enchantmentResistance$ticks < this.enchantmentResistance$total && level.getGameTime() % 10L == 0L) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.0;
            double cz = pos.getZ() + 0.5;
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                    cx, cy, cz, 4, 0.5, 0.4, 0.5, 0.0);
            level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                            com.example.enchantmentresistance.item.BookColors.rgbOf(this.enchantmentResistance$product), 1.1F),
                    cx, cy, cz, 5, 0.6, 0.5, 0.6, 0.0);
        }
        // 注入时槽 5 就是目标书，不能按"输出格必须空"等待
        if (this.enchantmentResistance$ticks >= this.enchantmentResistance$total
                && (this.enchantmentResistance$container.getItem(5).isEmpty()
                    || this.enchantmentResistance$product.startsWith("inject:"))) {
            // 只有确认输出格可交付时才消耗输入；输出格被占用则保留完整生产状态。
            ItemStack inputStack = this.enchantmentResistance$container.getItem(4);
            if (inputStack.isEmpty()) {
                // 防御异常存档/外部容器修改：没有输入书就取消任务，不凭空生成产物。
                this.enchantmentResistance$product = "";
                this.enchantmentResistance$ticks = 0;
                this.enchantmentResistance$total = 0;
                this.enchantmentResistance$errorLevel = 0;
                this.enchantmentResistance$accelerationRemainder = 0;
                this.enchantmentResistance$releaseForcedChunk(level, pos);
                ((BlockEntity) (Object) this).setChanged();
            } else {
                RandomSource random = level.getRandom();
                if (this.enchantmentResistance$product.startsWith("inject:")) {
                    String bookKey = this.enchantmentResistance$product.substring("inject:".length());
                    ItemStack target = this.enchantmentResistance$container.getItem(5);
                    if (KnowledgeBooks.isKnowledgeBook(target)) {
                        KnowledgeData data = KnowledgeBookItem.dataOf(target);
                        data = com.example.enchantmentresistance.enchant.InjectionRoll.apply(bookKey, data, id -> {
                            var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                            var holder = PlanGenerator.find(lookup, id);
                            return holder == null ? 5 : holder.value().getMaxLevel();
                        }, random);
                        com.example.enchantmentresistance.EnchantmentResistance.LOGGER.info(
                                "inject book={} breakthroughs={}", bookKey, data.breakthroughs());
                        ItemStack stack = new ItemStack(target.getItem());
                        KnowledgeBookItem.setData(stack, data);
                        this.enchantmentResistance$container.setItem(5, stack);
                        this.enchantmentResistance$container.setItem(4, ItemStack.EMPTY);
                        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                                net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.2F);
                    }
                    this.enchantmentResistance$product = "";
                    this.enchantmentResistance$ticks = 0;
                    this.enchantmentResistance$total = 0;
                    this.enchantmentResistance$errorLevel = 0;
                    this.enchantmentResistance$accelerationRemainder = 0;
                    this.enchantmentResistance$releaseForcedChunk(level, pos);
                    ((BlockEntity) (Object) this).setChanged();
                } else {
                String key = ProductionRolls.variantKey(this.enchantmentResistance$product, random);
                Item item = "geology_advanced".equals(key)
                        ? com.example.enchantmentresistance.item.GeologyItems.advanced()
                        : KnowledgeBooks.get(key);
                if (item == null) {
                    // 注册表/工作台配置不一致时保留输入书，避免吞物品。
                    this.enchantmentResistance$product = "";
                    this.enchantmentResistance$ticks = 0;
                    this.enchantmentResistance$total = 0;
                    this.enchantmentResistance$errorLevel = 0;
                    this.enchantmentResistance$accelerationRemainder = 0;
                    this.enchantmentResistance$releaseForcedChunk(level, pos);
                    ((BlockEntity) (Object) this).setChanged();
                } else {
                    inputStack.shrink(1);
                    ItemStack stack = new ItemStack(item);
                    if (item instanceof KnowledgeBookItem) {
                        KnowledgeData data = KnowledgeData.CLEAN.withError(this.enchantmentResistance$errorLevel);
                        data = ProductionRolls.goodWords(key, this.enchantmentResistance$errorRate, data, id -> {
                            var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                            var holder = PlanGenerator.find(lookup, id);
                            return holder == null ? 5 : holder.value().getMaxLevel();
                        }, random);
                        KnowledgeBookItem.setData(stack, data);
                    }
                    this.enchantmentResistance$container.setItem(5, stack);
                    this.enchantmentResistance$pushToShelf(level, pos);
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                            net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.2F);
                    this.enchantmentResistance$product = "";
                    this.enchantmentResistance$ticks = 0;
                    this.enchantmentResistance$total = 0;
                    this.enchantmentResistance$errorLevel = 0;
                    this.enchantmentResistance$accelerationRemainder = 0;
                    this.enchantmentResistance$releaseForcedChunk(level, pos);
                    ((BlockEntity) (Object) this).setChanged();
                }
                }
            }
        }
        if (level.getGameTime() % 20L == 0L) {
            ((BlockEntity) (Object) this).setChanged();
        }
    }

    /**
     * 自动制书：东 → 南 → 西 → 北，只看紧贴附魔台正东/正南/正西/正北的雕纹书架。
     * 从第一个有普通书的书架取一本放进输入槽，直接用当前群系的产物开始生产。
     */
    @Unique
    private void enchantmentResistance$tryAutoCraft(ServerLevel level, BlockPos pos) {
        if (level.getGameTime() % 20L != 0L) {
            return;
        }
        if (!this.enchantmentResistance$container.getItem(4).isEmpty()
                || !this.enchantmentResistance$container.getItem(5).isEmpty()) {
            return;
        }
        String key = com.example.enchantmentresistance.enchant.BiomeBooks.keyFor(level, pos);
        if (key == null || key.isEmpty()) {
            return;
        }
        for (net.minecraft.core.Direction direction : new net.minecraft.core.Direction[]{
                net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH,
                net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH}) {
            if (!(level.getBlockEntity(pos.relative(direction))
                    instanceof net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity shelf)) {
                continue;
            }
            for (int slot = 0; slot < shelf.getContainerSize(); slot++) {
                ItemStack stack = shelf.getItem(slot);
                if (!stack.is(net.minecraft.world.item.Items.BOOK)) {
                    continue;
                }
                ItemStack one = stack.copyWithCount(1);
                stack.shrink(1);
                shelf.setChanged();
                this.enchantmentResistance$container.setItem(4, one);
                int total = level.dimension().equals(Level.NETHER) || level.dimension().equals(Level.END)
                        ? 72000 : 36000;
                this.enchantmentResistance$start(level, pos, key, total);
                ((BlockEntity) (Object) this).setChanged();
                return;
            }
        }
    }

    /** 把输出槽里的成品塞回东→南→西→北的第一个空书架槽；放不下就留在输出槽。 */
    @Unique
    private void enchantmentResistance$pushToShelf(ServerLevel level, BlockPos pos) {
        ItemStack out = this.enchantmentResistance$container.getItem(5);
        if (out.isEmpty()) {
            return;
        }
        for (net.minecraft.core.Direction direction : new net.minecraft.core.Direction[]{
                net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH,
                net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH}) {
            if (!(level.getBlockEntity(pos.relative(direction))
                    instanceof net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity shelf)) {
                continue;
            }
            for (int slot = 0; slot < shelf.getContainerSize(); slot++) {
                if (!shelf.getItem(slot).isEmpty()) {
                    continue;
                }
                shelf.setItem(slot, out.copy());
                shelf.setChanged();
                this.enchantmentResistance$container.setItem(5, ItemStack.EMPTY);
                ((BlockEntity) (Object) this).setChanged();
                return;
            }
        }
    }

    /** 按物品栏/生产状态算书的外观，推给附近玩家。 */
    @Unique
    private void enchantmentResistance$syncBookVisual(ServerLevel level, BlockPos pos) {
        boolean producing = this.enchantmentResistance$producing();
        boolean output = !this.enchantmentResistance$container.getItem(5).isEmpty();
        boolean input = !this.enchantmentResistance$container.getItem(4).isEmpty();
        boolean knowledge = KnowledgeBooks.isKnowledgeBook(this.enchantmentResistance$container.getItem(0))
                || KnowledgeBooks.isKnowledgeBook(this.enchantmentResistance$container.getItem(1));
        boolean visible = producing || output || input || knowledge;
        boolean open = producing;
        boolean closed = !producing && output;
        for (net.minecraft.server.level.ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0 * 64.0) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new com.example.enchantmentresistance.net.EnchantBookVisualPayload(pos, visible, open, closed));
            }
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void enchantmentResistance$save(ValueOutput output, CallbackInfo ci) {
        ContainerHelper.saveAllItems(output, this.enchantmentResistance$container.getItems());
        output.putInt("the_demo_ticks", this.enchantmentResistance$ticks);
        output.putInt("the_demo_total", this.enchantmentResistance$total);
        output.putString("the_demo_product", this.enchantmentResistance$product);
        output.putInt("the_demo_error_rate", this.enchantmentResistance$errorRate);
        output.putInt("the_demo_error_level", this.enchantmentResistance$errorLevel);
        output.putInt("the_demo_acceleration_remainder", this.enchantmentResistance$accelerationRemainder);
        output.putBoolean("the_demo_owns_forced_chunk", this.enchantmentResistance$ownsForcedChunk);
        output.putBoolean("the_demo_craft_page", this.enchantmentResistance$craftPage);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void enchantmentResistance$load(ValueInput input, CallbackInfo ci) {
        ContainerHelper.loadAllItems(input, this.enchantmentResistance$container.getItems());
        this.enchantmentResistance$ticks = input.getIntOr("the_demo_ticks", 0);
        this.enchantmentResistance$total = input.getIntOr("the_demo_total", 0);
        this.enchantmentResistance$product = input.getStringOr("the_demo_product", "");
        this.enchantmentResistance$errorRate = input.getIntOr("the_demo_error_rate", 0);
        this.enchantmentResistance$errorLevel = input.getIntOr("the_demo_error_level", 0);
        this.enchantmentResistance$accelerationRemainder = Math.floorMod(
                input.getIntOr("the_demo_acceleration_remainder", 0), 4);
        // 旧存档没有所有权字段；旧版本在生产期间一定调用过 setChunkForced(true)，
        // 因而按旧行为接管清理责任，避免拆台后留下永久强制加载。
        this.enchantmentResistance$ownsForcedChunk = input.getBooleanOr(
                "the_demo_owns_forced_chunk", !this.enchantmentResistance$product.isEmpty());
        this.enchantmentResistance$craftPage = input.getBooleanOr("the_demo_craft_page", false);
        Level level = ((BlockEntity) (Object) this).getLevel();
        if (level instanceof ServerLevel server && !this.enchantmentResistance$product.isEmpty()) {
            BlockPos pos = ((BlockEntity) (Object) this).getBlockPos();
            this.enchantmentResistance$ownsForcedChunk = ChunkForceLeases.restore(
                    server, pos, this.enchantmentResistance$ownsForcedChunk);
            this.enchantmentResistance$forceLeaseActive = true;
            this.enchantmentResistance$accelerated = enchantmentResistance$hasVillager(server, pos);
        }
    }
}
