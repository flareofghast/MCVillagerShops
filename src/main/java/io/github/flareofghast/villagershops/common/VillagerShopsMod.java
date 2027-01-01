package io.github.flareofghast.villagershops.common;

import io.github.flareofghast.villagershops.professions.librarian.ShelfLocks;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VillagerShopsMod implements ModInitializer {
	public static final String MOD_ID = "villagershops";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ShelfLocks.register();
		VillagerShopCommands.registerNetworking();
		VillagerShopCommands.registerCommands();
		ServerLifecycleEvents.SERVER_STARTED.register(ShopConfig::onServerStarted);
		ServerLifecycleEvents.SERVER_STOPPING.register(ShopConfig::onServerStopping);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
