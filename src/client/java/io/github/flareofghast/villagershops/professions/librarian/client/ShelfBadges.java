package io.github.flareofghast.villagershops.professions.librarian.client;

import io.github.flareofghast.villagershops.professions.librarian.network.ShelfSources;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

public final class ShelfBadges {
	private ShelfBadges() {}

	// Networking registers before Minecraft binds item components. Build stacks on first render.
	private static final class Icons {
		static final ItemStack REGULAR = new ItemStack(Items.BOOKSHELF);
		static final ItemStack CURATED = new ItemStack(Items.CHISELED_BOOKSHELF);
	}
	private static final Map<MerchantMenu, byte[]> ICONS = new WeakHashMap<>();

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ShelfSources.TYPE, (payload, context) -> {
			if (context.player().containerMenu instanceof MerchantMenu menu && menu.containerId == payload.menuId()) {
				ICONS.put(menu, payload.icons());
			}
		});
	}

	public static ItemStack icon(MerchantMenu menu, int index) {
		var icons = ICONS.get(menu);
		if (icons == null || index < 0 || index >= icons.length) return ItemStack.EMPTY;
		return switch (icons[index]) {
			case ShelfSources.BOOKSHELF -> Icons.REGULAR;
			case ShelfSources.CHISELED -> Icons.CURATED;
			default -> ItemStack.EMPTY;
		};
	}
}
