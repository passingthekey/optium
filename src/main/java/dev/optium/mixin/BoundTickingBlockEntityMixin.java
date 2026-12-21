package dev.optium.mixin;

import dev.optium.OptiumBlockEntityTicks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class BoundTickingBlockEntityMixin {
	@Shadow @Final private BlockEntity blockEntity;
	@Unique private long optium$lastTickedGameTime = Long.MIN_VALUE;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void optium$staggerBlockEntityTicks(CallbackInfo callbackInfo) {
		if (!blockEntity.hasLevel() || blockEntity.isRemoved()) {
			return;
		}

		long gameTime = blockEntity.getLevel().getGameTime();
		BlockPos pos = blockEntity.getBlockPos();
		if (!OptiumBlockEntityTicks.shouldTick(gameTime, pos)) {
			callbackInfo.cancel();
			return;
		}

		if (optium$lastTickedGameTime == gameTime) {
			callbackInfo.cancel();
			return;
		}
		optium$lastTickedGameTime = gameTime;
	}
}
