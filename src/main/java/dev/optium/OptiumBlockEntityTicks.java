package dev.optium;

import net.minecraft.core.BlockPos;

public final class OptiumBlockEntityTicks {
	private static volatile BlockEntityTickScheduler scheduler =
			new BlockEntityTickScheduler(BlockEntityTickScheduler.DEFAULT_INTERVAL);

	private OptiumBlockEntityTicks() {
	}

	public static boolean shouldTick(long gameTime, BlockPos pos) {
		return scheduler.shouldTick(gameTime, pos);
	}

	public static void setInterval(int interval) {
		scheduler = new BlockEntityTickScheduler(interval);
	}
}
