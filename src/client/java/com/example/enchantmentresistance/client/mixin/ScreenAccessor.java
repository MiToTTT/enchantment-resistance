package com.example.enchantmentresistance.client.mixin;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@code Screen.addRenderableWidget}。
 *
 * <p>它是 protected 且声明在 Screen 上，直接 @Shadow 到子类的 mixin 里找不到，
 * 所以走访问器接口。
 */
@Mixin(Screen.class)
public interface ScreenAccessor {

    @Invoker("addRenderableWidget")
    <T extends GuiEventListener & Renderable & NarratableEntry> T enchantmentResistance$addRenderableWidget(T widget);
}
