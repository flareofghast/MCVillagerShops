package io.github.flareofghast.villagershops.common;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Per-villager behaviour. The shared standard implementation has no mutable state. */
public interface VillagerShop {
	VillagerShop STANDARD = new VillagerShop() {};

	default void open(Villager villager, ServerLevel level, MerchantOffers offers) {}
	default void offersAdded(Villager villager, ServerLevel level, int start) {}
	default void traded(Villager villager, ServerLevel level) {}
	default void applyPrices() {}
	default void save(ValueOutput output) {}
	default void load(ValueInput input) {}

	/** Return true when the current menu needs to reconcile its selection and prices. */
	default boolean refresh(Villager villager, ServerLevel level, MerchantOffers offers) { return false; }

	default void sync(Player player, MerchantMenu menu) {}
}
