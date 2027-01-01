package io.github.flareofghast.villagershops.common.network;

import io.github.flareofghast.villagershops.common.VillagerShopsMod;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.RegistryFriendlyByteBuf;

public record EditorPayload(String json) implements CustomPacketPayload {
	public static final Type<EditorPayload> TYPE = new Type<>(VillagerShopsMod.id("enchantment_editor"));
	public static final int MAX_LENGTH = 262_144;
	public static final StreamCodec<RegistryFriendlyByteBuf, EditorPayload> CODEC = StreamCodec.of(
			(buffer, payload) -> buffer.writeUtf(payload.json, MAX_LENGTH),
			buffer -> new EditorPayload(buffer.readUtf(MAX_LENGTH))
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
