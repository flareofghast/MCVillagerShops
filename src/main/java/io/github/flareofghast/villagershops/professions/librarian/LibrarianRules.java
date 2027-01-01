package io.github.flareofghast.villagershops.professions.librarian;

import io.github.flareofghast.villagershops.common.ProfessionRules;
import io.github.flareofghast.villagershops.common.VillagerShop;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;
import java.util.Set;

public final class LibrarianRules extends ProfessionRules {
	public LibrarianRules() {
		super("minecraft:librarian", Items.LECTERN);
	}

	private static final String MASTER = "minecraft:librarian/villagershops:librarian/5/random_enchanted_book";
	private static final String EXPERT = "minecraft:librarian/minecraft:librarian/4/emerald_book_and_enchanted_book";
	private static final Map<String, ExtraTrade> EXTRA = Map.of(MASTER, new ExtraTrade(EXPERT, 5));
	private static final Set<String> STANDARD_ROLLS = Set.of(
			"minecraft:librarian/minecraft:librarian/1/emerald_and_book_enchanted_book",
			"minecraft:librarian/minecraft:librarian/2/emerald_and_book_enchanted_book",
			"minecraft:librarian/minecraft:librarian/3/emerald_and_book_enchanted_book",
			EXPERT, MASTER);

	public static boolean standardBookRoll(String template) {
		return STANDARD_ROLLS.contains(template);
	}

	@Override public Map<String, ExtraTrade> extraTrades() { return EXTRA; }

	@Override public VillagerShop createShop() { return new LibrarianShop(); }

	@Override public boolean repeatable(String template) {
		return template.endsWith("_enchanted_book");
	}

	@Override public Set<Block> watchedBlocks() {
		return Set.of(Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF, Blocks.LECTERN);
	}
}
