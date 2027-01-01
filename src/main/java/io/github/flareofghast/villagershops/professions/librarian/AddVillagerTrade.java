package io.github.flareofghast.villagershops.professions.librarian;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.flareofghast.villagershops.common.ShopConfig;
import io.github.flareofghast.villagershops.common.ShopSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.Map;

public final class AddVillagerTrade {
	private AddVillagerTrade() {}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("addVillagerTrade")
				.then(Commands.argument("villager", EntityArgument.entity())
						.then(Commands.argument("enchantment", ResourceArgument.resource(Registries.ENCHANTMENT))
								.then(Commands.argument("level", IntegerArgument.integer(1))
										.executes(AddVillagerTrade::execute))));
	}

	private static int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		var source = context.getSource();
		if (!(EntityArgument.getEntity(context, "villager") instanceof Villager villager)
				|| !villager.isAlive() || villager.isBaby() || !(villager.level() instanceof ServerLevel world)) {
			return fail(source, "Select one living adult librarian.");
		}
		var session = ((ShopSession.Access) villager).villagershops$current();
		if (!(session.shop() instanceof LibrarianShop shop)) return fail(source, "That villager is not a librarian.");

		var enchantment = ResourceArgument.getEnchantment(context, "enchantment");
		int level = IntegerArgument.getInteger(context, "level");
		var type = enchantment.value();
		if (level < type.getMinLevel() || level > type.getMaxLevel()) {
			return fail(source, "Choose an enchantment level from " + type.getMinLevel() + " to " + type.getMaxLevel() + ".");
		}
		if (!enchantment.is(EnchantmentTags.TRADEABLE)) return fail(source, "This enchantment is not tradeable.");
		String id = enchantment.key().identifier().toString();
		var ranks = ShopConfig.active(world.getServer()).entries().getOrDefault(id, Map.of());
		Integer rank = ranks.get(level);
		if (rank == null) return fail(source, "This enchantment level has no assigned rank.");
		if (rank > villager.getVillagerData().level()) {
			source.sendFailure(Component.literal("Requires librarian rank ").append(Component.translatable("merchant.level." + rank)));
			return 0;
		}

		// Resolve existing natural rolls before checking for a duplicate on a closed shop.
		boolean trading = villager.getTradingPlayer() != null;
		if (!trading) shop.refresh(villager, world, villager.getOffers());
		if (!shop.addBook(id + "/" + level)) return fail(source, "This librarian already knows that book.");
		if (trading) session.requestRefresh();
		else shop.refresh(villager, world, villager.getOffers());
		source.sendSuccess(() -> Component.literal("Added " + id + " level " + level + " to ")
				.append(villager.getDisplayName()), true);
		return 1;
	}

	private static int fail(CommandSourceStack source, String message) {
		source.sendFailure(Component.literal(message));
		return 0;
	}
}
