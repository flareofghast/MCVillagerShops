package io.github.flareofghast.villagershops.common.client;

import io.github.flareofghast.villagershops.common.network.EditorPayload;
import io.github.flareofghast.villagershops.professions.librarian.client.ShelfBadges;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;

public class VillagerShopsClient implements ClientModInitializer {
	public interface OfferRow {
		void villagershops$bind(MerchantMenu menu, int index);
	}

	@Override
	public void onInitializeClient() {
		ShelfBadges.register();
		ClientPlayNetworking.registerGlobalReceiver(EditorPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					var response = com.google.gson.JsonParser.parseString(payload.json()).getAsJsonObject();
					if ("state".equals(response.get("kind").getAsString())) {
						context.client().setScreenAndShow(new ShopEditorScreen(payload.json()));
					} else if (context.client().player != null) {
						context.client().player.sendSystemMessage(Component.literal(response.get("status").getAsString()));
					}
				})
		);
	}
}
