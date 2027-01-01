package io.github.flareofghast.villagershops.common.client;

import io.github.flareofghast.villagershops.common.Professions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class EditorTab {
	static final EditorTab ENCHANTMENTS = new EditorTab("ENCHANTMENTS", "Enchantment Ranks",
			Items.ENCHANTED_BOOK, "", "Drop on X to clear a rank");
	static final List<EditorTab> ALL = buildTabs();

	final String key;
	final ItemStack icon;
	final String label;
	final String dragHint;
	final String resetHint;

	private EditorTab(String key, String label, Item item, String dragHint, String resetHint) {
		this.key = key;
		this.label = label;
		this.icon = new ItemStack(item);
		this.dragHint = dragHint;
		this.resetHint = resetHint;
	}

	private static List<EditorTab> buildTabs() {
		var tabs = new ArrayList<EditorTab>();
		for (var rules : Professions.ALL) {
			String path = rules.id().substring(rules.id().indexOf(':') + 1);
			String label = Character.toUpperCase(path.charAt(0)) + path.substring(1);
			boolean library = rules.id().equals("minecraft:librarian");
			tabs.add(new EditorTab(path.toUpperCase(Locale.ROOT), label, rules.workstation(),
					library ? "Drag a roll to add a book chance" : "Drag into a rank",
					library ? "X removes rolls or resets trades" : "Drop on X to restore default"));
			if (library) tabs.add(ENCHANTMENTS);
		}
		return List.copyOf(tabs);
	}
}
