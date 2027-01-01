package io.github.flareofghast.villagershops.common.mixin;

import net.minecraft.world.inventory.MerchantContainer;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(MerchantContainer.class)
public interface MerchantContainerAccessor {
	@Accessor("selectionHint")
	int villagershops$selectionHint();
}
