package io.github.flareofghast.villagershops.common;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.flareofghast.villagershops.common.network.EditorPayload;
import io.github.flareofghast.villagershops.common.network.EditorRequest;
import io.github.flareofghast.villagershops.professions.librarian.AddVillagerTrade;
import io.github.flareofghast.villagershops.professions.librarian.network.ShelfSources;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.Permissions;

import java.io.IOException;

public final class VillagerShopCommands {
	private static final Gson GSON = new Gson();

	private VillagerShopCommands() {
	}

	public static void registerNetworking() {
		PayloadTypeRegistry.serverboundPlay().register(EditorPayload.TYPE, EditorPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EditorPayload.TYPE, EditorPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ShelfSources.TYPE, ShelfSources.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(EditorPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!player.permissions().hasPermission(Permissions.COMMANDS_ADMIN)) {
				sendError(player, "You do not have permission to edit Villager Shops.");
				return;
			}

			try {
				handleEditorRequest(player, EditorRequest.parse(payload.json()));
			} catch (JsonParseException | IllegalStateException | IllegalArgumentException exception) {
				VillagerShopsMod.LOGGER.warn("Rejected invalid Villager Shops editor request from {}", player.getScoreboardName(), exception);
				sendError(player, "Invalid editor request: " + exception.getMessage());
			} catch (IOException exception) {
				VillagerShopsMod.LOGGER.error("Could not save Villager Shops configuration", exception);
				sendError(player, "Could not save configuration: " + exception.getMessage());
			}
		});
	}

	public static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(Commands.literal("villagershops")
						.requires(new PermissionProviderCheck<>(new PermissionCheck.Require(Permissions.COMMANDS_ADMIN)))
						.executes(context -> openEditor(context.getSource().getPlayerOrException()))
						.then(AddVillagerTrade.command())
						.then(Commands.literal("validate").executes(context -> checkFiles(context.getSource(), false)))
						.then(Commands.literal("reload").executes(context -> checkFiles(context.getSource(), true)))
				)
		);
	}

	private static int checkFiles(CommandSourceStack source, boolean reload) {
		try {
			var messages = ShopConfig.checkFiles(source.getServer(), reload);
			String result = reload ? "Villager Shops reloaded." : "Villager Shops configuration is valid.";
			source.sendSuccess(() -> Component.literal(result + " " + String.join(" ", messages)), reload);
			return 1;
		} catch (IllegalArgumentException ex) {
			String action = reload ? "Reload failed. Active settings unchanged." : "Validation failed.";
			source.sendFailure(Component.literal(action + "\n" + ex.getMessage()));
			return 0;
		}
	}

	private static int openEditor(ServerPlayer player) {
		if (!ServerPlayNetworking.canSend(player, EditorPayload.TYPE)) {
			player.sendSystemMessage(Component.literal("Install Villager Shops on your client to open the editor."));
			return 0;
		}
		sendState(player, "", "global", "LIBRARIAN");
		return 1;
	}

	private static void handleEditorRequest(ServerPlayer player, EditorRequest request) throws IOException {
		var server = player.level().getServer();
		ShopConfig.checkRevision(server, request.revision());
		switch (request) {
			case EditorRequest.Save save -> {
				ShopConfig.save(server, save.scope(), save.config());
				String scope = save.scope().equals("global") ? "shared" : "world";
				sendState(player, "Saved " + scope + " trade assignments.", save.scope(), save.job());
			}
			case EditorRequest.ResetWorld reset -> {
				ShopConfig.resetWorldOverride(server);
				sendState(player, "World override cleared. Shared assignments are active.", "world", reset.job());
			}
		}
	}

	private static void sendState(ServerPlayer player, String status, String editingScope, String job) {
		JsonObject state = ShopConfig.createEditorState(player.level().getServer(), status);
		state.addProperty("editingScope", editingScope);
		state.addProperty("job", job);
		ServerPlayNetworking.send(player, new EditorPayload(GSON.toJson(state)));
	}

	private static void sendError(ServerPlayer player, String message) {
		JsonObject error = new JsonObject();
		error.addProperty("kind", "error");
		error.addProperty("status", message);
		ServerPlayNetworking.send(player, new EditorPayload(GSON.toJson(error)));
	}
}
