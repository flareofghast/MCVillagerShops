package io.github.flareofghast.villagershops.professions.librarian.client;

import io.github.flareofghast.villagershops.professions.librarian.LibrarySettings;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class LibrarySettingsScreen extends Screen {
	private record Setting(String label, String help) {}

	private static final Setting[] SETTINGS = {
			new Setting("Lectern radius (blocks)", "Count shelves within 1–64 blocks of the lectern in every direction, including above and below. Walls do not block shelves."),
			new Setting("Min new enchantments per shelf", "Each regular bookshelf unlocks at least this many new enchantments if enough are available at the librarian’s rank. Choose 1–9999. Default 1."),
			new Setting("Max new enchantments per shelf", "Each regular bookshelf unlocks up to this many new enchantments. Choose 1–9999. Default 2. Match the minimum for a fixed amount."),
			new Setting("Min discount per copy", "Each extra identical book in nearby chiseled shelves reduces the price by at least this many emeralds, down to the minimum price. Choose 1–64."),
			new Setting("Max discount per copy", "Each extra copy saves up to this many emeralds. Choose 1–64. Match the minimum for a fixed discount."),
			new Setting("Effective extra copies", "Count up to 1–9999 copies beyond the first book. Extra copies never add stock."),
			new Setting("Minimum emerald price", "The lowest price for an enchanted book after all discounts, including reputation and Hero of the Village. Choose 1–64 emeralds.")
	};
	private final Screen parent;
	private final Consumer<LibrarySettings> apply;
	private final EditBox[] fields = new EditBox[SETTINGS.length];
	private final LibrarySettings initial;
	private String error = "";

	public LibrarySettingsScreen(Screen parent, boolean world, LibrarySettings initial, Consumer<LibrarySettings> apply) {
		super(Component.literal("Library Settings - " + (world ? "This World" : "Shared")));
		this.parent = parent;
		this.initial = initial;
		this.apply = apply;
	}

	@Override
	protected void init() {
		int top = height / 2 - 80;
		for (int i = 0; i < fields.length; i++) {
			String previous = fields[i] == null ? null : fields[i].getValue();
			var field = new EditBox(font, width / 2 + 79, top + i * 19, 52, 16, Component.literal(SETTINGS[i].label())) {
				@Override
				public void insertText(String text) {
					int remaining = getValue().length() - getHighlighted().length();
					if (remaining + text.length() > 4 || !text.matches("[0-9]*")) return;
					if (remaining == 0 && text.startsWith("0")) return;
					super.insertText(text);
				}
			};
			// Deleting the leading digit of 10 can leave a zero. Allow blank while editing.
			field.setResponder(value -> {
				if (value.startsWith("0")) field.setValue(value.replaceFirst("^0+", ""));
			});
			field.setTooltip(Tooltip.create(Component.literal(SETTINGS[i].help())));
			field.setMaxLength(4);
			fields[i] = addRenderableWidget(field);
			if (previous != null) field.setValue(previous);
		}
		if (!initialized) {
			populate(initial);
			initialized = true;
		}
		addRenderableWidget(Button.builder(Component.literal("Defaults"), b -> populate(LibrarySettings.DEFAULT))
				.tooltip(Component.literal("Reset library settings. Enchantment ranks and book rolls stay unchanged."))
				.bounds(width / 2 - 132, top + 173, 84, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
				.tooltip(Component.literal("Discard changes made on this page and return to the editor."))
				.bounds(width / 2 - 42, top + 173, 84, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Apply"), b -> submit())
				.tooltip(Component.literal("Update the current draft. Click Save in the editor to keep these settings."))
				.bounds(width / 2 + 48, top + 173, 84, 20).build());
	}

	private boolean initialized;

	private void populate(LibrarySettings settings) {
		int[] values = { settings.radius(), settings.minPerShelf(), settings.maxPerShelf(),
				settings.minDiscount(), settings.maxDiscount(), settings.duplicateLimit(), settings.minimumCost() };
		for (int i = 0; i < fields.length; i++) fields[i].setValue(Integer.toString(values[i]));
		error = "";
	}

	private int number(int i) {
		return Integer.parseInt(fields[i].getValue());
	}

	private void submit() {
		try {
			apply.accept(new LibrarySettings(number(0), number(1), number(2), number(3),
					number(4), number(5), number(6)));
			onClose();
		} catch (NumberFormatException exception) {
			error = "Enter a positive whole number in every field";
		} catch (IllegalArgumentException exception) {
			error = exception.getMessage();
		}
	}

	@Override
	public void onClose() {
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int top = height / 2 - 80;
		graphics.fill(width / 2 - 153, top - 36, width / 2 + 153, top + 199, 0xDD101010);
		super.extractRenderState(graphics);
		graphics.centeredText(font, title, width / 2, top - 30, 0xFFFFFFFF);
		graphics.centeredText(font, "Apply here, then Save in the editor", width / 2, top - 16, 0xFFCCCCCC);
		for (int i = 0; i < fields.length; i++) {
			int y = fields[i].getY();
			graphics.text(font, SETTINGS[i].label(), width / 2 - 131, y + 4, 0xFFFFFFFF);
			if (graphics.mouseX() >= width / 2 - 131 && graphics.mouseX() < fields[i].getX()
					&& graphics.mouseY() >= y && graphics.mouseY() < y + fields[i].getHeight()) {
				graphics.setTooltipForNextFrame(Tooltip.splitTooltip(minecraft, Component.literal(SETTINGS[i].help())),
						graphics.mouseX(), graphics.mouseY());
			}
		}
		graphics.centeredText(font, error, width / 2, top + 156, 0xFFFF9999);
	}
}
