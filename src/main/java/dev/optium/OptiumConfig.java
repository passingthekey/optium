package dev.optium;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class OptiumConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int MIN_DISTANCE = 2;
	private static final int MAX_DISTANCE = 32;

	private int viewDistance = 10;
	private int simulationDistance = 6;
	private boolean adaptiveViewDistance = true;
	private int minimumViewDistance = 6;
	private double highTickTimeMs = 45.0;
	private double recoveryTickTimeMs = 32.0;
	private int overloadedSamplesToReduce = 2;
	private int healthySamplesToIncrease = 6;
	private int sampleIntervalTicks = 100;
	private int blockEntityTickInterval = BlockEntityTickScheduler.DEFAULT_INTERVAL;

	public static OptiumConfig load(Path path) throws IOException {
		if (Files.notExists(path)) {
			OptiumConfig defaults = new OptiumConfig();
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(defaults, writer);
			}
			return defaults;
		}

		final OptiumConfig config;
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			config = GSON.fromJson(reader, OptiumConfig.class);
		} catch (JsonParseException exception) {
			throw new IllegalArgumentException("The config file is not valid JSON.", exception);
		}

		if (config == null) {
			throw new IllegalArgumentException("The config file must contain a JSON object.");
		}
		if (config.blockEntityTickInterval == 0) {
			config.blockEntityTickInterval = BlockEntityTickScheduler.DEFAULT_INTERVAL;
		}
		config.validate();
		return config;
	}

	private void validate() {
		if (viewDistance < MIN_DISTANCE || viewDistance > MAX_DISTANCE) {
			throw new IllegalArgumentException("viewDistance must be between 2 and 32.");
		}
		if (simulationDistance < MIN_DISTANCE || simulationDistance > MAX_DISTANCE) {
			throw new IllegalArgumentException("simulationDistance must be between 2 and 32.");
		}
		if (simulationDistance > viewDistance) {
			throw new IllegalArgumentException("simulationDistance cannot exceed viewDistance.");
		}
		if (minimumViewDistance < MIN_DISTANCE || minimumViewDistance > viewDistance) {
			throw new IllegalArgumentException("minimumViewDistance must be between 2 and viewDistance.");
		}
		if (!Double.isFinite(highTickTimeMs) || !Double.isFinite(recoveryTickTimeMs)
				|| recoveryTickTimeMs < 1 || highTickTimeMs <= recoveryTickTimeMs) {
			throw new IllegalArgumentException("highTickTimeMs must be greater than a positive recoveryTickTimeMs.");
		}
		if (overloadedSamplesToReduce < 1 || overloadedSamplesToReduce > 100) {
			throw new IllegalArgumentException("overloadedSamplesToReduce must be between 1 and 100.");
		}
		if (healthySamplesToIncrease < 1 || healthySamplesToIncrease > 100) {
			throw new IllegalArgumentException("healthySamplesToIncrease must be between 1 and 100.");
		}
		if (sampleIntervalTicks < 20 || sampleIntervalTicks > 1200) {
			throw new IllegalArgumentException("sampleIntervalTicks must be between 20 and 1200.");
		}
		if (blockEntityTickInterval < 1 || blockEntityTickInterval > 20) {
			throw new IllegalArgumentException("blockEntityTickInterval must be between 1 and 20.");
		}
	}

	public int viewDistance() {
		return viewDistance;
	}

	public int simulationDistance() {
		return simulationDistance;
	}

	public boolean adaptiveViewDistance() {
		return adaptiveViewDistance;
	}

	public int minimumViewDistance() {
		return minimumViewDistance;
	}

	public double highTickTimeMs() {
		return highTickTimeMs;
	}

	public double recoveryTickTimeMs() {
		return recoveryTickTimeMs;
	}

	public int overloadedSamplesToReduce() {
		return overloadedSamplesToReduce;
	}

	public int healthySamplesToIncrease() {
		return healthySamplesToIncrease;
	}

	public int sampleIntervalTicks() {
		return sampleIntervalTicks;
	}

	public int blockEntityTickInterval() {
		return blockEntityTickInterval;
	}
}
