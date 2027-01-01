package io.github.flareofghast.villagershops.common;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Map;
import java.util.Set;

/** Stateless profession definition. Mutable state belongs to a villager's shop. */
public class ProfessionRules {
	private final String id;
	private final Item workstation;

	protected ProfessionRules(String id, Item workstation) {
		this.id = id;
		this.workstation = workstation;
	}

	public final String id() { return id; }
	public final Item workstation() { return workstation; }

	public VillagerShop createShop() { return VillagerShop.STANDARD; }
	public Set<Block> watchedBlocks() { return Set.of(); }
	public boolean repeatable(String template) { return false; }

	/** Additional pool entries backed by an existing registered trade. */
	public Map<String, ExtraTrade> extraTrades() { return Map.of(); }

	public record ExtraTrade(String source, int rank) {}

	final Identifier tradeId(String key) {
		String template = TradePools.template(key);
		var extra = extraTrades().get(template);
		String source = extra == null ? template : extra.source();
		return Identifier.parse(source.substring(source.indexOf('/') + 1));
	}
}
