package io.github.flareofghast.villagershops.professions.librarian;

import com.mojang.serialization.Codec;
import io.github.flareofghast.villagershops.common.ShopChanges;
import io.github.flareofghast.villagershops.common.VillagerShopsMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Each shelf position keeps its first traded draw in the chunk that owns it. */
public final class ShelfLocks {
	private ShelfLocks() {}

	private static AttachmentType<Map<String, Long>> seeds;

	public static void register() {
		seeds = AttachmentRegistry.createPersistent(VillagerShopsMod.id("shelf_seeds"),
				Codec.unboundedMap(Codec.STRING, Codec.LONG));
	}

	static Map<String, Long> in(LevelChunk chunk) {
		return chunk.getAttachedOrElse(seeds, Map.of());
	}

	static void lock(ServerLevel world, List<Long> positions, long seed) {
		if (positions.isEmpty()) return;
		Map<LevelChunk, Map<String, Long>> changes = new HashMap<>();
		for (long packed : positions) {
			var pos = BlockPos.of(packed);
			var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
			if (chunk == null || !chunk.getBlockState(pos).is(Blocks.BOOKSHELF)) continue;
			String key = Long.toString(packed);
			if (in(chunk).containsKey(key)) continue;
			changes.computeIfAbsent(chunk, c -> new HashMap<>(in(c))).put(key, seed);
		}
		changes.forEach((chunk, values) -> chunk.setAttached(seeds, Map.copyOf(values)));
		if (!changes.isEmpty()) ((ShopChanges) world).villagershops$configChanged();
	}
}
