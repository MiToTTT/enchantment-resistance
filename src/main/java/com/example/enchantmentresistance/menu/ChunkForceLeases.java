package com.example.enchantmentresistance.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 制书任务对区块强制加载的共享租约。
 *
 * <p>同一 chunk 可能有多台附魔台同时制书。原版的 setChunkForced 是布尔标记而非引用计数，
 * 因此不能让某一台完成时直接解除另一台仍在使用的强制加载。
 * 使用方块坐标去重，也能避免同一方块实体卸载后重载时重复计数。
 */
public final class ChunkForceLeases {

    private static final class Lease {
        private final Set<Long> users = new HashSet<>();
        private boolean ownsForcedFlag;

        private Lease(boolean ownsForcedFlag) {
            this.ownsForcedFlag = ownsForcedFlag;
        }
    }

    private static final Map<ServerLevel, Map<Long, Lease>> LEVELS = new WeakHashMap<>();

    private ChunkForceLeases() {
    }

    /** 新任务取得租约；若本组创建了强制加载标记，则本组所有任务都持有可持久化的所有权标记。 */
    public static synchronized boolean acquire(ServerLevel level, BlockPos pos) {
        long chunkKey = chunkKey(pos);
        long blockKey = pos.asLong();
        Map<Long, Lease> leases = LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
        Lease lease = leases.get(chunkKey);
        if (lease == null) {
            boolean ownsFlag = !level.getForceLoadedChunks().contains(chunkKey);
            lease = new Lease(ownsFlag);
            leases.put(chunkKey, lease);
            if (ownsFlag) {
                setForced(level, pos, true);
            }
        } else if (lease.ownsForcedFlag) {
            setForced(level, pos, true);
        }
        lease.users.add(blockKey);
        if (lease.ownsForcedFlag) {
            propagateOwner(level, lease);
        }
        return lease.ownsForcedFlag;
    }

    /** 从方块实体存档恢复租约；按方块坐标去重，避免重复 load 造成计数泄漏。 */
    public static synchronized boolean restore(ServerLevel level, BlockPos pos, boolean savedOwner) {
        long chunkKey = chunkKey(pos);
        long blockKey = pos.asLong();
        Map<Long, Lease> leases = LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
        Lease lease = leases.get(chunkKey);
        if (lease == null) {
            lease = new Lease(savedOwner);
            leases.put(chunkKey, lease);
        } else if (savedOwner) {
            lease.ownsForcedFlag = true;
        }
        if (lease.ownsForcedFlag) {
            setForced(level, pos, true);
        }
        lease.users.add(blockKey);
        if (lease.ownsForcedFlag) {
            propagateOwner(level, lease);
        }
        return lease.ownsForcedFlag;
    }

    /** 释放任务租约；只有本组最后一个任务结束时才撤销本组创建的标记。 */
    public static synchronized void release(ServerLevel level, BlockPos pos, boolean savedOwner) {
        long chunkKey = chunkKey(pos);
        long blockKey = pos.asLong();
        Map<Long, Lease> leases = LEVELS.get(level);
        Lease lease = leases == null ? null : leases.get(chunkKey);
        if (lease == null) {
            if (savedOwner) {
                setForced(level, pos, false);
            }
            return;
        }
        if (savedOwner) {
            lease.ownsForcedFlag = true;
        }
        lease.users.remove(blockKey);
        if (lease.ownsForcedFlag && !lease.users.isEmpty()) {
            // 初始所有者先完成/拆除时，把所有权标记转交给剩余任务，保证重启后仍能清理。
            propagateOwner(level, lease);
        }
        if (lease.users.isEmpty()) {
            if (lease.ownsForcedFlag) {
                setForced(level, pos, false);
            }
            leases.remove(chunkKey);
            if (leases.isEmpty()) {
                LEVELS.remove(level);
            }
        }
    }

    private static void propagateOwner(ServerLevel level, Lease lease) {
        for (long blockKey : lease.users) {
            BlockPos userPos = BlockPos.of(blockKey);
            if (level.getBlockEntity(userPos) instanceof ForcedChunkOwner owner) {
                owner.enchantmentResistance$setForcedChunkOwner(true);
            }
        }
    }

    private static long chunkKey(BlockPos pos) {
        return ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static void setForced(ServerLevel level, BlockPos pos, boolean forced) {
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, forced);
    }
}
