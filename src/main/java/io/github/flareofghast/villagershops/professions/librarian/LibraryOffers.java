package io.github.flareofghast.villagershops.professions.librarian;

import com.mojang.serialization.Codec;
import io.github.flareofghast.villagershops.common.ShopConfig;
import io.github.flareofghast.villagershops.professions.librarian.network.ShelfSources;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

public final class LibraryOffers {
	private MerchantOffers hidden = new MerchantOffers();
	private MerchantOffers vanilla = new MerchantOffers();
	// Parallel to the original book offers. Zero preserves pre-upgrade rolls of unknown rank.
	private final List<Integer> rollRanks = new ArrayList<>();
	private final List<String> learned = new ArrayList<>();
	private Map<MerchantOffer, Integer> duplicateDiscounts = Map.of();
	private int minimumCost = 1;
	private boolean active;
	private boolean migrated;
	private final Map<MerchantOffer, Byte> sources = new java.util.IdentityHashMap<>();
	private byte[] icons = new byte[0];

	public byte[] icons() { return icons; }

	// Keep exact component equality for stock and duplicate detection, including named books.
	private record Book(ItemStack stack) {
		@Override public int hashCode() { return ItemStack.hashItemAndComponents(stack); }
		@Override public boolean equals(Object other) {
			return other instanceof Book book && ItemStack.isSameItemSameComponents(stack, book.stack);
		}
	}

	private record Candidate(Book book, String id, int cost, long priority, int requiredRank) {}

	public void save(ValueOutput output) {
		if (migrated) output.putBoolean("villagershops_ordered", true);
		if (active) output.putBoolean("villagershops_active", true);
		if (!learned.isEmpty()) output.store("villagershops_learned", Codec.STRING.listOf(), learned);
		if (!hidden.isEmpty()) output.store("villagershops_hidden", MerchantOffers.CODEC, hidden);
		if (!vanilla.isEmpty()) output.store("villagershops_vanilla", MerchantOffers.CODEC, vanilla);
		if (!rollRanks.isEmpty()) output.store("villagershops_roll_ranks", Codec.intRange(0, 5).listOf(), rollRanks);
	}

	public void load(ValueInput input) {
		migrated = input.getBooleanOr("villagershops_ordered", false);
		active = input.getBooleanOr("villagershops_active", false);
		learned.clear();
		learned.addAll(input.read("villagershops_learned", Codec.STRING.listOf()).orElse(List.of()));
		hidden = input.read("villagershops_hidden", MerchantOffers.CODEC).orElseGet(MerchantOffers::new);
		vanilla = input.read("villagershops_vanilla", MerchantOffers.CODEC).orElseGet(MerchantOffers::new);
		rollRanks.clear();
		rollRanks.addAll(input.read("villagershops_roll_ranks", Codec.intRange(0, 5).listOf()).orElse(List.of()));
		if (active) alignRanks(vanilla.size());
	}

	private void alignRanks(int count) {
		while (rollRanks.size() < count) rollRanks.add(0);
		if (rollRanks.size() > count) rollRanks.subList(count, rollRanks.size()).clear();
	}

	// Capture the actual villager rank, even for a trade template moved by an operator.
	public void onPromotion(MerchantOffers offers, int start, int rank) {
		if (!active) {
			int prior = 0;
			for (int i = 0; i < start; i++) if (offers.get(i).getResult().is(Items.ENCHANTED_BOOK)) prior++;
			alignRanks(prior);
		}
		for (int i = start; i < offers.size(); i++) {
			if (offers.get(i).getResult().is(Items.ENCHANTED_BOOK)) rollRanks.add(rank);
		}
		if (active) stashVanilla(offers, start);
	}

	private void stashVanilla(MerchantOffers offers, int start) {
		offers.subList(start, offers.size()).removeIf(offer -> {
			if (!offer.getResult().is(Items.ENCHANTED_BOOK)) return false;
			vanilla.add(offer);
			return true;
		});
	}

