package io.github.flareofghast.villagershops.common.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Locale;

@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends AbstractContainerScreen<MerchantMenu> {
	@Shadow private ScrollableLayout tradeArea;
	@Shadow private void tradesChanged() { throw new AssertionError(); }
	@Unique private EditBox villagershops$search;
	@Unique private String villagershops$query = "";
	@Unique private int villagershops$matchesCount;

	protected MerchantScreenMixin(MerchantMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	protected void init() {
		super.init();
		String text = villagershops$search == null ? "" : villagershops$search.getValue();
		var label = Component.literal("Search trades");
		villagershops$search = addRenderableWidget(new EditBox(font, leftPos + 5, topPos - 21, 134, 18, label));
		villagershops$search.setHint(label);
		villagershops$search.setMaxLength(100);
		villagershops$search.setValue(text);
		villagershops$search.setResponder(value -> {
			villagershops$query = value.strip().toLowerCase(Locale.ROOT);
			if (tradeArea != null) tradeArea.setScrollAmount(0);
			tradesChanged();
		});
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void villagershops$positionSearch(CallbackInfo ci) {
		if (villagershops$search != null) villagershops$search.setPosition(leftPos + 5, topPos - 21);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void villagershops$clearSearch(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (event.isRightMouse() && villagershops$search.isMouseOver(event.x(), event.y())) {
			villagershops$search.setValue("");
			setFocused(villagershops$search);
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "tradesChanged", at = @At("HEAD"))
	private void villagershops$resetCount(CallbackInfo ci) {
		villagershops$matchesCount = 0;
	}

	// Filter the layout only. Vanilla buttons retain the real server offer index.
	@WrapOperation(method = "tradesChanged", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/layouts/LinearLayout;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"))
	private LayoutElement villagershops$filter(LinearLayout layout, LayoutElement button,
			Operation<LayoutElement> add, @Local(index = 5) int index) {
		var offer = menu.getOffers().get(index);
		if (!villagershops$query.isEmpty() && !villagershops$contains(offer.getResult())
				&& !villagershops$contains(offer.getBaseCostA()) && !villagershops$contains(offer.getCostB())) {
			return button;
		}
		villagershops$matchesCount++;
		((io.github.flareofghast.villagershops.common.client.VillagerShopsClient.OfferRow) button).villagershops$bind(menu, index);
		return add.call(layout, button);
	}

	@Unique
	private boolean villagershops$contains(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (villagershops$includes(stack.getHoverName().getString())
				|| villagershops$includes(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) return true;
		var enchantments = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, stack.getEnchantments());
		for (var entry : enchantments.entrySet()) {
			var enchantment = entry.getKey();
			int level = entry.getIntValue();
			String fullName = Enchantment.getFullname(enchantment, level).getString();
			String numeric = enchantment.value().description().getString() + " " + level;
			if (villagershops$includes(fullName) || villagershops$includes(numeric)
					|| enchantment.unwrapKey().filter(key -> villagershops$includes(key.identifier() + " " + level)).isPresent()) {
				return true;
			}
		}
		return false;
	}

	@Unique
	private boolean villagershops$includes(String text) {
		return text.toLowerCase(Locale.ROOT).contains(villagershops$query);
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	private void villagershops$showCount(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (villagershops$query.isEmpty()) return;
		String count = villagershops$matchesCount == 0 ? "No matches" : villagershops$matchesCount + " / " + menu.getOffers().size();
		graphics.text(font, count, leftPos + 145, topPos - 16, 0xFFFFFFFF);
	}

	@Shadow private int selectedOfferIndex;
	@Shadow private boolean hasSelectedTrade;
	@Unique private MerchantOffer villagershops$selected;

	@Inject(method = "selectTrade", at = @At("HEAD"))
	private void villagershops$rememberSelection(int index, CallbackInfo ci) {
		var offers = menu.getOffers();
		villagershops$selected = offers.get(index);
	}

	@Unique
	private boolean villagershops$matches(MerchantOffer offer) {
		if (!ItemStack.matches(villagershops$selected.getResult(), offer.getResult())) return false;
		// A duplicate book can change the price of the same library offer.
		return offer.getResult().is(Items.ENCHANTED_BOOK)
				|| (ItemStack.matches(villagershops$selected.getBaseCostA(), offer.getBaseCostA())
				&& ItemStack.matches(villagershops$selected.getCostB(), offer.getCostB()));
	}

	@Inject(method = "tradesChanged", at = @At("TAIL"))
	private void villagershops$restoreSelection(CallbackInfo ci) {
		if (!hasSelectedTrade || villagershops$selected == null) return;
		var offers = menu.getOffers();
		if (selectedOfferIndex < offers.size() && villagershops$matches(offers.get(selectedOfferIndex))) return;
		for (int i = 0; i < offers.size(); i++) {
			if (villagershops$matches(offers.get(i))) {
				selectedOfferIndex = i;
				menu.setSelectionHint(i);
				return;
			}
		}
		hasSelectedTrade = false;
		selectedOfferIndex = 0;
		villagershops$selected = null;
		menu.setSelectionHint(0);
	}
}
