package dev.optium;

import net.minecraft.core.BlockPos;

public final class BlockEntityTickScheduler {
	public static final int DEFAULT_INTERVAL = 10;

	private final int interval;

	public BlockEntityTickScheduler(int interval) {
		if (interval < 1 || interval > 20) {
			throw new IllegalArgumentException("blockEntityTickInterval must be between 1 and 20.");
		}
		this.interval = interval;
	}

	public boolean shouldTick(long gameTime, BlockPos pos) {
		return Math.floorMod(gameTime + phase(pos), interval) == 0;
	}

	private int phase(BlockPos pos) {
		int xPhase = Math.floorMod(pos.getX(), interval);
		int yPhase = Math.floorMod(pos.getY(), interval);
		int zPhase = Math.floorMod(pos.getZ(), interval);
		return Math.floorMod(xPhase + 3 * yPhase + 7 * zPhase, interval);
	}
}
