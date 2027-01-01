package io.github.flareofghast.villagershops.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import io.github.flareofghast.villagershops.professions.librarian.EnchantmentRanks;
import io.github.flareofghast.villagershops.professions.librarian.LibrarySettings;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public final class ShopConfig {
	private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create();
	private static final int SCHEMA_VERSION = 1;
	private static final Map<MinecraftServer, ServerConfig> CONFIGS = new IdentityHashMap<>();

	private ShopConfig() {
	}

	public static void onServerStarted(MinecraftServer server) {
		var registry = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		var catalogue = TradePools.catalogue(server);
		var global = recover(globalPath(), registry, catalogue, defaultRanks(registry));
		var world = recover(worldPath(server), registry, catalogue, null);
		CONFIGS.put(server, new ServerConfig(global, world));
	}

	public static void onServerStopping(MinecraftServer server) {
		CONFIGS.remove(server);
	}

	public static JsonObject createEditorState(MinecraftServer server, String status) {
		ServerConfig config = getConfig(server);
		Registry<Enchantment> enchantments = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		JsonObject root = new JsonObject();
		root.addProperty("kind", "state");
		root.addProperty("status", status);
		root.addProperty("revision", config.revision);
		root.addProperty("worldOverride", config.world.settings != null);
		var trades = TradePools.catalogue(server);
		root.add("trades", GSON.toJsonTree(trades));
		root.add("tradeItems", TradePools.editorItems(server, trades.keySet()));
		root.add("defaultRanks", toJson(defaultRanks(enchantments)));
		root.add("global", toJson(config.global.settings));
		root.add("world", toJson(active(server)));
		com.google.gson.JsonArray enchantmentList = new com.google.gson.JsonArray();
		root.add("enchantments", enchantmentList);
		for (Map.Entry<net.minecraft.resources.ResourceKey<Enchantment>, Enchantment> entry : enchantments.entrySet()) {
			Enchantment enchantment = entry.getValue();
			JsonObject item = new JsonObject();
			item.addProperty("id", enchantments.getKey(enchantment).toString());
			item.addProperty("name", enchantment.description().getString());
			item.addProperty("minLevel", enchantment.getMinLevel());
			item.addProperty("maxLevel", enchantment.getMaxLevel());
			enchantmentList.add(item);
		}
		return root;
	}

	static void checkRevision(MinecraftServer server, long revision) {
		if (revision != getConfig(server).revision) {
			throw new IllegalArgumentException("Settings changed. Reopen /villagershops before saving.");
		}
	}

	public static void save(MinecraftServer server, String scope, JsonObject configJson) throws IOException {
		var current = getConfig(server);
		if (!"global".equals(scope) && !"world".equals(scope)) throw new IllegalArgumentException("Unknown scope");
		boolean shared = "global".equals(scope);
		var assignments = parse(configJson, server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT),
				TradePools.catalogue(server), shared ? current.global.settings : active(server));
		Path path = shared ? globalPath() : worldPath(server);
		checkUnchanged(path, shared ? current.global : current.world);
		String contents = GSON.toJson(toJson(assignments));
		writeAtomically(path, contents);
		var saved = new Document(assignments, contents);
		if (shared) current.global = saved;
		else current.world = saved;
		backup(path, saved);
		changed(server, current);
	}

	public static void resetWorldOverride(MinecraftServer server) throws IOException {
		var current = getConfig(server);
		Path path = worldPath(server);
		checkUnchanged(path, current.world);
		Files.deleteIfExists(path);
		current.world = new Document(null, null);
		changed(server, current);
	}

	private static void changed(MinecraftServer server, ServerConfig config) {
		config.revision++;
		for (var level : server.getAllLevels()) ((ShopChanges) level).villagershops$configChanged();
	}

	public static Assignments active(MinecraftServer server) {
		var config = getConfig(server);
		return config.world.settings == null ? config.global.settings : config.world.settings;
	}

	private static ServerConfig getConfig(MinecraftServer server) {
		ServerConfig config = CONFIGS.get(server);
		if (config == null) {
			onServerStarted(server);
			config = CONFIGS.get(server);
		}
		return config;
	}

	static List<String> checkFiles(MinecraftServer server, boolean reload) {
		var registry = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		var catalogue = TradePools.catalogue(server);
		List<String> errors = new ArrayList<>();
		Document global = null;
		Document world = null;
		try {
			global = read(globalPath(), registry, catalogue, defaultRanks(registry));
		} catch (IOException | IllegalArgumentException ex) {
			errors.add(globalPath() + " — " + ex.getMessage());
		}
		try {
			world = read(worldPath(server), registry, catalogue, null);
		} catch (IOException | IllegalArgumentException ex) {
			errors.add(worldPath(server) + " — " + ex.getMessage());
		}
		if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("\n", errors));

		List<String> messages = new ArrayList<>();
		if (global.contents == null) messages.add("No shared file. Using default ranks and settings.");
		if (world.contents == null) messages.add("No world file. Using shared settings.");
		else messages.add("This world has an override.");
		if (reload) {
			// Publish only after both files have passed validation.
			var next = new ServerConfig(global, world);
			next.revision = getConfig(server).revision;
			CONFIGS.put(server, next);
			changed(server, next);
			if (!backup(globalPath(), global)) messages.add("Could not update the shared backup. See server log.");
			if (!backup(worldPath(server), world)) messages.add("Could not update the world backup. See server log.");
		}
		return messages;
	}

	private static Assignments defaultRanks(Registry<Enchantment> enchantments) {
		Map<String, Map<Integer, Integer>> ranks = new TreeMap<>();
		for (var entry : enchantments.entrySet()) {
			var id = entry.getKey().identifier();
			ranks.put(id.toString(), EnchantmentRanks.defaultLevels(id, enchantments.getOrThrow(entry.getKey())));
		}
		return new Assignments(Collections.unmodifiableMap(ranks), Map.of(), LibrarySettings.DEFAULT, Map.of());
	}

	private static Path backupPath(Path path) {
		return path.resolveSibling(path.getFileName() + ".bak");
	}

	private static boolean backup(Path path, Document document) {
		if (document.contents == null) return true;
		try {
			writeAtomically(backupPath(path), document.contents);
			return true;
		} catch (IOException ex) {
			VillagerShopsMod.LOGGER.warn("Could not back up {}", path, ex);
			return false;
		}
	}

	private static Document recover(Path path, Registry<Enchantment> registry, Map<String, Integer> catalogue,
			Assignments fallback) {
		try {
			Document valid = read(path, registry, catalogue, fallback);
			backup(path, valid);
			return valid;
		} catch (IOException | IllegalArgumentException ex) {
			VillagerShopsMod.LOGGER.error("Cannot load {}. Leaving it untouched. {}", path, ex.getMessage());
		}
		try {
			Document previous = read(backupPath(path), registry, catalogue, fallback);
			if (previous.contents != null) {
				VillagerShopsMod.LOGGER.warn("Using last known good backup {}", backupPath(path));
				return new Document(previous.settings, null);
			}
		} catch (IOException | IllegalArgumentException ex) {
			VillagerShopsMod.LOGGER.warn("Cannot load backup {}. {}", backupPath(path), ex.getMessage());
		}
		VillagerShopsMod.LOGGER.warn("Using {} for {}", fallback == null ? "shared settings" : "defaults", path);
		return new Document(fallback, null);
	}

	private static String readContents(Path path) throws IOException {
		try {
			return Files.readString(path);
		} catch (NoSuchFileException absent) {
			return null;
		}
	}

	private static void checkUnchanged(Path path, Document current) throws IOException {
		if (!Objects.equals(current.contents, readContents(path))) {
			throw new IllegalArgumentException(path + " differs from the loaded settings. Check the file and run /villagershops reload.");
		}
	}

	private static Document read(Path path, Registry<Enchantment> registry, Map<String, Integer> catalogue,
			Assignments fallback) throws IOException {
		String contents = readContents(path);
		if (contents == null) return new Document(fallback, null);
		JsonObject json;
		try {
			json = GSON.fromJson(contents, JsonObject.class);
		} catch (JsonParseException ex) {
			throw new IllegalArgumentException("Invalid JSON: " + ex.getMessage(), ex);
		}
		if (json == null) throw new IllegalArgumentException("Expected a JSON object");
		if (json.has("library") && json.get("library").isJsonObject()) {
			var library = json.getAsJsonObject("library");
			for (String key : List.of("radius", "baseTrades", "minDiscount", "maxDiscount", "duplicateLimit")) {
				if (library.has(key) && "0".equals(library.get(key).toString())) {
					library.addProperty(key, 1);
					VillagerShopsMod.LOGGER.warn("Using 1 for legacy zero setting {} in {}", key, path);
				}
			}
		}
		return new Document(parse(json, registry, catalogue, null), contents);
	}

	public static int integer(JsonElement value, String field) {
		if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
			try {
				return Integer.parseInt(value.getAsString());
			} catch (NumberFormatException ignored) {
				// Reject fractions and integer overflow instead of silently truncating.
			}
		}
		throw new IllegalArgumentException(field + " must be an integer");
	}

	private static Assignments parse(JsonObject json, Registry<Enchantment> enchantments,
			Map<String, Integer> catalogue, Assignments editorSource) {
		for (var key : json.keySet()) {
			if (!Set.of("schemaVersion", "assignments", "tradeRanks", "library").contains(key))
				throw new IllegalArgumentException("Unknown setting " + key);
		}
		JsonElement version = json.get("schemaVersion");
		if (integer(version, "schemaVersion") != SCHEMA_VERSION) {
			throw new IllegalArgumentException("Unsupported or missing enchantment config schemaVersion");
		}
		JsonElement assignmentsElement = json.get("assignments");
		if (assignmentsElement == null || !assignmentsElement.isJsonObject()) {
			throw new IllegalArgumentException("Config assignments must be a JSON object");
		}

		Map<String, Map<Integer, Integer>> assignments = new TreeMap<>();
		Map<String, Map<Integer, Integer>> inactive = new TreeMap<>();
		if (editorSource != null) inactive.putAll(editorSource.inactive);
		for (Map.Entry<String, JsonElement> enchantmentEntry : assignmentsElement.getAsJsonObject().entrySet()) {
			Identifier id = Identifier.tryParse(enchantmentEntry.getKey());
			if (id == null) {
				throw new IllegalArgumentException("Invalid enchantment identifier: " + enchantmentEntry.getKey());
			}
			Optional<Holder.Reference<Enchantment>> holder = enchantments.get(id);
			if (holder.isEmpty() && !EnchantmentRanks.isModded(id)) {
				throw new IllegalArgumentException("Unknown enchantment: " + id);
			}
			if (!enchantmentEntry.getValue().isJsonObject()) {
				throw new IllegalArgumentException("Book-level assignments for " + id + " must be an object");
			}

			Map<Integer, Integer> bookLevels = new TreeMap<>();
			for (Map.Entry<String, JsonElement> levelEntry : enchantmentEntry.getValue().getAsJsonObject().entrySet()) {
				int bookLevel;
				int villagerLevel;
				try {
					bookLevel = Integer.parseInt(levelEntry.getKey());
					villagerLevel = integer(levelEntry.getValue(), "assignments." + id + "." + bookLevel);
				} catch (NumberFormatException | IllegalStateException exception) {
					throw new IllegalArgumentException("Invalid level assignment for " + id, exception);
				}
				if (bookLevel < 1 || (holder.isPresent() && (bookLevel < holder.get().value().getMinLevel()
						|| bookLevel > holder.get().value().getMaxLevel()))) {
					throw new IllegalArgumentException("Invalid book level " + bookLevel + " for " + id);
				}
				if (villagerLevel < 1 || villagerLevel > 5) {
					throw new IllegalArgumentException("assignments." + id + "." + bookLevel + " must be between 1 and 5");
				}
				bookLevels.put(bookLevel, villagerLevel);
			}
			if (holder.isEmpty() || (EnchantmentRanks.isModded(id) && bookLevels.isEmpty())) {
				inactive.put(id.toString(), Collections.unmodifiableMap(bookLevels));
			} else if (!bookLevels.isEmpty()) {
				inactive.remove(id.toString());
				assignments.put(id.toString(), Collections.unmodifiableMap(bookLevels));
			}
		}
		for (var entry : enchantments.entrySet()) {
			var id = entry.getKey().identifier();
			String key = id.toString();
			if (!EnchantmentRanks.isModded(id) || assignments.containsKey(key) || inactive.containsKey(key)) continue;
			// A missing ID on disk is new. In a complete editor draft it was explicitly cleared.
			if (editorSource == null) assignments.put(key, EnchantmentRanks.defaultLevels(id, enchantments.getOrThrow(entry.getKey())));
			else inactive.put(key, Map.of());
		}
		Map<String, Integer> trades = new TreeMap<>();
		if (json.has("tradeRanks")) {
			if (!json.get("tradeRanks").isJsonObject()) throw new IllegalArgumentException("tradeRanks must be an object");
			for (var entry : json.getAsJsonObject("tradeRanks").entrySet()) {
				String key = entry.getKey();
				String template = TradePools.template(key);
				boolean copy = !key.equals(template);
				boolean repeatable = TradePools.repeatable(template);
				if (!catalogue.containsKey(template) || (copy && (!repeatable || !key.substring(template.length()).matches("#[1-9][0-9]*")))) {
					throw new IllegalArgumentException("Unknown trade " + key);
				}
				int rank = integer(entry.getValue(), "tradeRanks." + key);
				int min = repeatable && !copy ? 0 : 1;
				if (rank < min || rank > 5) throw new IllegalArgumentException("tradeRanks." + key + " must be between " + min + " and 5");
				if (copy || rank != catalogue.get(key)) trades.put(key, rank);
			}
		}
		return new Assignments(Collections.unmodifiableMap(assignments), Map.copyOf(trades),
				LibrarySettings.read(json), Map.copyOf(inactive));
	}

	static Map<String, Integer> tradeRanks(MinecraftServer server) {
		return active(server).trades;
	}

	private static JsonObject toJson(Assignments assignments) {
		JsonObject root = new JsonObject();
		root.addProperty("schemaVersion", SCHEMA_VERSION);
		JsonObject values = new JsonObject();
		for (Map.Entry<String, Map<Integer, Integer>> entry : assignments.entries.entrySet()) {
			JsonObject levels = new JsonObject();
			for (Map.Entry<Integer, Integer> level : entry.getValue().entrySet()) {
				levels.addProperty(Integer.toString(level.getKey()), level.getValue());
			}
			values.add(entry.getKey(), levels);
		}
		assignments.inactive.forEach((id, levels) -> values.add(id, GSON.toJsonTree(levels)));
		root.add("assignments", values);
		root.add("library", GSON.toJsonTree(assignments.library));
		root.add("tradeRanks", GSON.toJsonTree(assignments.trades));
		return root;
	}

	private static void writeAtomically(Path path, String contents) throws IOException {
		Path parent = path.getParent();
		Files.createDirectories(parent);
		Path temporary = Files.createTempFile(parent, "enchantments-", ".tmp");
		try {
			Files.writeString(temporary, contents,
					StandardOpenOption.WRITE,
					StandardOpenOption.TRUNCATE_EXISTING);
			try {
				Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	private static Path globalPath() {
		return FabricLoader.getInstance().getConfigDir().resolve("villagershops").resolve("enchantments.json");
	}

	private static Path worldPath(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("villagershops").resolve("enchantments.json");
	}

	private record Document(Assignments settings, String contents) {}

	private static final class ServerConfig {
		private Document global;
		private Document world;
		private long revision;

		private ServerConfig(Document global, Document world) {
			this.global = global;
			this.world = world;
		}
	}

	public record Assignments(Map<String, Map<Integer, Integer>> entries, Map<String, Integer> trades,
			LibrarySettings library, Map<String, Map<Integer, Integer>> inactive) {
	}
}
