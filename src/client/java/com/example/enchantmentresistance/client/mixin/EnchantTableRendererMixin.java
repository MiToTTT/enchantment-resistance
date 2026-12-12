package com.example.enchantmentresistance.client.mixin;

import com.example.enchantmentresistance.client.BookVisualClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.EnchantTableRenderer;
import net.minecraft.client.renderer.blockentity.state.EnchantTableRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 附魔台上那本会动、会翻页的实体书：显示状态由服务端算好推过来。
 *
 * <ul>
 *   <li>没书、没生产、没成品 → 隐藏；</li>
 *   <li>制书进行中 → 始终摊开；</li>
 *   <li>成品没拿走 → 始终合上。</li>
 * </ul>
 */
@Mixin(EnchantTableRenderer.class)
public class EnchantTableRendererMixin {

    private static final float THE_DEMO_HIDDEN = Float.NEGATIVE_INFINITY;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void enchantmentResistance$applyBookVisual(EnchantingTableBlockEntity table,
                                         EnchantTableRenderState state,
                                         float partialTick, Vec3 cameraPos,
                                         ModelFeatureRenderer.CrumblingOverlay crumbling,
                                         CallbackInfo callback) {
        BookVisualClient.State visual = BookVisualClient.get(table.getBlockPos());
        if (visual == null || !visual.visible()) {
            state.open = THE_DEMO_HIDDEN;
            return;
        }
        if (visual.open()) {
            state.open = 1.0F;
            // 制书中：书本身用全亮光照渲染，看起来在发光
            state.lightCoords = 0xF000F0; // 方块光 15 + 天空光 15（全亮）
        } else if (visual.closed()) {
            state.open = 0.0F;
        }
    }

    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void enchantmentResistance$skipHidden(EnchantTableRenderState state, PoseStack pose,
                                    SubmitNodeCollector collector, CameraRenderState camera,
                                    CallbackInfo callback) {
        if (state.open == THE_DEMO_HIDDEN) {
            callback.cancel();
        }
    }
}