	public void applyBookPrices() {
		duplicateDiscounts.forEach((offer, discount) -> {
			int base = offer.getBaseCostA().getCount();
			// Mirror MerchantOffer's demand adjustment before its final 1-to-64 clamp.
			int demand = Math.max(0, Mth.floor(base * offer.getDemand() * offer.getPriceMultiplier()));
			int adjusted = offer.getSpecialPriceDiff() - discount;
			offer.setSpecialPriceDiff(Math.max(adjusted, minimumCost - base - demand));
		});
	}

	/** Returns true when discounts changed, even if all offer rows were reused. */
	public boolean refresh(Villager villager, ServerLevel world, MerchantOffers offers) {
		var config = ShopConfig.active(world.getServer());
		if (!active && config.entries().isEmpty()) return false;

		var previousDiscounts = duplicateDiscounts;
		boolean minimumChanged = minimumCost != config.library().minimumCost();
		minimumCost = config.library().minimumCost();
		duplicateDiscounts = new HashMap<>();
		sources.clear();
		Map<Book, MerchantOffer> stock = new HashMap<>();
		boolean migrate = active && !migrated;
		List<Book> visible = new ArrayList<>();
		for (var offer : hidden) stock.put(new Book(offer.getResult()), offer);
		hidden.clear();
		if (active) {
			for (var offer : offers) {
				if (!offer.getResult().is(Items.ENCHANTED_BOOK)) continue;
				Book book = new Book(offer.getResult());
				stock.put(book, offer);
				if (migrate) visible.add(book);
			}
		} else {
			stashVanilla(offers, 0);
			alignRanks(vanilla.size());
		}
		active = !config.entries().isEmpty();
		if (!active) {
			offers.removeIf(offer -> offer.getResult().is(Items.ENCHANTED_BOOK));
			offers.addAll(vanilla);
			vanilla.clear();
		} else {
			var desired = select(villager, world, config, stock, visible);
			// Keep surviving rows in place, including ordinary trades appended by promotions.
			var rows = offers.listIterator();
			while (rows.hasNext()) {
				var current = rows.next();
				if (!current.getResult().is(Items.ENCHANTED_BOOK)) continue;
				var replacement = desired.remove(new Book(current.getResult()));
				if (replacement == null) rows.remove();
				else if (replacement != current) rows.set(replacement);
			}
			offers.addAll(desired.values());
		}
		for (var old : stock.values()) {
			if (old.getUses() > 0 || old.getDemand() != 0) hidden.add(old);
		}
		byte[] next = new byte[offers.size()];
		for (int i = 0; i < next.length; i++) next[i] = sources.getOrDefault(offers.get(i), (byte) 0);
		if (!java.util.Arrays.equals(next, icons)) icons = next;
		return minimumChanged || !previousDiscounts.equals(duplicateDiscounts);
	}

	private Map<Book, MerchantOffer> select(Villager villager, ServerLevel world, ShopConfig.Assignments config,
			Map<Book, MerchantOffer> stock, List<Book> visible) {
		var settings = config.library();
		int rank = villager.getVillagerData().level();
		long seed = villager.getUUID().getMostSignificantBits() ^ villager.getUUID().getLeastSignificantBits();
		var registry = world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		var pool = new ArrayList<Candidate>();
		for (var entry : config.entries().entrySet()) {
			var enchantment = registry.get(Identifier.parse(entry.getKey()));
			// Only exact books in chiseled shelves may bypass vanilla trade eligibility.
			if (enchantment.isEmpty() || !enchantment.get().is(EnchantmentTags.TRADEABLE)) continue;
			for (var level : entry.getValue().entrySet()) {
				if (level.getValue() > rank) continue;
				var stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
				stored.set(enchantment.get(), level.getKey());
				var stack = new ItemStack(Items.ENCHANTED_BOOK);
				stack.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
				pool.add(candidate(new Book(stack), config, seed));
			}
		}
		pool.sort(Comparator.comparingLong(Candidate::priority).thenComparing(Candidate::id));

		Map<Book, Integer> copies = new LinkedHashMap<>();
		int shelves = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE)
				.filter(site -> site.dimension().equals(world.dimension()) && world.isLoaded(site.pos())
						&& world.getBlockState(site.pos()).is(Blocks.LECTERN))
				.map(site -> scan(world, site.pos(), settings.radius(), copies)).orElse(0);
		var random = new Random(seed);
		int regularSlots = 0;
		for (int i = 0; i < shelves && regularSlots < pool.size(); i++) {
			regularSlots += random.nextInt(settings.minPerShelf(), settings.maxPerShelf() + 1);
		}

