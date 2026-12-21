package dev.optium;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.Permissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static net.minecraft.commands.Commands.literal;

public final class Optium implements ModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("Optium");
	private static final Path CONFIG_PATH = net.fabricmc.loader.api.FabricLoader.getInstance()
			.getConfigDir()
			.resolve("optium.json");
	private static final Path FIRST_START_MARKER = CONFIG_PATH.resolveSibling(".optium-first-start");

	private static OptiumConfig activeConfig;
	private static AdaptiveViewDistance adaptiveViewDistance;

	@Override
	public void onInitialize() {
		dev.optium.update.AutoUpdater.checkForUpdates();
		ServerLifecycleEvents.SERVER_STARTED.register(Optium::loadAndApplyAtStartup);
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(literal("optium")
						.requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
						.then(literal("reload").executes(context -> reload(context.getSource())))
						.then(literal("status").executes(context -> status(context.getSource())))));
	}

	private static void loadAndApplyAtStartup(MinecraftServer server) {
		server.addTickable(() -> sampleServer(server));
		boolean firstStart = Files.notExists(FIRST_START_MARKER);
		try {
			apply(server, OptiumConfig.load(CONFIG_PATH));
			if (firstStart) {
				logFirstStartBanner();
				try {
					Files.createFile(FIRST_START_MARKER);
				} catch (IOException exception) {
					LOGGER.warn("Could not write Optium first-start marker {}.", FIRST_START_MARKER, exception);
				}
			}
		} catch (IOException | IllegalArgumentException exception) {
			LOGGER.error("Could not load Optium settings from {}. The server's existing distances are unchanged.",
					CONFIG_PATH, exception);
		}
	}

	private static void logFirstStartBanner() {
		String version = FabricLoader.getInstance().getModContainer("optium")
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("dev");
		String banner = String.join("\n",
				"",
				"",
				"   ___   ____   _____  ___  _   _  __  __",
				"  / _ \\ |  _ \\ |_   _||_ _|| | | ||  \\/  |",
				" | | | || |_) |  | |   | | | | | || |\\/| |",
				" | |_| ||  __/   | |   | | | |_| || |  | |",
				"  \\___/ |_|      |_|  |___| \\___/ |_|  |_|",
				"",
				" Optium " + version + " - adaptive server performance control",
				" Thanks for installing! Settings live in config/optium.json.",
				" Edit them or run /optium reload to change view and simulation distance."
		);
		LOGGER.info("\n{}", banner);
	}

	private static int reload(CommandSourceStack source) {
		try {
			OptiumConfig config = OptiumConfig.load(CONFIG_PATH);
			apply(source.getServer(), config);
			source.sendSuccess(
					() -> Component.literal("Optium reloaded: view distance %d (adaptive %s), simulation distance %d."
							.formatted(config.viewDistance(), config.adaptiveViewDistance() ? "on" : "off",
									config.simulationDistance())),
					false);
			return Command.SINGLE_SUCCESS;
		} catch (IOException | IllegalArgumentException exception) {
			LOGGER.error("Could not reload Optium settings from {}.", CONFIG_PATH, exception);
			source.sendFailure(Component.literal("Optium could not reload its settings: " + exception.getMessage()));
			return 0;
		}
	}

	private static int status(CommandSourceStack source) {
		MinecraftServer server = source.getServer();
		OptiumConfig config = activeConfig;
		AdaptiveViewDistance controller = adaptiveViewDistance;
		if (config == null || controller == null) {
			source.sendFailure(Component.literal("Optium settings are not loaded yet."));
			return 0;
		}

		double tickTimeMs = server.getAverageTickTimeNanos() / 1_000_000.0;
		source.sendSuccess(() -> Component.literal(
				"Optium: view distance %d/%d (minimum %d), simulation distance %d, adaptive %s, average tick %.1f ms."
						.formatted(server.getPlayerList().getViewDistance(), controller.maximumDistance(),
								controller.minimumDistance(), server.getPlayerList().getSimulationDistance(),
								config.adaptiveViewDistance() ? "on" : "off", tickTimeMs)), false);
		return Command.SINGLE_SUCCESS;
	}

	private static void sampleServer(MinecraftServer server) {
		OptiumConfig config = activeConfig;
		AdaptiveViewDistance controller = adaptiveViewDistance;
		if (config == null || controller == null || !config.adaptiveViewDistance()
				|| server.getTickCount() % config.sampleIntervalTicks() != 0) {
			return;
		}

		int previousDistance = server.getPlayerList().getViewDistance();
		double tickTimeMs = server.getAverageTickTimeNanos() / 1_000_000.0;
		int nextDistance = controller.sample(tickTimeMs);
		if (nextDistance != previousDistance) {
			server.getPlayerList().setViewDistance(nextDistance);
			LOGGER.info("Adjusted view distance from {} to {} after sustained {} server tick time ({}, minimum {}).",
					previousDistance, nextDistance, nextDistance < previousDistance ? "high" : "healthy",
					tickTimeMs + " ms", controller.minimumDistance());
		}
	}

	private static void apply(MinecraftServer server, OptiumConfig config) {
		activeConfig = config;
		OptiumBlockEntityTicks.setInterval(config.blockEntityTickInterval());
		adaptiveViewDistance = new AdaptiveViewDistance(config);
		server.getPlayerList().setViewDistance(config.viewDistance());
		server.getPlayerList().setSimulationDistance(config.simulationDistance());
		LOGGER.info("Applied Optium settings: view distance {}, simulation distance {}, adaptive view distance {}.",
				config.viewDistance(), config.simulationDistance(), config.adaptiveViewDistance() ? "enabled" : "disabled");
	}
}
