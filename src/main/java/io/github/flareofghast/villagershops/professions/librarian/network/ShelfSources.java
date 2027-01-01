package io.github.flareofghast.villagershops.professions.librarian.network;

import io.github.flareofghast.villagershops.common.VillagerShopsMod;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** One icon per vanilla offer index, independent of the client's search filter. */
public record ShelfSources(int menuId, byte[] icons) implements CustomPacketPayload {
	public static final byte BOOKSHELF = 1, CHISELED = 2;
	public static final Type<ShelfSources> TYPE = new Type<>(VillagerShopsMod.id("shelf_sources"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShelfSources> CODEC = StreamCodec.of(
			(buf, value) -> {
				buf.writeVarInt(value.menuId);
				buf.writeByteArray(value.icons);
			}, buf -> new ShelfSources(buf.readVarInt(), buf.readByteArray(65536)));

	@Override public Type<ShelfSources> type() { return TYPE; }
}
