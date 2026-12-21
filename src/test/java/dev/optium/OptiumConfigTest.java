package dev.optium;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class OptiumConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void createsDefaultsWhenConfigDoesNotExist() throws IOException {
		Path configPath = tempDir.resolve("optium.json");

		OptiumConfig config = OptiumConfig.load(configPath);

		assertEquals(10, config.viewDistance());
		assertEquals(6, config.simulationDistance());
		assertTrue(config.adaptiveViewDistance());
		assertEquals(6, config.minimumViewDistance());
		assertEquals(10, config.blockEntityTickInterval());
		assertTrue(Files.exists(configPath));
	}

	@Test
	void loadsConfiguredDistances() throws IOException {
		Path configPath = tempDir.resolve("optium.json");
		Files.writeString(configPath,
				"{\"viewDistance\":12,\"simulationDistance\":8}",
				StandardCharsets.UTF_8);

		OptiumConfig config = OptiumConfig.load(configPath);

		assertEquals(12, config.viewDistance());
		assertEquals(8, config.simulationDistance());
	}

	@Test
	void rejectsSimulationDistanceGreaterThanViewDistance() throws IOException {
		Path configPath = tempDir.resolve("optium.json");
		Files.writeString(configPath,
				"{\"viewDistance\":6,\"simulationDistance\":8}",
				StandardCharsets.UTF_8);

		assertThrows(IllegalArgumentException.class, () -> OptiumConfig.load(configPath));
	}

	@Test
	void rejectsDistancesOutsideSupportedRange() throws IOException {
		Path configPath = tempDir.resolve("optium.json");
		Files.writeString(configPath,
				"{\"viewDistance\":1,\"simulationDistance\":1}",
				StandardCharsets.UTF_8);

		assertThrows(IllegalArgumentException.class, () -> OptiumConfig.load(configPath));
	}

	@Test
	void rejectsRecoveryThresholdAboveOverloadThreshold() throws IOException {
		Path configPath = tempDir.resolve("optium.json");
		Files.writeString(configPath,
				"{\"highTickTimeMs\":30,\"recoveryTickTimeMs\":35}",
				StandardCharsets.UTF_8);

		assertThrows(IllegalArgumentException.class, () -> OptiumConfig.load(configPath));
	}
}
