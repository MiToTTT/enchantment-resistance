package com.example.enchantmentresistance.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.MenuScreens;

import com.example.enchantmentresistance.client.screen.EnchantTableScreen;
import com.example.enchantmentresistance.client.screen.LibraryBoardScreen;
import com.example.enchantmentresistance.menu.ModMenus;
import com.example.enchantmentresistance.net.BoardStatePayload;

public class EnchantmentResistanceClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.ENCHANT_TABLE, EnchantTableScreen::new);
		MenuScreens.register(ModMenus.BOARD, LibraryBoardScreen::new);
        // 坐标缓存只对当前服务器/存档有效，断开连接时清空，避免串到下一张地图。
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> client.execute(() -> {
                    BoardMemory.clear();
                    BoardStateClient.clear();
                    BookVisualClient.clear();
                }));
		// 委托板状态：服务端推过来，按坐标缓存
		ClientPlayNetworking.registerGlobalReceiver(BoardStatePayload.TYPE, (payload, context) ->
				context.client().execute(() -> BoardStateClient.put(payload)));
		// 附魔台实体书外观：服务端算好推过来
		ClientPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.EnchantBookVisualPayload.TYPE, (payload, context) ->
						context.client().execute(() -> BookVisualClient.put(payload.pos(),
								new BookVisualClient.State(payload.visible(), payload.open(),
										payload.closed()))));
		// 附魔方案：服务端权威，客机只把它写进当前打开的附魔台菜单
		ClientPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.EnchantPlanPayload.TYPE, (payload, context) ->
						context.client().execute(() -> {
							if (context.client().player != null
									&& context.client().player.containerMenu instanceof com.example.enchantmentresistance.menu.EnchantTableMenu menu) {
								menu.setClientPlan(payload.plan());
							}
						}));
		// 讲台坐标：菜单数据不保险，服务端打开讲台时额外推一条
		ClientPlayNetworking.registerGlobalReceiver(com.example.enchantmentresistance.net.LecternPosPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					BoardMemory.setLastPos(payload.pos());
					BoardMemory.remember(payload.pos(), payload.boardPage()
							? BoardMemory.Page.BOARD : BoardMemory.Page.READ);
				}));

		// 26.3 起 ItemStack 不再自动收集 TooltipProvider 组件，突破/超越要在这里补
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
				(stack, tooltipContext, flag, lines) -> {
					if (stack.isEmpty()) {
						return;
					}
					if (!com.example.enchantmentresistance.enchant.LimitBreaks.of(stack).isEmpty()) {
						lines.add(net.minecraft.network.chat.Component
								.translatable("tooltip.enchantment_resistance.break")
								.withStyle(net.minecraft.ChatFormatting.BLUE));
					}
					com.example.enchantmentresistance.item.Transcendence transcendence = stack.getOrDefault(
							com.example.enchantmentresistance.enchant.ModComponents.TRANSCENDENCE,
							com.example.enchantmentresistance.item.Transcendence.EMPTY);
					for (String id : transcendence.enchantments()) {
						lines.add(net.minecraft.network.chat.Component.translatable(
										"tooltip.enchantment_resistance.transcendence", enchantmentName(tooltipContext, id))
								.withStyle(net.minecraft.ChatFormatting.BLUE));
					}
				});
	}

	/** 附魔注册名 → 显示名；拿不到就退回原始 id。 */
	private static net.minecraft.network.chat.Component enchantmentName(
			net.minecraft.world.item.Item.TooltipContext context, String id) {
		net.minecraft.resources.Identifier identifier = net.minecraft.resources.Identifier.tryParse(id);
		if (identifier == null) {
			return net.minecraft.network.chat.Component.literal(id);
		}
		var holder = context.registries()
				.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.get(net.minecraft.resources.ResourceKey.create(
						net.minecraft.core.registries.Registries.ENCHANTMENT, identifier))
				.orElse(null);
		return holder == null ? net.minecraft.network.chat.Component.literal(id)
				: holder.value().description();
	}
}
