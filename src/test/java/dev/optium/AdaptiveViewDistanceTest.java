package dev.optium;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class AdaptiveViewDistanceTest {
	@Test
	void reducesDistanceOnlyAfterSustainedOverloadAndHonorsMinimum() throws IOException {
		AdaptiveViewDistance controller = controller(6, 4, 2, 2);

		assertEquals(6, controller.sample(50));
		assertEquals(5, controller.sample(50));
		assertEquals(5, controller.sample(50));
		assertEquals(4, controller.sample(50));
		assertEquals(4, controller.sample(50));
	}

	@Test
	void recoversOneStepAfterSustainedHealthyTicks() throws IOException {
		AdaptiveViewDistance controller = controller(6, 4, 2, 2);
		controller.sample(50);
		controller.sample(50);
		controller.sample(50);
		controller.sample(50);

		assertEquals(4, controller.sample(20));
		assertEquals(5, controller.sample(20));
		assertEquals(5, controller.sample(20));
		assertEquals(6, controller.sample(20));
		assertEquals(6, controller.sample(20));
	}

	@Test
	void ignoresInvalidSamplesAndResetsStreaksForNeutralLoad() throws IOException {
		AdaptiveViewDistance controller = controller(6, 4, 2, 2);

		assertEquals(6, controller.sample(50));
		assertEquals(6, controller.sample(Double.NaN));
		assertEquals(6, controller.sample(50));
		assertEquals(6, controller.sample(38));
		assertEquals(6, controller.sample(50));
	}

	private static AdaptiveViewDistance controller(int viewDistance, int minimumViewDistance,
			int overloadedSamplesToReduce, int healthySamplesToIncrease) throws IOException {
		Path config = Files.createTempFile("optium-test", ".json");
		try {
			Files.writeString(config, """
					{"viewDistance":%d,"minimumViewDistance":%d,"overloadedSamplesToReduce":%d,"healthySamplesToIncrease":%d}
					""".formatted(viewDistance, minimumViewDistance, overloadedSamplesToReduce, healthySamplesToIncrease));
			return new AdaptiveViewDistance(OptiumConfig.load(config));
		} finally {
			Files.deleteIfExists(config);
		}
	}
}
