package io.github.flareofghast.villagershops.common.mixin;

import io.github.flareofghast.villagershops.common.Professions;
import io.github.flareofghast.villagershops.common.ShopChanges;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin implements ShopChanges {
	@Unique private long villagershops$revision;

	@Override
	public long villagershops$shopRevision() {
		return villagershops$revision;
	}

	@Override
	public void villagershops$configChanged() {
		villagershops$revision++;
	}

	@Inject(method = "sendBlockUpdated", at = @At("HEAD"))
	private void villagershops$shopChanged(BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo ci) {
		if (Professions.watches(before.getBlock()) || Professions.watches(after.getBlock())) villagershops$revision++;
	}
}