		// Remember the order even when some slots are temporarily unavailable.
		// Capacity still controls how many of these books the librarian can offer.
		Map<String, Integer> order = new HashMap<>();
		for (String id : learned) order.putIfAbsent(id, order.size());
		for (var book : visible) {
			if (copies.containsKey(book)) continue;
			for (var candidate : pool) {
				if (candidate.book().equals(book)) order.putIfAbsent(candidate.id(), order.size());
			}
		}
		migrated = true;
		pool.sort(Comparator.comparingInt(candidate -> order.getOrDefault(candidate.id(), Integer.MAX_VALUE)));
		// Reserve a distinct book of the earned rank per roll. An empty tier cannot
		// spend its slot on a lower tier. Shelves can still draw from the entire pool.
		var known = EarnedSlots.select(rollRanks, pool, Candidate::requiredRank, Candidate::book);
		pool.sort(Comparator.comparing(candidate -> !known.contains(candidate.book())));
		int capacity = known.size() + regularSlots;

		// Curated copies occupy one extra slot. Backfill any overlap from the random pool.
		Map<Book, Candidate> selected = new LinkedHashMap<>();
		Map<Book, MerchantOffer> previews = new LinkedHashMap<>();
		for (var book : copies.keySet()) {
			var candidate = candidate(book, config, seed);
			if (candidate == null) continue;
			if (candidate.requiredRank() <= rank) {
				selected.put(book, candidate);
				continue;
			}
			// Keep previews separate from real stock so locking never resets uses or demand.
			var display = book.stack().copy();
			var lore = display.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
			if (lore.lines().size() >= ItemLore.MAX_LINES) lore = ItemLore.EMPTY;
			var tier = Component.translatable("merchant.level." + candidate.requiredRank());
			display.set(DataComponents.LORE, lore.withLineAdded(
					Component.literal("Requires librarian rank: ").append(tier).withStyle(ChatFormatting.RED)));
			var key = new Book(display);
			int cost = Math.max(settings.minimumCost(), candidate.cost());
			var previous = stock.get(key);
			if (previous != null && previous.getMaxUses() == 0 && previous.getBaseCostA().getCount() == cost) {
				previews.put(key, stock.remove(key));
			} else {
				// Zero maximum uses keeps the vanilla crossed arrow even after restocking.
				previews.put(key, new MerchantOffer(new ItemCost(Items.EMERALD, cost),
						Optional.of(new ItemCost(Items.BOOK)), display, 0, 0, 0, 0.0F, 0));
			}
		}
		int remembered = Math.max(order.size(), capacity);
		learned.clear();
		for (var candidate : pool) {
			if (capacity > 0 || learned.size() < remembered) learned.add(candidate.id());
			if (capacity > 0 && selected.putIfAbsent(candidate.book(), candidate) == null) capacity--;
		}
		Map<Book, MerchantOffer> desired = new LinkedHashMap<>();
		for (var candidate : selected.values()) {
			var book = candidate.book();
			var previous = stock.remove(book);
			int cost = Math.max(settings.minimumCost(), candidate.cost());
			int discount = 0;
			var discounts = new Random(seed ^ candidate.priority());
			int duplicates = Math.min(settings.duplicateLimit(), copies.getOrDefault(book, 1) - 1);
			for (int i = 0; i < duplicates; i++) {
				discount += discounts.nextInt(settings.minDiscount(), settings.maxDiscount() + 1);
			}
			discount = Math.min(discount, cost - settings.minimumCost());
			int xp = EnchantmentRanks.bookXp(candidate.requiredRank());
			MerchantOffer offer = previous;
			if (previous == null || previous.getBaseCostA().getCount() != cost || previous.getXp() != xp) {
				offer = new MerchantOffer(new ItemCost(Items.EMERALD, cost),
						Optional.of(new ItemCost(Items.BOOK)), book.stack().copy(),
						previous == null ? 0 : previous.getUses(), 12, xp, 0.05F,
						previous == null ? 0 : previous.getDemand());
			}
			// Books without duplicates still need the floor after reputation discounts.
			duplicateDiscounts.put(offer, discount);
			if (!known.contains(book)) {
				// A curated copy of a known book can also free a slot for a new title.
				if (copies.containsKey(book) || regularSlots == 0) sources.put(offer, ShelfSources.CHISELED);
				else {
					sources.put(offer, ShelfSources.BOOKSHELF);
					regularSlots--;
				}
			}
			desired.put(book, offer);
		}
		previews.values().forEach(offer -> sources.put(offer, ShelfSources.CHISELED));
		previews.forEach(desired::putIfAbsent);
		return desired;
	}

	private static Candidate candidate(Book book, ShopConfig.Assignments config, long seed) {
		var stored = book.stack().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
		if (stored.isEmpty()) return null;
		var ids = new ArrayList<String>();
		int cost = 0;
		int requiredRank = 1;
		boolean doublePrice = false;
		for (var enchant : stored.entrySet()) {
			var key = enchant.getKey().unwrapKey();
			if (key.isEmpty()) return null;
			String id = key.get().identifier().toString();
			int level = enchant.getIntValue();
			Integer required = config.entries().getOrDefault(id, Map.of()).get(level);
			if (required == null) return null;
			requiredRank = Math.max(requiredRank, required);
			String entry = id + "/" + level;
			ids.add(entry);
			// EnchantRandomlyFunction's additional trade cost, stable across library refreshes.
			var price = new java.util.SplittableRandom(seed ^ ("price/" + entry).hashCode());
			cost += 2 + price.nextInt(5 + 10 * level) + 3 * level;
			doublePrice |= enchant.getKey().is(EnchantmentTags.DOUBLE_TRADE_PRICE);
		}
		// VillagerTrade doubles the whole book once if any enchantment has the tag.
		if (doublePrice) cost *= 2;
		ids.sort(String::compareTo);
		String id = String.join(",", ids);
		long priority = new java.util.SplittableRandom(seed ^ id.hashCode()).nextLong();
		return new Candidate(book, id, Math.min(64, cost), priority, requiredRank);
	}

	// Skip unloaded chunks and sections whose palette cannot contain either shelf type.
	private static int scan(ServerLevel world, BlockPos center, int radius, Map<Book, Integer> copies) {
		int count = 0;
		int x = center.getX(), y = center.getY(), z = center.getZ();
		for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) {
			for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) {
				var chunk = world.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) continue;
				int first = Math.max(0, chunk.getSectionIndex(y - radius));
				int last = Math.min(chunk.getSectionsCount() - 1, chunk.getSectionIndex(y + radius));
				for (int index = first; index <= last; index++) {
					var section = chunk.getSection(index);
					if (!section.maybeHas(s -> s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF))) continue;
					int bottom = chunk.getSectionYFromSectionIndex(index) << 4;
					for (var pos : BlockPos.betweenClosed(cx << 4, bottom, cz << 4,
							(cx << 4) + 15, bottom + 15, (cz << 4) + 15)) {
						if (pos.distSqr(center) > radius * radius) continue;
						var state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
						if (state.is(Blocks.BOOKSHELF)) count++;
						else if (state.is(Blocks.CHISELED_BOOKSHELF)
								&& chunk.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity shelf) {
							for (var stack : shelf.getItems()) {
								if (stack.is(Items.ENCHANTED_BOOK)) copies.merge(new Book(stack.copyWithCount(1)), 1, Integer::sum);
							}
						}
					}
				}
			}
		}
		return count;
	}
}
