package io.github.flareofghast.villagershops.common.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.flareofghast.villagershops.common.ShopSession;
import io.github.flareofghast.villagershops.common.VillagerShop;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Villager.class)
public abstract class VillagerTradeMixin implements ShopSession.Access {
	@Unique private ShopSession villagershops$session;

	@Override public ShopSession villagershops$current() {
		if (villagershops$session == null || !villagershops$session.current()) {
			villagershops$session = new ShopSession((Villager) (Object) this);
		}
		return villagershops$session;
	}

	@Shadow private void updateSpecialPrices(Player player) { throw new AssertionError(); }

	@Inject(method = "rewardTradeXp", at = @At("TAIL"))
	private void villagershops$traded(CallbackInfo ci) {
		var villager = (Villager) (Object) this;
		if (villager.level() instanceof ServerLevel level) villagershops$current().shop().traded(villager, level);
	}

	// Vanilla clears offers on profession changes, even if both changes happen in one tick.
	@Inject(method = "setVillagerData", at = @At("TAIL"))
	private void villagershops$professionChanged(CallbackInfo ci) {
		if (villagershops$session != null && !villagershops$session.current()) villagershops$session = null;
	}

	// Apply the floor after vanilla's player discounts and before sending the offer list.
	@Inject(method = "updateSpecialPrices", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/npc/villager/Villager;getTradingPlayer()Lnet/minecraft/world/entity/player/Player;"))
	private void villagershops$adjustPrices(Player player, CallbackInfo ci) {
		villagershops$current().shop().applyPrices();
	}

	@ModifyExpressionValue(method = "mobInteract", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/npc/villager/Villager;getOffers()Lnet/minecraft/world/item/trading/MerchantOffers;"))
	private MerchantOffers villagershops$open(MerchantOffers offers) {
		if (((Villager) (Object) this).level() instanceof ServerLevel level) {
			villagershops$current().open(level, offers);
		}
		return offers;
	}

	@Inject(method = "updateTrades", at = @At("HEAD"))
	private void villagershops$beforeUpdate(ServerLevel level, CallbackInfo ci) {
		villagershops$current().beforeUpdate();
	}

	// Reconcile promoted offers before vanilla calculates prices and sends the new rank.
	@Inject(method = "updateTrades", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/npc/villager/Villager;getTradingPlayer()Lnet/minecraft/world/entity/player/Player;"))
	private void villagershops$afterUpdate(ServerLevel level, CallbackInfo ci) {
		villagershops$current().afterUpdate(level);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void villagershops$liveTrades(CallbackInfo ci) {
		if (villagershops$session == null) return;
		if (!villagershops$session.current()) villagershops$session = null;
		else if (villagershops$session.shop() != VillagerShop.STANDARD) villagershops$session.tick(this::updateSpecialPrices);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void villagershops$save(ValueOutput output, CallbackInfo ci) {
		if (villagershops$session != null && villagershops$session.current()) villagershops$session.shop().save(output);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void villagershops$load(ValueInput input, CallbackInfo ci) {
		villagershops$session = new ShopSession((Villager) (Object) this);
		villagershops$session.shop().load(input);
	}
}
