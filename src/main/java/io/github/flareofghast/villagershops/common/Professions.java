package io.github.flareofghast.villagershops.common;

import io.github.flareofghast.villagershops.professions.armorer.ArmorerRules;
import io.github.flareofghast.villagershops.professions.butcher.ButcherRules;
import io.github.flareofghast.villagershops.professions.cartographer.CartographerRules;
import io.github.flareofghast.villagershops.professions.cleric.ClericRules;
import io.github.flareofghast.villagershops.professions.farmer.FarmerRules;
import io.github.flareofghast.villagershops.professions.fisherman.FishermanRules;
import io.github.flareofghast.villagershops.professions.fletcher.FletcherRules;
import io.github.flareofghast.villagershops.professions.leatherworker.LeatherworkerRules;
import io.github.flareofghast.villagershops.professions.librarian.LibrarianRules;
import io.github.flareofghast.villagershops.professions.mason.MasonRules;
import io.github.flareofghast.villagershops.professions.shepherd.ShepherdRules;
import io.github.flareofghast.villagershops.professions.toolsmith.ToolsmithRules;
import io.github.flareofghast.villagershops.professions.weaponsmith.WeaponsmithRules;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.function.Function;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class Professions {
	private Professions() {}

	// Declaration order determines the workstation order in the editor.
	public static final List<ProfessionRules> ALL = List.of(
			new LibrarianRules(),
			new ArmorerRules(),
			new ButcherRules(),
			new CartographerRules(),
			new ClericRules(),
			new FarmerRules(),
			new FishermanRules(),
			new FletcherRules(),
			new LeatherworkerRules(),
			new MasonRules(),
			new ShepherdRules(),
			new ToolsmithRules(),
			new WeaponsmithRules());
	private static final Map<String, ProfessionRules> BY_ID = ALL.stream()
			.collect(Collectors.toUnmodifiableMap(ProfessionRules::id, Function.identity()));
	private static final ProfessionRules STANDARD = new ProfessionRules("minecraft:none", Items.AIR);
	private static final Set<Block> WATCHED = ALL.stream().flatMap(rules -> rules.watchedBlocks().stream())
			.collect(Collectors.toUnmodifiableSet());

	public static boolean watches(Block block) { return WATCHED.contains(block); }

	public static ProfessionRules forProfession(String id) {
		return BY_ID.getOrDefault(id, STANDARD);
	}

	static ProfessionRules forTrade(String key) {
		int slash = key.indexOf('/');
		return slash < 0 ? STANDARD : forProfession(key.substring(0, slash));
	}
}
