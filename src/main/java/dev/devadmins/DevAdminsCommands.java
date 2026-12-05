package dev.devadmins;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.entity.EntityType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** Test commands for operators: /devadmins nightmare | stop | spawn administration [stage 0-3] | nights <n> */
public final class DevAdminsCommands {
	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(CommandManager.literal("devadmins")
				.requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
				.then(CommandManager.literal("nightmare").executes(ctx -> {
					ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
					boolean ok = Nightmare.start(p, p.getBlockPos());
					ctx.getSource().sendFeedback(() -> Text.literal(ok ? "Nightmare started." : "Already in a nightmare."), false);
					return ok ? 1 : 0;
				}))
				.then(CommandManager.literal("stop").executes(ctx -> {
					ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
					Nightmare.stop(p);
					return 1;
				}))
				.then(CommandManager.literal("spawn")
					.then(CommandManager.literal("administration")
						.executes(ctx -> spawn(ctx, Nightmare.current(ctx.getSource().getPlayerOrThrow())))
						.then(CommandManager.argument("stage", IntegerArgumentType.integer(0, 3))
							.executes(ctx -> spawn(ctx, ModEntities.forStage(IntegerArgumentType.getInteger(ctx, "stage")))))))
				.then(CommandManager.literal("nights")
					.then(CommandManager.argument("count", IntegerArgumentType.integer(0, 500)).executes(ctx -> {
						ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
						Progress.Data d = Progress.of(p.getUuid());
						d.nights = IntegerArgumentType.getInteger(ctx, "count");
						Progress.save();
						int stage = Progress.stage(d);
						ctx.getSource().sendFeedback(() -> Text.literal("Nights slept set to " + d.nights + " (Administration stage " + stage + ")."), false);
						return 1;
					})))));
	}

	private static int spawn(CommandContext<ServerCommandSource> ctx, EntityType<? extends AdminEntity> type) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
		boolean ok = Nightmare.spawnNear(p, type, 12.0);
		ctx.getSource().sendFeedback(() -> Text.literal(ok ? "Spawned." : "No room to spawn."), false);
		return ok ? 1 : 0;
	}

	private DevAdminsCommands() {
	}
}
