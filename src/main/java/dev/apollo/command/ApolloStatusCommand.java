package dev.apollo.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.apollo.bootstrap.ApolloKernel;
import dev.apollo.region.Region;
import dev.apollo.region.RegionState;
import dev.apollo.schedule.TickStats;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;

public final class ApolloStatusCommand {
	private ApolloStatusCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context, Commands.CommandSelection selection) {
		dispatcher.register(
			Commands.literal("apollo")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
				.executes(ctx -> overview(ctx.getSource()))
				.then(Commands.literal("status").executes(ctx -> overview(ctx.getSource())))
				.then(Commands.literal("heat").executes(ctx -> heat(ctx.getSource())))
				.then(Commands.literal("graph").executes(ctx -> graph(ctx.getSource())))
				.then(
					Commands.literal("region")
						.then(
							Commands.argument("id", IntegerArgument.integer(1))
								.executes(ctx -> region(ctx.getSource(), IntegerArgument.getInteger(ctx, "id")))
						)
				)
		);
	}

	private static int overview(CommandSourceStack source) {
		if (!ApolloKernel.isRunning()) {
			source.sendFailure(label("Apollo is not running", ChatFormatting.RED));
			return 0;
		}

		ApolloKernel kernel = ApolloKernel.get();
		MinecraftServer server = kernel.server();
		TickStats global = kernel.global().stats();
		double mspt = server.getAverageTickTimeNanos() / 1_000_000.0;
		double tps = tpsOf(mspt, server.tickRateManager().tickrate());
		List<Region> regions = kernel.allRegions();

		MutableComponent report = Component.empty();
		report.append(header("APOLLO"));
		report.append(Component.literal("\n"));
		report.append(pair("TPS", format1(tps), tpsColor(tps, server.tickRateManager().tickrate())));
		report.append(gap());
		report.append(pair("MSPT", format1(mspt) + " ms", msptColor(mspt)));
		report.append(Component.literal("\n"));
		report.append(pair("Global", format1(global.msptAvg()) + " ms", msptColor(global.msptAvg())));
		report.append(gap());
		report.append(pair("Regions", Integer.toString(regions.size()), ChatFormatting.WHITE));
		report.append(gap());
		report.append(pair("Workers", Integer.toString(kernel.scheduler().threads()), ChatFormatting.WHITE));

		report.append(gap());
		boolean barrier = kernel.scheduler().barrierMode();
		report.append(pair("Mode", barrier ? "barrier" : "independent", barrier ? ChatFormatting.WHITE : ChatFormatting.GOLD));

		int merges = kernel.astrom().stalledMerges();
		if (merges > 0) {
			report.append(Component.literal("\n"));
			report.append(pair("Merges waiting", Integer.toString(merges), ChatFormatting.GOLD));
		}

		if (regions.isEmpty()) {
			report.append(Component.literal("\n"));
			report.append(label("No regions yet", ChatFormatting.GRAY));
		} else {
			for (Region region : regions) {
				report.append(Component.literal("\n"));
				report.append(regionLine(region));
			}
		}

		source.sendSuccess(() -> report, false);
		return regions.size();
	}

	private static int heat(CommandSourceStack source) {
		if (!ApolloKernel.isRunning()) {
			source.sendFailure(label("Apollo is not running", ChatFormatting.RED));
			return 0;
		}
		MutableComponent report = Component.empty();
		report.append(header("HEAT"));
		for (Region region : ApolloKernel.get().allRegions()) {
			report.append(Component.literal("\n"));
			report.append(label("#" + region.id() + " ", ChatFormatting.YELLOW));
			report.append(label(format1(region.stats().msptAvg()) + " ms", msptColor(region.stats().msptAvg())));
			report.append(label("  score " + format1(region.score()), ChatFormatting.GRAY));
			report.append(label("  " + region.lastTopologyReason(), ChatFormatting.AQUA));
		}
		source.sendSuccess(() -> report, false);
		return 1;
	}

	private static int graph(CommandSourceStack source) {
		if (!ApolloKernel.isRunning()) {
			source.sendFailure(label("Apollo is not running", ChatFormatting.RED));
			return 0;
		}
		MutableComponent report = Component.empty();
		report.append(header("GRAPH"));
		for (Region region : ApolloKernel.get().allRegions()) {
			report.append(Component.literal("\n"));
			report.append(label("#" + region.id(), ChatFormatting.YELLOW));
			report.append(label("  mail " + region.mailbox().pending(), ChatFormatting.WHITE));
			report.append(label("  neighbors", ChatFormatting.GRAY));
			for (Region neighbor : ApolloKernel.get().regionizer(region.level()).neighbors(region)) {
				report.append(label(" #" + neighbor.id(), ChatFormatting.AQUA));
			}
		}
		int merges = ApolloKernel.get().astrom().stalledMerges();
		if (merges > 0) {
			report.append(Component.literal("\n"));
			report.append(pair("Merges waiting", Integer.toString(merges), ChatFormatting.GOLD));
		}
		source.sendSuccess(() -> report, false);
		return 1;
	}

	private static int region(CommandSourceStack source, int id) {
		if (!ApolloKernel.isRunning()) {
			source.sendFailure(label("Apollo is not running", ChatFormatting.RED));
			return 0;
		}
		Region region = ApolloKernel.get().regionById(id);
		if (region == null) {
			source.sendFailure(label("Unknown region " + id, ChatFormatting.RED));
			return 0;
		}

		TickStats stats = region.stats();
		double tps = Math.min(stats.tps(), region.tickRate());
		MutableComponent report = Component.empty();
		report.append(header("REGION " + region.id()));
		report.append(Component.literal("\n"));
		report.append(label(dimensionName(region), ChatFormatting.AQUA));
		report.append(gap());
		report.append(label(stateName(region.state()), stateColor(region.state())));
		report.append(Component.literal("\n"));
		report.append(pair("TPS", format1(tps), tpsColor(tps, region.tickRate())));
		report.append(gap());
		report.append(pair("MSPT", format1(stats.msptAvg()) + " / " + format1(stats.msptMax()) + " ms", msptColor(stats.msptAvg())));
		report.append(Component.literal("\n"));
		report.append(pair("Chunks", Integer.toString(region.data().chunkCount()), ChatFormatting.WHITE));
		report.append(gap());
		report.append(pair("Entities", Integer.toString(region.data().entities().size()), ChatFormatting.WHITE));
		if (region.tickRate() != 20) {
			report.append(Component.literal("\n"));
			report.append(pair("Tick rate", Integer.toString(region.tickRate()), ChatFormatting.GOLD));
		}
		if (region.mailbox().pending() > 0) {
			report.append(Component.literal("\n"));
			report.append(pair("Mailbox", Integer.toString(region.mailbox().pending()), ChatFormatting.GOLD));
		}

		source.sendSuccess(() -> report, false);
		return 1;
	}

	private static MutableComponent regionLine(Region region) {
		TickStats stats = region.stats();
		double tps = Math.min(stats.tps(), region.tickRate());
		MutableComponent line = Component.empty();
		line.append(label("#" + region.id(), ChatFormatting.YELLOW));
		line.append(Component.literal(" "));
		line.append(label(pad(dimensionName(region), 10), ChatFormatting.AQUA));
		line.append(label(padLeft(format1(tps), 5), tpsColor(tps, region.tickRate())));
		line.append(label(" TPS  ", ChatFormatting.GRAY));
		line.append(label(padLeft(format1(stats.msptAvg()), 5), msptColor(stats.msptAvg())));
		line.append(label(" ms (max " + format1(stats.msptMax()) + ")", ChatFormatting.GRAY));
		if (region.state() != RegionState.READY) {
			line.append(Component.literal("  "));
			line.append(label(stateName(region.state()), stateColor(region.state())));
		}
		if (region.tickRate() != 20) {
			line.append(label("  @" + region.tickRate(), ChatFormatting.GOLD));
		}
		return line;
	}

	private static MutableComponent header(String title) {
		MutableComponent line = Component.empty();
		line.append(label("[ ", ChatFormatting.DARK_AQUA));
		line.append(label(title, ChatFormatting.AQUA, ChatFormatting.BOLD));
		line.append(label(" ]", ChatFormatting.DARK_AQUA));
		return line;
	}

	private static MutableComponent pair(String name, String value, ChatFormatting valueColor) {
		MutableComponent line = Component.empty();
		line.append(label(name + ": ", ChatFormatting.YELLOW));
		line.append(label(value, valueColor));
		return line;
	}

	private static MutableComponent gap() {
		return label("   ", ChatFormatting.GRAY);
	}

	private static MutableComponent label(String text, ChatFormatting... colors) {
		return Component.literal(text).withStyle(colors);
	}

	private static String dimensionName(Region region) {
		String path = region.level().dimension().identifier().getPath();
		return switch (path) {
			case "the_nether" -> "nether";
			case "the_end" -> "end";
			default -> path;
		};
	}

	private static String stateName(RegionState state) {
		return state.name().toLowerCase(Locale.ROOT);
	}

	private static ChatFormatting stateColor(RegionState state) {
		return switch (state) {
			case READY -> ChatFormatting.GREEN;
			case TICKING -> ChatFormatting.AQUA;
			case TRANSIENT -> ChatFormatting.GOLD;
			case DEAD -> ChatFormatting.RED;
		};
	}

	private static ChatFormatting tpsColor(double tps, double target) {
		if (tps >= target * 0.95) {
			return ChatFormatting.GREEN;
		}
		if (tps >= target * 0.75) {
			return ChatFormatting.GOLD;
		}
		return ChatFormatting.RED;
	}

	private static ChatFormatting msptColor(double mspt) {
		if (mspt <= 40.0) {
			return ChatFormatting.GREEN;
		}
		if (mspt <= 50.0) {
			return ChatFormatting.GOLD;
		}
		return ChatFormatting.RED;
	}

	private static double tpsOf(double mspt, float tickRate) {
		if (mspt <= 0.0) {
			return tickRate;
		}
		return Math.min(tickRate, 1000.0 / mspt);
	}

	private static String format1(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static String pad(String text, int width) {
		if (text.length() >= width) {
			return text;
		}
		return text + " ".repeat(width - text.length());
	}

	private static String padLeft(String text, int width) {
		if (text.length() >= width) {
			return text;
		}
		return " ".repeat(width - text.length()) + text;
	}
}
