package io.github.flareofghast.villagershops.common.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.flareofghast.villagershops.common.TradePools;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.VillagerTrade;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractVillager.class)
public abstract class TradePoolMixin {
	@ModifyExpressionValue(method = "addOffersFromTradeSet", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/trading/TradeSet;trades()Lnet/minecraft/core/HolderSet;"))
	private HolderSet<VillagerTrade> villagershops$rankTrades(HolderSet<VillagerTrade> trades, ServerLevel level) {
		if ((Object) this instanceof Villager villager) {
			var data = villager.getVillagerData();
			return TradePools.adjust(level.getServer(), data.profession().value(), data.level(), trades);
		}
		return trades;
	}
}
