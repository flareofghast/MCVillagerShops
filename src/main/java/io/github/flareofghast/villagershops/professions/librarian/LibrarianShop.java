package io.github.flareofghast.villagershops.professions.librarian;

import io.github.flareofghast.villagershops.common.VillagerShop;
import io.github.flareofghast.villagershops.professions.librarian.network.ShelfSources;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

final class LibrarianShop implements VillagerShop {
	private final LibraryOffers library = new LibraryOffers();
	private byte[] sentIcons;

	boolean addBook(String id) {
		return library.addBook(id);
	}

	@Override public void traded(Villager villager, ServerLevel level) {
		if (villager.getVillagerXp() > 0) library.lockShelves(level);
	}

	@Override public void open(Villager villager, ServerLevel level, MerchantOffers offers) {
		library.refresh(villager, level, offers);
		sentIcons = null;
	}

	@Override public void offersAdded(Villager villager, ServerLevel level, int start) {
		library.onPromotion(villager.getOffers(), start, villager.getVillagerData().level());
		if (villager.getTradingPlayer() != null) library.refresh(villager, level, villager.getOffers());
	}

	@Override public boolean refresh(Villager villager, ServerLevel level, MerchantOffers offers) {
		return library.refresh(villager, level, offers);
	}

	@Override public void sync(Player player, MerchantMenu menu) {
		byte[] icons = library.icons();
		if (icons == sentIcons || !(player instanceof ServerPlayer viewer)) return;
		if (ServerPlayNetworking.canSend(viewer, ShelfSources.TYPE)) {
			ServerPlayNetworking.send(viewer, new ShelfSources(menu.containerId, icons));
		}
		sentIcons = icons;
	}

	@Override public void applyPrices() { library.applyBookPrices(); }
	@Override public void save(ValueOutput output) { library.save(output); }
	@Override public void load(ValueInput input) { library.load(input); }
}
