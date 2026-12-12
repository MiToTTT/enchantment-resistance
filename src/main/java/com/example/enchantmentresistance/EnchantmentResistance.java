package com.example.enchantmentresistance;

import com.example.enchantmentresistance.enchant.ModComponents;
import com.example.enchantmentresistance.item.CreativeTabEntries;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import net.fabricmc.api.ModInitializer;

import net.minecraft.util.Prediction;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EnchantmentResistance implements ModInitializer {
	public static final String MOD_ID = "enchantment_resistance";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** 越共的隐身效果（独立于原版隐身药水）。 */
	public static final net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> VIET_CONG_EFFECT =
			net.minecraft.core.Registry.registerForHolder(
					net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT,
					EnchantmentResistance.id("viet_cong_invisibility"),
					new com.example.enchantmentresistance.effect.VietCongEffect());

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		LOGGER.info("Enchantment Resistance initialized.");
		KnowledgeBooks.register();
		com.example.enchantmentresistance.item.GeologyItems.register();
		ModComponents.register();
		CreativeTabEntries.register();
		com.example.enchantmentresistance.menu.ModMenus.register();
		com.example.enchantmentresistance.wild.WildLoot.register();
		com.example.enchantmentresistance.block.KnowledgeBookshelfBlock.register();

		// 委托板：建立图书馆（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.RegisterLibraryPayload.TYPE,
						com.example.enchantmentresistance.net.RegisterLibraryPayload.CODEC);

		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.OpenLecternPayload.TYPE,
						com.example.enchantmentresistance.net.OpenLecternPayload.CODEC);

		// 第一次进游戏塞一本向导书；也给玩家一条“把书放上讲台”的线索。
		// 用玩家 tag 记“已经发过”，不再依赖进度（根进度已删）。
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.JOIN.register(player -> {
			if (player.entityTags().contains("enchantment_resistance_guide_given")) {
				return;
			}
			player.getInventory().placeItemBackInInventory(GuideBook.create(player.clientInformation().language()), Prediction.SERVER_ONLY);
			player.addTag("enchantment_resistance_guide_given");
		});

		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register(
				(dispatcher, registryAccess, environment) ->
						dispatcher.register(net.minecraft.commands.Commands.literal("enchantmentresistance")
								.requires(net.minecraft.commands.Commands.hasPermission(
										net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
								.then(net.minecraft.commands.Commands.literal("advance")
										.executes(context -> {
											var player = context.getSource().getPlayerOrException();
											var server = player.level();
											int chunkX = player.blockPosition().getX() >> 4;
											int chunkZ = player.blockPosition().getZ() >> 4;
											com.example.enchantmentresistance.ritual.LecternLibrary lectern = null;
											net.minecraft.core.BlockPos lecternPos = null;
											com.example.enchantmentresistance.menu.EnchantTableProduction table = null;
											net.minecraft.core.BlockPos tablePos = null;
											double lecternBest = Double.MAX_VALUE;
											double tableBest = Double.MAX_VALUE;
											for (int cx = -1; cx <= 1; cx++) {
												for (int cz = -1; cz <= 1; cz++) {
													var chunk = server.getChunk(chunkX + cx, chunkZ + cz);
													for (var be : chunk.getBlockEntities().values()) {
														double distance = be.getBlockPos().distSqr(player.blockPosition());
														if (be instanceof com.example.enchantmentresistance.ritual.LecternLibrary library
																&& library.enchantmentResistance$registered() && distance < lecternBest) {
															lecternBest = distance;
															lectern = library;
															lecternPos = be.getBlockPos();
														}
														if (be instanceof com.example.enchantmentresistance.menu.EnchantTableProduction production
																&& production.enchantmentResistance$producing() && distance < tableBest) {
															tableBest = distance;
															table = production;
															tablePos = be.getBlockPos();
														}
													}
												}
											}
											if (lectern == null && table == null) {
												context.getSource().sendFailure(net.minecraft.network.chat.Component
														.translatable("command.enchantment_resistance.no_nearby_workstation"));
												return 0;
											}
											if (lectern != null) {
												lectern.enchantmentResistance$resolveNow(server, lecternPos);
											}
											if (table != null) {
												table.enchantmentResistance$finishNow();
											}
											boolean hasLectern = lectern != null;
											boolean hasTable = table != null;
											context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component
										.translatable("command.enchantment_resistance.advanced",
												net.minecraft.network.chat.Component.translatable(hasLectern
													? "command.enchantment_resistance.yes" : "command.enchantment_resistance.none"),
												net.minecraft.network.chat.Component.translatable(hasTable
													? "command.enchantment_resistance.yes" : "command.enchantment_resistance.none")), false);
											return 1;
										}))
								.then(net.minecraft.commands.Commands.literal("knowledge")
										.then(net.minecraft.commands.Commands.argument("level",
														com.mojang.brigadier.arguments.IntegerArgumentType
																.integer(1, 5))
												.executes(context -> {
													var player = context.getSource().getPlayerOrException();
													var server = player.level();
													int target = com.mojang.brigadier.arguments
															.IntegerArgumentType.getInteger(context, "level");
													com.example.enchantmentresistance.ritual.LecternLibrary nearest = null;
													net.minecraft.core.BlockPos nearestPos = null;
													double best = Double.MAX_VALUE;
													int chunkX = player.blockPosition().getX() >> 4;
													int chunkZ = player.blockPosition().getZ() >> 4;
													for (int cx = -1; cx <= 1; cx++) {
														for (int cz = -1; cz <= 1; cz++) {
															var chunk = server.getChunk(chunkX + cx, chunkZ + cz);
															for (var be : chunk.getBlockEntities().values()) {
																if (!(be instanceof com.example.enchantmentresistance.ritual.LecternLibrary library)
																		|| !library.enchantmentResistance$registered()) {
																	continue;
																}
																double distance = be.getBlockPos().distSqr(player.blockPosition());
																if (distance < best) {
																	best = distance;
																	nearest = library;
																	nearestPos = be.getBlockPos();
																}
															}
														}
													}
													if (nearest == null) {
														context.getSource().sendFailure(net.minecraft.network.chat.Component
																.translatable("command.enchantment_resistance.no_library"));
														return 0;
													}
													nearest.enchantmentResistance$setKnowledge(server, nearestPos, target);
													context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component
															.translatable("command.enchantment_resistance.library_level_set", target), false);
													return 1;
												})))));
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.OpenLecternPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
                            // 返回讲台阅读页时同步清除服务端页面记忆，避免下次打开又自动跳回委托板。
                            if (lectern instanceof com.example.enchantmentresistance.ritual.LecternLibrary library) {
                                library.enchantmentResistance$setBoardPage(false);
                            }
							player.openMenu(lectern);
						}
					});
				});
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.RegisterLibraryPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.ritual.LecternLibrary library) {
							library.enchantmentResistance$register(server, pos);
							if (!library.enchantmentResistance$registerFailed()) {
								com.example.enchantmentresistance.Advancements.award(player, "first_library");
							}
							if (library.enchantmentResistance$registerFailed()) {
								player.sendOverlayMessage(net.minecraft.network.chat.Component
										.translatable("command.enchantment_resistance.library_exists"));
							}
						}
					});
				});

		// 委托板：接下委托（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.AcceptCommissionPayload.TYPE,
						com.example.enchantmentresistance.net.AcceptCommissionPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.AcceptCommissionPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.ritual.LecternBoard board) {
							board.enchantmentResistance$accept(player, payload.row());
						}
					});
				});

		// 委托板：打开菜单（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.OpenBoardPayload.TYPE,
						com.example.enchantmentresistance.net.OpenBoardPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.OpenBoardPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.menu.LecternInventory inventory) {
							if (server.getBlockEntity(pos)
									instanceof com.example.enchantmentresistance.ritual.LecternLibrary library) {
								library.enchantmentResistance$setBoardPage(true);
							}
							player.openMenu(new net.minecraft.world.SimpleMenuProvider(
									(id, inv, p) -> new com.example.enchantmentresistance.menu.BoardMenu(id, inv,
											inventory.enchantmentResistance$inventory(),
											net.minecraft.world.inventory.ContainerLevelAccess.create(server, pos),
											pos),
									net.minecraft.network.chat.Component.translatable("gui.enchantment_resistance.board.title")));
						}
					});
				});

		// 委托板：拒绝委托（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.RejectCommissionPayload.TYPE,
						com.example.enchantmentresistance.net.RejectCommissionPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.RejectCommissionPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.ritual.LecternBoard board) {
							board.enchantmentResistance$reject(payload.row());
						}
					});
				});

		// 委托板：重做仪式记录（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.RedoRecordPayload.TYPE,
						com.example.enchantmentresistance.net.RedoRecordPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.RedoRecordPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.ritual.LecternBoard board) {
							board.enchantmentResistance$redo(player, payload.index());
						}
					});
				});

		// 委托板：记录讲台页面（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.SetLecternPagePayload.TYPE,
						com.example.enchantmentresistance.net.SetLecternPagePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.SetLecternPagePayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.ritual.LecternLibrary library) {
							library.enchantmentResistance$setBoardPage(payload.boardPage());
						}
					});
				});

		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register(
				(dispatcher, registryAccess, environment) -> registerDebugCommands(dispatcher));

		// 附魔台实体书外观（服务端 → 客机）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.example.enchantmentresistance.net.EnchantBookVisualPayload.TYPE,
						com.example.enchantmentresistance.net.EnchantBookVisualPayload.CODEC);

		// 附魔方案（服务端 → 客机）：方案真身在服务端的世界级管理器里，客机只收展示用的一份
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.example.enchantmentresistance.net.EnchantPlanPayload.TYPE,
						com.example.enchantmentresistance.net.EnchantPlanPayload.CODEC);

		// 委托板：请求状态（客机 → 服务端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay()
				.register(com.example.enchantmentresistance.net.BoardQueryPayload.TYPE,
						com.example.enchantmentresistance.net.BoardQueryPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.example.enchantmentresistance.net.BoardStatePayload.TYPE,
						com.example.enchantmentresistance.net.BoardStatePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.example.enchantmentresistance.net.LecternPosPayload.TYPE,
						com.example.enchantmentresistance.net.LecternPosPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
				com.example.enchantmentresistance.net.BoardQueryPayload.TYPE, (payload, context) -> {
					var player = context.player();
					context.server().execute(() -> {
						if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
							return;
						}
						net.minecraft.core.BlockPos pos = payload.pos();
						double dx = player.getX() - (pos.getX() + 0.5);
						double dy = player.getY() - (pos.getY() + 0.5);
						double dz = player.getZ() - (pos.getZ() + 0.5);
						if (dx * dx + dy * dy + dz * dz > 64.0) {
							return;
						}
						if (server.getBlockEntity(pos)
								instanceof com.example.enchantmentresistance.ritual.LecternLibrary library
								&& library instanceof com.example.enchantmentresistance.ritual.LecternBoard board) {
							library.enchantmentResistance$tickAndSync(server, pos);
							net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
									com.example.enchantmentresistance.net.BoardStatePayload.of(pos, library, board));
						}
					});
				});

		LOGGER.info("enchantment_resistance: registered {} knowledge books", KnowledgeBooks.all().size());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static void registerDebugCommands(
			com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
		dispatcher.register(net.minecraft.commands.Commands.literal("enchantmentresistance")
				.requires(net.minecraft.commands.Commands.hasPermission(
						net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
				.then(net.minecraft.commands.Commands.literal("debug")
						.then(net.minecraft.commands.Commands.literal("book")
								.then(net.minecraft.commands.Commands.argument("enchantment",
												com.mojang.brigadier.arguments.StringArgumentType.string())
										.then(net.minecraft.commands.Commands.argument("max",
														com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10))
												.executes(EnchantmentResistance::debugBook))))
						.then(net.minecraft.commands.Commands.literal("gear")
								.then(net.minecraft.commands.Commands.argument("enchantment",
												com.mojang.brigadier.arguments.StringArgumentType.string())
										.then(net.minecraft.commands.Commands.argument("level",
														com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10))
												.executes(EnchantmentResistance::debugGear))))
						.then(net.minecraft.commands.Commands.literal("days")
								.then(net.minecraft.commands.Commands.argument("days",
												com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1000))
										.executes(EnchantmentResistance::debugDays)))));
	}

	/** /enchantmentresistance debug book <enchantment> <max>：给一本带突破词条的智识之书。 */
	private static int debugBook(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context) {
		var player = context.getSource().getPlayer();
		if (player == null) {
			return 0;
		}
		String raw = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "enchantment");
		int max = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "max");
		String id = raw.contains(":") ? raw : "minecraft:" + raw;
		var base = com.example.enchantmentresistance.item.KnowledgeBooks.all().stream()
					.filter(item -> {
						String key = com.example.enchantmentresistance.item.KnowledgeBooks.keyOf(
								new net.minecraft.world.item.ItemStack(item));
						return key != null && com.example.enchantmentresistance.item.KnowledgeBookLines.of(key).contains(id);
					})
					.findFirst()
					.orElse(com.example.enchantmentresistance.item.KnowledgeBooks.all().get(0));
		var stack = new net.minecraft.world.item.ItemStack(base);
		stack.set(com.example.enchantmentresistance.enchant.ModComponents.KNOWLEDGE_DATA,
				new com.example.enchantmentresistance.item.KnowledgeData(0, java.util.List.of(),
						java.util.List.of(new com.example.enchantmentresistance.item.KnowledgeData.Breakthrough(id, max))));
		player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
		context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component
				.literal("Gave a knowledge book with breakthrough: " + id + " -> " + max), false);
		return 1;
	}


	/** /enchantmentresistance debug days <days>：把 16 格内的图书馆计时往回拨。 */
	private static int debugDays(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context) {
		var player = context.getSource().getPlayer();
		if (player == null) {
			return 0;
		}
		int days = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "days");
		if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
			return 0;
		}
		int chunkX = player.blockPosition().getX() >> 4;
		int chunkZ = player.blockPosition().getZ() >> 4;
		int applied = 0;
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				for (var be : server.getChunk(chunkX + ox, chunkZ + oz).getBlockEntities().values()) {
					if (be instanceof com.example.enchantmentresistance.ritual.LecternLibrary library
							&& library.enchantmentResistance$registered()) {
						library.enchantmentResistance$skipDays(server, be.getBlockPos(), days);
						applied++;
					}
				}
			}
		}
		int total = applied;
		context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component
				.literal("Skipped " + days + " day(s) on " + total + " library(ies)"), false);
		return applied > 0 ? 1 : 0;
	}

	/** /enchantmentresistance debug gear <enchantment> <level>：给一把带指定附魔和「超越！」的钻石剑。 */
	private static int debugGear(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> context) {
		var player = context.getSource().getPlayer();
		if (player == null) {
			return 0;
		}
		String raw = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "enchantment");
		int level = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "level");
		String id = raw.contains(":") ? raw : "minecraft:" + raw;
		var lookup = context.getSource().getServer().registryAccess()
				.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		var holder = lookup.get(net.minecraft.resources.ResourceKey.create(
				net.minecraft.core.registries.Registries.ENCHANTMENT,
				net.minecraft.resources.Identifier.tryParse(id))).orElse(null);
		if (holder == null) {
			context.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Unknown enchantment: " + id));
			return 0;
		}
		var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
		var enchants = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
				net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
		enchants.set(holder, level);
		stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, enchants.toImmutable());
		stack.set(com.example.enchantmentresistance.enchant.ModComponents.LIMIT_BREAK,
				new com.example.enchantmentresistance.enchant.LimitBreak(java.util.Map.of(id, level)));
		com.example.enchantmentresistance.enchant.LimitBreaks.markTranscendence(stack);
		player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
		context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component
				.literal("Gave a diamond sword with " + id + " " + level + " and Transcendence"), false);
		return 1;
	}

}
