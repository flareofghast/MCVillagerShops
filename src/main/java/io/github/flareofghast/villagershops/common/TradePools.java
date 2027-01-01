package io.github.flareofghast.villagershops.common;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.VillagerTrade;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

public final class TradePools {
	private TradePools() {}

	public static boolean repeatable(String key) {
		return Professions.forTrade(key).repeatable(template(key));
	}

	// A numbered copy is a distinct pool entry backed by the same registered template.
	public static String template(String key) {
		int separator = key.indexOf('#');
		return separator < 0 ? key : key.substring(0, separator);
	}

	// Read the registered templates without rolling offers or running loot functions.
	static JsonObject editorItems(MinecraftServer server, Iterable<String> keys) {
		var registry = server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE);
		var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		var result = new JsonObject();
		for (String key : keys) {
			var id = Professions.forTrade(key).tradeId(key);
			registry.get(id).flatMap(trade -> VillagerTrade.CODEC.encodeStart(ops, trade.value()).result())
					.ifPresent(encoded -> {
						var trade = encoded.getAsJsonObject();
						var items = new JsonObject();
						for (String field : new String[]{"wants", "additional_wants", "gives"}) {
							if (trade.has(field)) items.add(field, trade.getAsJsonObject(field).get("id"));
						}
						result.add(key, items);
					});
		}
		return result;
	}

	static Map<String, Integer> catalogue(MinecraftServer server) {
		Map<String, Integer> ranks = new TreeMap<>();
		for (var profession : BuiltInRegistries.VILLAGER_PROFESSION) {
			String job = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession).toString();
			if (!job.startsWith("minecraft:")) continue;
			addRegistered(server, profession, job, ranks);
		}
		for (var rules : Professions.ALL) {
			rules.extraTrades().forEach((key, extra) -> {
				if (ranks.containsKey(extra.source())) ranks.put(key, extra.rank());
			});
		}
		return ranks;
	}

	private static void addRegistered(MinecraftServer server, VillagerProfession profession, String job,
			Map<String, Integer> ranks) {
		for (int rank = 1; rank <= 5; rank++) {
			var key = profession.getTrades(rank);
			if (key == null) continue;
			var pool = server.registryAccess().lookupOrThrow(Registries.TRADE_SET).getOptional(key);
			if (pool.isEmpty()) continue;
			for (var trade : pool.get().trades()) {
				if (trade.unwrapKey().isPresent()) {
					ranks.put(job + "/" + trade.unwrapKey().get().identifier(), rank);
				}
			}
		}
	}

	public static HolderSet<VillagerTrade> adjust(MinecraftServer server, VillagerProfession profession,
			int rank, HolderSet<VillagerTrade> original) {
		var overrides = ShopConfig.tradeRanks(server);
		String job = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession).toString();
		String prefix = job + "/";
		var rules = Professions.forProfession(job);
		if (rules.extraTrades().isEmpty() && overrides.isEmpty()) return original;
		var registered = new TreeMap<String, Integer>();
		if (!rules.extraTrades().isEmpty()) addRegistered(server, profession, job, registered);
		var additions = rules.extraTrades().entrySet().stream()
				.filter(entry -> entry.getValue().rank() == rank && !overrides.containsKey(entry.getKey()))
				.filter(entry -> registered.containsKey(entry.getValue().source()))
				.toList();
		if (additions.isEmpty() && overrides.keySet().stream().noneMatch(key -> key.startsWith(prefix))) return original;

		var result = new ArrayList<Holder<VillagerTrade>>();
		for (var trade : original) {
			if (trade.unwrapKey().isEmpty() || !overrides.containsKey(prefix + trade.unwrapKey().get().identifier())) {
				result.add(trade);
			}
		}
		var registry = server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE);
		for (var entry : additions) registry.get(rules.tradeId(entry.getKey())).ifPresent(result::add);
		overrides.forEach((key, target) -> {
			if (target == rank && key.startsWith(prefix)) {
				registry.get(rules.tradeId(key)).ifPresent(result::add);
			}
		});
		return HolderSet.direct(result);
	}
}
