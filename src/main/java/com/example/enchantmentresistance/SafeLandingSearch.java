package com.example.enchantmentresistance;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class SafeLandingSearch {

    private static final int MAX_CHUNK_RADIUS = 8;
    private static final int MIN_SCORE = 50;

    private SafeLandingSearch() {
    }

    public record Result(BlockPos position, int score, int chunkRadius) {
    }

    public static Result find(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();

        int playerChunkX = player.blockPosition().getX() >> 4;
        int playerChunkZ = player.blockPosition().getZ() >> 4;

        for (int radius = 0; radius <= MAX_CHUNK_RADIUS; radius++) {
            Result bestInRing = null;

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {

                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }

                    int chunkX = playerChunkX + dx;
                    int chunkZ = playerChunkZ + dz;

                    // 不主动加载新区块。
                    LevelChunk chunk =
                            level.getChunkSource().getChunkNow(chunkX, chunkZ);

                    if (chunk == null) {
                        continue;
                    }

                    Result candidate = findBestInChunk(
                            player,
                            level,
                            chunk,
                            radius
                    );

                    if (candidate == null) {
                        continue;
                    }

                    if (bestInRing == null
                            || candidate.score() > bestInRing.score()
                            || (
                            candidate.score() == bestInRing.score()
                                    && distanceSquared(
                                    player,
                                    candidate.position()
                            ) < distanceSquared(
                                    player,
                                    bestInRing.position()
                            )
                    )) {
                        bestInRing = candidate;
                    }
                }
            }

            if (bestInRing != null && bestInRing.score() >= MIN_SCORE) {
                return bestInRing;
            }
        }

        return null;
    }

    private static Result findBestInChunk(
            ServerPlayer player,
            ServerLevel level,
            LevelChunk chunk,
            int chunkRadius
    ) {
        Result best = null;

        int chunkMinX = chunk.getPos().getMinBlockX();
        int chunkMinZ = chunk.getPos().getMinBlockZ();

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {

                int x = chunkMinX + localX;
                int z = chunkMinZ + localZ;

                int feetY = chunk.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        localX,
                        localZ
                ) + 1;

                if (feetY <= player.getY()) {
                    continue;
                }

                BlockPos feet = new BlockPos(x, feetY, z);

                if (!isHardSafeCandidate(player, level, feet)) {
                    continue;
                }

                int score = scoreCandidate(
                        player,
                        level,
                        feet
                );

                if (score < MIN_SCORE) {
                    continue;
                }

                Result candidate = new Result(
                        feet,
                        score,
                        chunkRadius
                );

                if (best == null
                        || candidate.score() > best.score()
                        || (
                        candidate.score() == best.score()
                                && distanceSquared(
                                player,
                                candidate.position()
                        ) < distanceSquared(
                                player,
                                best.position()
                        )
                )) {
                    best = candidate;
                }
            }
        }

        return best;
    }

    private static boolean isHardSafeCandidate(
            ServerPlayer player,
            ServerLevel level,
            BlockPos feet
    ) {
        BlockPos ground = feet.below();
        BlockPos head = feet.above();

        BlockState groundState = level.getBlockState(ground);
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(head);

        /*
         * 玩家必须真的能够站在这个地面上。
         */
        if (groundState.getCollisionShape(level, ground).isEmpty()) {
            return false;
        }

        /*
         * 禁止明显危险的地面。
         */
        if (isDangerousBlock(groundState)
                || isDangerousBlock(feetState)
                || isDangerousBlock(headState)) {
            return false;
        }

        /*
         * 脚下和头顶不能是流体。
         */
        if (!level.getFluidState(feet).isEmpty()
                || !level.getFluidState(head).isEmpty()) {
            return false;
        }

        /*
         * 把玩家的实际碰撞箱移动到候选位置，
         * 确认整个身体不会卡进方块。
         */
        double targetX = feet.getX() + 0.5D;
        double targetY = feet.getY();
        double targetZ = feet.getZ() + 0.5D;

        AABB targetBox = player.getBoundingBox().move(
                targetX - player.getX(),
                targetY - player.getY(),
                targetZ - player.getZ()
        );

        return level.noCollision((Entity) player, targetBox);
    }

    /*
     * 26.2 没有 26.3 新增的 dangerous_for_teleportation 标签，
     * 所以第一版先显式排除明显会伤害/卡死玩家的方块。
     */
    private static boolean isDangerousBlock(BlockState state) {
        return state.is(Blocks.LAVA)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.POINTED_DRIPSTONE);
    }

    private static int scoreCandidate(
            ServerPlayer player,
            ServerLevel level,
            BlockPos feet
    ) {
        int score = 100;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {

                if (dx == 0 && dz == 0) {
                    continue;
                }

                BlockPos neighbourFeet = feet.offset(dx, 0, dz);
                BlockPos neighbourGround = neighbourFeet.below();

                BlockState ground =
                        level.getBlockState(neighbourGround);

                BlockState feetState =
                        level.getBlockState(neighbourFeet);

                BlockState headState =
                        level.getBlockState(neighbourFeet.above());

                boolean safeGround =
                        ground.entityCanStandOn(
                                level,
                                neighbourGround,
                                player
                        )
                                && !isDangerousBlock(ground);

                boolean safeSpace =
                        !isDangerousBlock(feetState)
                                && !isDangerousBlock(headState)
                                && level.getFluidState(
                                neighbourFeet
                        ).isEmpty()
                                && level.getFluidState(
                                neighbourFeet.above()
                        ).isEmpty();

                if (safeGround) {
                    score += 8;
                } else {
                    score -= 12;
                }

                if (safeSpace) {
                    score += 3;
                } else {
                    score -= 6;
                }
            }
        }

        double distance = Math.sqrt(
                distanceSquared(player, feet)
        );

        score -= (int) Math.min(distance / 8.0D, 15.0D);

        return score;
    }

    private static double distanceSquared(
            ServerPlayer player,
            BlockPos pos
    ) {
        double dx =
                player.getX() - (pos.getX() + 0.5D);

        double dz =
                player.getZ() - (pos.getZ() + 0.5D);

        return dx * dx + dz * dz;
    }
}