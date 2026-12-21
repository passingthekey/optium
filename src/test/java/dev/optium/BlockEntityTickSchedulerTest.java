package dev.optium;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class BlockEntityTickSchedulerTest {
	@Test
	void spreadsPositionsAcrossIntervalsAndTicksEachPositionOncePerInterval() {
		BlockEntityTickScheduler scheduler = new BlockEntityTickScheduler(10);
		Map<Long, Integer> ticksPerPosition = new HashMap<>();
		int[] ticksPerGameTick = new int[10];

		for (int tick = 0; tick < 100; tick++) {
			for (int x = 0; x < 10; x++) {
				BlockPos pos = new BlockPos(x, 64, 0);
				if (scheduler.shouldTick(tick, pos)) {
					ticksPerPosition.merge(pos.asLong(), 1, Integer::sum);
					ticksPerGameTick[tick % 10]++;
				}
			}
		}

		assertEquals(10, ticksPerPosition.size());
		assertTrue(ticksPerPosition.values().stream().allMatch(count -> count == 10));
		assertTrue(java.util.Arrays.stream(ticksPerGameTick).allMatch(count -> count == 10));
	}

	@Test
	void intervalOneTicksEveryGameTick() {
		BlockEntityTickScheduler scheduler = new BlockEntityTickScheduler(1);

		assertTrue(scheduler.shouldTick(0, new BlockPos(1, 2, 3)));
		assertTrue(scheduler.shouldTick(1, new BlockPos(1, 2, 3)));
	}

	@Test
	void rejectsInvalidIntervals() {
		assertThrows(IllegalArgumentException.class, () -> new BlockEntityTickScheduler(0));
		assertThrows(IllegalArgumentException.class, () -> new BlockEntityTickScheduler(21));
	}
}
