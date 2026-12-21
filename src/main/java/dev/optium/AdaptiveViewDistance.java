package dev.optium;

final class AdaptiveViewDistance {
	private final int maximumDistance;
	private final int minimumDistance;
	private final int overloadedSamplesToReduce;
	private final int healthySamplesToIncrease;
	private final double highTickTimeMs;
	private final double recoveryTickTimeMs;

	private int currentDistance;
	private int overloadedSamples;
	private int healthySamples;

	AdaptiveViewDistance(OptiumConfig config) {
		maximumDistance = config.viewDistance();
		minimumDistance = config.minimumViewDistance();
		overloadedSamplesToReduce = config.overloadedSamplesToReduce();
		healthySamplesToIncrease = config.healthySamplesToIncrease();
		highTickTimeMs = config.highTickTimeMs();
		recoveryTickTimeMs = config.recoveryTickTimeMs();
		currentDistance = maximumDistance;
	}

	int currentDistance() {
		return currentDistance;
	}

	int maximumDistance() {
		return maximumDistance;
	}

	int minimumDistance() {
		return minimumDistance;
	}

	int sample(double tickTimeMs) {
		if (!Double.isFinite(tickTimeMs) || tickTimeMs < 0) {
			resetSamples();
			return currentDistance;
		}

		if (tickTimeMs >= highTickTimeMs) {
			healthySamples = 0;
			overloadedSamples++;
			if (overloadedSamples >= overloadedSamplesToReduce) {
				overloadedSamples = 0;
				currentDistance = Math.max(minimumDistance, currentDistance - 1);
			}
		} else if (tickTimeMs <= recoveryTickTimeMs) {
			overloadedSamples = 0;
			healthySamples++;
			if (healthySamples >= healthySamplesToIncrease) {
				healthySamples = 0;
				currentDistance = Math.min(maximumDistance, currentDistance + 1);
			}
		} else {
			resetSamples();
		}

		return currentDistance;
	}

	private void resetSamples() {
		overloadedSamples = 0;
		healthySamples = 0;
	}
}
