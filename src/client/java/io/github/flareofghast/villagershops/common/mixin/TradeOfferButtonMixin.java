package io.github.flareofghast.villagershops.common.mixin;

import io.github.flareofghast.villagershops.common.client.VillagerShopsClient;
import io.github.flareofghast.villagershops.professions.librarian.client.ShelfBadges;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.minecraft.client.gui.screens.inventory.MerchantScreen$TradeOfferButton")
public abstract class TradeOfferButtonMixin implements VillagerShopsClient.OfferRow {
	@Unique private MerchantMenu villagershops$menu;
	@Unique private int villagershops$index;

	@Override
	public void villagershops$bind(MerchantMenu menu, int index) {
		villagershops$menu = menu;
		villagershops$index = index;
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	private void villagershops$drawSource(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		var icon = ShelfBadges.icon(villagershops$menu, villagershops$index);
		if (icon.isEmpty()) return;
		var row = (AbstractWidget) (Object) this;
		var pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(row.getRight() - 10, row.getBottom() - 10);
		pose.scale(0.5625f);
		graphics.fakeItem(icon, 0, 0);
		pose.popMatrix();
	}
}
