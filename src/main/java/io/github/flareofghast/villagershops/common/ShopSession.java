package io.github.flareofghast.villagershops.common;

import io.github.flareofghast.villagershops.common.mixin.MerchantContainerAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.function.Consumer;
import java.util.List;

/** Binds a villager to its current profession and keeps an open menu in sync. */
public final class ShopSession {
	public interface Access {
		ShopSession villagershops$current();
	}

	private final Villager villager;
	private final VillagerProfession profession;
	private final VillagerShop shop;
	private int beforePromotion;
	private long revision;
	private boolean refreshRequested;

	public ShopSession(Villager villager) {
		this.villager = villager;
		this.profession = villager.getVillagerData().profession().value();
		String id = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession).toString();
		shop = Professions.forProfession(id).createShop();
	}

	public boolean current() {
		return profession == villager.getVillagerData().profession().value();
	}

	public VillagerShop shop() { return shop; }

	public void requestRefresh() {
		// Use the normal menu reconciliation path for a trade added while trading.
		refreshRequested = true;
	}

	public void open(ServerLevel level, MerchantOffers offers) {
		refreshRequested = false;
		revision = ((ShopChanges) level).villagershops$shopRevision();
		shop.open(villager, level, offers);
	}

	public void beforeUpdate() {
		if (shop != VillagerShop.STANDARD) beforePromotion = villager.getOffers().size();
	}

	public void afterUpdate(ServerLevel level) {
		var player = villager.getTradingPlayer();
		var menu = player != null && player.containerMenu instanceof MerchantMenu merchant ? merchant : null;
		var before = menu == null || shop == VillagerShop.STANDARD ? null : List.copyOf(villager.getOffers());
		shop.offersAdded(villager, level, beforePromotion);
		// Promotions can insert natural trades ahead of the selected shelf offer.
		if (before != null) restoreSelection(player, menu, before, villager.getOffers());
	}

	public void tick(Consumer<Player> updatePrices) {
		var player = villager.getTradingPlayer();
		if (player == null || !(player.containerMenu instanceof MerchantMenu menu)
				|| !(villager.level() instanceof ServerLevel level)) return;
		// Periodic checks also catch chunk loads and inventory changes without a block update.
		long next = ((ShopChanges) level).villagershops$shopRevision();
		if (refreshRequested || revision != next || villager.tickCount % 20 == 0) {
			refreshRequested = false;
			revision = next;
			refreshMenu(level, player, menu, updatePrices);
		}
		shop.sync(player, menu);
	}

	private void refreshMenu(ServerLevel level, Player player, MerchantMenu menu, Consumer<Player> updatePrices) {
		var offers = villager.getOffers();
		var before = List.copyOf(offers);
		if (!shop.refresh(villager, level, offers) && before.equals(offers)) return;

		restoreSelection(player, menu, before, offers);
		if (offers.isEmpty()) {
			player.sendMerchantOffers(menu.containerId, offers, villager.getVillagerData().level(),
					villager.getVillagerXp(), villager.showProgressBar(), villager.canRestock());
		} else {
			updatePrices.accept(player);
		}
		menu.broadcastChanges();
	}

	private static void restoreSelection(Player player, MerchantMenu menu, List<MerchantOffer> before,
			MerchantOffers offers) {
		var inputs = (MerchantContainer) menu.getSlot(0).container;
		int hint = ((MerchantContainerAccessor) inputs).villagershops$selectionHint();
		var selected = inputs.getActiveOffer();
		if (selected == null && hint >= 0 && hint < before.size()) selected = before.get(hint);
		int index = offers.indexOf(selected);
		if (index < 0 && selected != null) {
			for (int i = 0; i < offers.size(); i++) {
				if (ItemStack.matches(offers.get(i).getResult(), selected.getResult())) {
					index = i;
					break;
				}
			}
		}
		if (index < 0) {
			for (int slot = 0; slot < 2; slot++) {
				player.getInventory().placeItemBackInInventory(inputs.removeItemNoUpdate(slot), Prediction.SERVER_ONLY);
			}
		}
		menu.setSelectionHint(Math.max(0, index));
	}
}
