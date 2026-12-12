package com.example.enchantmentresistance.mixin;


import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import com.example.enchantmentresistance.SecondWindHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public class ItemStackMixin {

    private static final ResourceKey<Enchantment> SECOND_WIND = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("enchantment_resistance", "second_wind")
    );

    @Inject(
            method = "applyDamage",
            at = @At("HEAD"),
            cancellable = true
    )
    private void enchantmentResistance$secondWind(
            int newDamage,
            ServerPlayer player,
            Consumer<Item> onBreak,
            CallbackInfo ci
    ) {
        ItemStack itemStack = (ItemStack) (Object) this;

        if (newDamage >= itemStack.getMaxDamage()
                && player != null
                && SecondWindHelper.tryTrigger(itemStack, player, newDamage)) {

            ci.cancel();
        }
    }
}