package com.michele.eclipse;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * {@code /eclipse start|stop|status}, also reachable as {@code /eclissi}.
 * Durations are given in seconds because that is what anyone setting one up
 * actually thinks in.
 */
public final class EclipseCommand {

	private static final int DEFAULT_DURATION = 150;
	private static final int DEFAULT_TOTALITY = 30;
	private static final int MIN_DURATION = 10;
	private static final int MAX_DURATION = 3600;

	private EclipseCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("eclipse")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("start")
						.executes(ctx -> start(ctx.getSource(), DEFAULT_DURATION, DEFAULT_TOTALITY))
						.then(Commands.argument("durata", IntegerArgumentType.integer(MIN_DURATION, MAX_DURATION))
								.executes(ctx -> {
									int duration = IntegerArgumentType.getInteger(ctx, "durata");
									return start(ctx.getSource(), duration, defaultTotality(duration));
								})
								.then(Commands.argument("totalita", IntegerArgumentType.integer(1, MAX_DURATION))
										.executes(ctx -> start(ctx.getSource(),
												IntegerArgumentType.getInteger(ctx, "durata"),
												IntegerArgumentType.getInteger(ctx, "totalita"))))))
				.then(Commands.literal("stop").executes(ctx -> stop(ctx.getSource())))
				.then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));

		LiteralCommandNode<CommandSourceStack> node = dispatcher.register(root);
		dispatcher.register(Commands.literal("eclissi")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.redirect(node));
	}

	private static int defaultTotality(int duration) {
		return Mth.clamp(Math.round(duration * 0.2F), 1, Math.max(1, duration - 4));
	}

	private static int start(CommandSourceStack source, int durationSeconds, int totalitySeconds) {
		if (totalitySeconds > durationSeconds - 4) {
			source.sendFailure(Component.translatable("commands.eclipse.totality_too_long", durationSeconds - 4));
			return 0;
		}

		ServerLevel level = source.getLevel();
		int total = durationSeconds * 20;
		int totality = totalitySeconds * 20;
		int side = (total - totality) / 2;

		EclipseSchedule schedule = EclipseSchedule.create(level.getGameTime(), side, totality,
				total - totality - side, randomPathAngle(level.getRandom()));
		ServerEclipses.start(level, schedule);

		source.sendSuccess(() -> Component.translatable("commands.eclipse.started", durationSeconds, totalitySeconds)
				.withStyle(ChatFormatting.GOLD), true);

		if (!isDaylight(level)) {
			source.sendSuccess(() -> Component.translatable("commands.eclipse.night_warning")
					.withStyle(ChatFormatting.YELLOW), false);
		}
		return 1;
	}

	private static int stop(CommandSourceStack source) {
		if (!ServerEclipses.stop(source.getLevel(), ServerEclipses.ABORT_TICKS)) {
			source.sendFailure(Component.translatable("commands.eclipse.none_running"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("commands.eclipse.stopping")
				.withStyle(ChatFormatting.GOLD), true);
		return 1;
	}

	private static int status(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		EclipseSchedule schedule = ServerEclipses.get(level);
		if (schedule == null) {
			source.sendSuccess(() -> Component.translatable("commands.eclipse.status_idle"), false);
			return 0;
		}

		long now = level.getGameTime();
		float elapsed = schedule.elapsed(now, 0.0F);
		int coverage = Math.round(schedule.coverage(now, 0.0F) * 100.0F);
		int remaining = Math.max(0, Mth.ceil((schedule.totalTicks() - elapsed) / 20.0F));

		source.sendSuccess(() -> Component.translatable("commands.eclipse.status_running", coverage, remaining)
				.withStyle(ChatFormatting.GOLD), false);
		return 1;
	}

	/**
	 * A diagonal crossing, in one of the four quadrants. Kept away from the axes
	 * so the moon never slides across as a flat shutter.
	 */
	private static float randomPathAngle(RandomSource random) {
		float diagonal = (float)Math.toRadians(25.0 + random.nextFloat() * 40.0);
		return diagonal + (float)(Math.PI / 2.0) * random.nextInt(4);
	}

	private static boolean isDaylight(ServerLevel level) {
		long time = level.getDayTime() % 24000L;
		return time < 12200L || time > 22800L;
	}
}
