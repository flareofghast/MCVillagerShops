package io.github.flareofghast.villagershops.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.flareofghast.villagershops.common.network.EditorPayload;
import io.github.flareofghast.villagershops.professions.librarian.client.LibrarySettingsScreen;
import io.github.flareofghast.villagershops.professions.librarian.LibrarySettings;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public final class ShopEditorScreen extends Screen {
	private static final Gson GSON = new Gson();
	private static final int PAGE_HEIGHT = 20;
	private static final String[] RANK_NAMES = {
			"Novice", "Apprentice", "Journeyman", "Expert", "Master"
	};
	private static final int CATALOGUE_TOP = 64;
	private static final int CATALOGUE_ROW_HEIGHT = 21;
	private static final int BOOK_GRID_TOP = CATALOGUE_TOP;
	private static final int CHEST_COLUMNS = 9;
	private static final int CHEST_SLOT_SIZE = 24;
	private static final int CHEST_SLOT_GAP = 2;
	private static final int CHEST_HEADER_HEIGHT = 16;
	private static final int CHEST_GAP = 4;
	private static final int CHEST_PADDING = 4;
	private EditorTab job = EditorTab.ALL.getFirst();
	private final Map<EditorTab, List<CatalogueEntry>> catalogues = new java.util.HashMap<>();
	private List<CatalogueEntry> books = new ArrayList<>();
	private final TradeDraft sharedTrades = new TradeDraft();
	private final TradeDraft worldTrades = new TradeDraft();

	private TradeDraft tradeDraft() {
		return editingWorld ? worldTrades : sharedTrades;
	}

	private int tabLeft(EditorTab tab) {
		int spacing = Math.min(24, (width - 22) / (EditorTab.ALL.size() - 1));
		return (width - 22 - (EditorTab.ALL.size() - 1) * spacing) / 2 + EditorTab.ALL.indexOf(tab) * spacing;
	}

	private void selectJob(EditorTab tab) {
		if (tab == job) return;
		job = tab;
		books = catalogues.get(job);
		draggedBook = null;
		bookPage = bookBoardScroll = 0;
		searchBox.setValue("");
		refreshLists();
	}
	private final Map<String, TreeMap<Integer, Integer>> sharedAssignments = new TreeMap<>();
	private final Map<String, TreeMap<Integer, Integer>> worldAssignments = new TreeMap<>();
	private String searchText = "";
	private String status;
	private long revision;
	private int bookPage;
	private int catalogueRows = 1;
	private int bookBoardScroll;
	private CatalogueEntry draggedBook;
	private boolean draggingFromCatalogue;
	private double draggedMouseX;
	private double draggedMouseY;
	private double hoveredMouseX = -1;
	private double hoveredMouseY = -1;
	private boolean worldOverride;
	private boolean editingWorld;
	private boolean worldDraftStarted;
	private List<CatalogueEntry> filteredBooks = List.of();
	private EditBox searchBox;
	private Button previousBookPage;
	private Button nextBookPage;
	private Button scopeButton;
	private Button resetWorldButton;
	private Button libraryButton;
	private Button rankDefaultsButton;
	private final Map<String, TreeMap<Integer, Integer>> defaultRanks = new TreeMap<>();
	private LibrarySettings sharedLibrary;
	private LibrarySettings worldLibrary;

	private void openLibrary() {
		minecraft.setScreenAndShow(new LibrarySettingsScreen(this, editingWorld,
				editingWorld ? worldLibrary : sharedLibrary, settings -> {
					if (editingWorld) worldLibrary = settings;
					else sharedLibrary = settings;
					status = "Library settings updated. Click Save to keep changes.";
				}));
	}

	public ShopEditorScreen(String stateJson) {
		super(Component.literal("Villager Shops"));
		readState(stateJson);
	}

	@Override
	protected void init() {
		for (EditorTab tab : EditorTab.ALL) {
			var button = addRenderableWidget(Button.builder(Component.literal(tab.label), b -> selectJob(tab))
					.bounds(tabLeft(tab), 2, 22, 22).build());
			button.setMessage(Component.empty());
			button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(tab.label + " - " + tab.icon.getHoverName().getString())));
		}
		int left = catalogueLeft();
		// Size both panels from the screen, independent of the selected profession.
		int first = bookPage * catalogueRows;
		int pageY = boardBottom() - PAGE_HEIGHT;
		catalogueRows = Math.max(1, (pageY - CATALOGUE_TOP - 4) / CATALOGUE_ROW_HEIGHT);
		bookPage = first / catalogueRows;
		searchBox = addRenderableWidget(new EditBox(font, left, 40, catalogueWidth(), 20, Component.literal("Search trades or enchantments")));
		searchBox.setMaxLength(100);
		searchBox.setValue(searchText);
		searchBox.setResponder(value -> {
			searchText = value.toLowerCase(Locale.ROOT);
			bookPage = 0;
			refreshLists();
		});

		previousBookPage = addRenderableWidget(Button.builder(Component.literal("<"), button -> {
			bookPage--;
			refreshLists();
		}).bounds(left, pageY, 70, PAGE_HEIGHT).build());
		nextBookPage = addRenderableWidget(Button.builder(Component.literal(">"), button -> {
			bookPage++;
			refreshLists();
		}).bounds(left + catalogueWidth() - 70, pageY, 70, PAGE_HEIGHT).build());

		rankDefaultsButton = addRenderableWidget(Button.builder(Component.literal("Default Ranks"), button -> {
			copyAssignments(defaultRanks, assignmentsForScope());
			bookBoardScroll = 0;
			status = "Default ranks applied. Click Save to keep changes.";
			refreshLists();
		}).bounds(boardLeft(), 27, 96, 18).build());
		rankDefaultsButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
				Component.literal("Rank vanilla books by average emerald cost, including double pricing. All modded book levels start at Novice.")));
		libraryButton = addRenderableWidget(Button.builder(Component.literal("Library Settings"), button -> openLibrary())
				.bounds(boardLeft() + 100, 27, 104, 18).build());
		scopeButton = addRenderableWidget(Button.builder(Component.empty(), button -> toggleScope())
				.bounds(this.width / 2 - 222, this.height - 30, 120, 20)
				.build());
		resetWorldButton = addRenderableWidget(Button.builder(Component.literal("Use shared settings"), button -> resetWorld())
				.bounds(this.width / 2 - 96, this.height - 30, 120, 20)
				.build());
		addRenderableWidget(Button.builder(Component.literal("Save"), button -> save())
				.bounds(this.width / 2 + 30, this.height - 30, 76, 20)
				.build());
		addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
				.bounds(this.width / 2 + 112, this.height - 30, 76, 20)
				.build());
		refreshLists();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		graphics.fill(this.width / 2 - 246, 26, this.width / 2 + 246, this.height - 20, 0xC0101010);
		super.extractRenderState(graphics);
		for (EditorTab tab : EditorTab.ALL) {
			int x = tabLeft(tab);
			if (tab == job) {
				graphics.fill(x, 2, x + 22, 24, 0xFF805522);
				drawBorder(graphics, new UiBounds(x, 2, 22, 22), 0xFFFFDA70);
			}
			graphics.item(tab.icon, x + 3, 5);
		}
		graphics.text(font, job == EditorTab.ENCHANTMENTS ? job.label : job.label + " - Trades", catalogueLeft(), 29, 0xFFFFFFFF);
		renderRankHeader(graphics);
		graphics.centeredText(font, (bookPage + 1) + "/" + Math.max(1, maxBookPage() + 1),
				catalogueLeft() + catalogueWidth() / 2, previousBookPage.getY() + 6, 0xFFAAAAAA);
		renderBookCatalogue(graphics);
		renderBookBoard(graphics);
		CatalogueEntry hoveredBook = getHoveredBook();
		if (hoveredBook != null && draggedBook == null) {
			renderBookTooltip(graphics, hoveredBook);
		}

		String source = editingWorld
				? (worldOverride ? "Editing this world's override" : "Editing this world's draft")
				: "Editing shared settings";
		graphics.text(font, source, this.width / 2 - font.width(source) / 2, this.height - 45, 0xFFD0D0D0);
		if (status != null && !status.isBlank()) {
			graphics.text(font, status, this.width / 2 - font.width(status) / 2, this.height - 58, 0xFFFFFF55);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		super.onClose();
	}

	private void readState(String stateJson) {
		JsonObject state = JsonParser.parseString(stateJson).getAsJsonObject();
		revision = state.get("revision").getAsLong();
		status = state.has("status") ? state.get("status").getAsString() : "";
		worldOverride = state.get("worldOverride").getAsBoolean();
		editingWorld = state.has("editingScope") && "world".equals(state.get("editingScope").getAsString());
		worldDraftStarted = worldOverride || editingWorld;
		readAssignments(state.getAsJsonObject("defaultRanks"), defaultRanks);
		readAssignments(state.getAsJsonObject("global"), sharedAssignments);
		readAssignments(state.getAsJsonObject("world"), worldAssignments);
		books.clear();
		state.getAsJsonArray("enchantments").forEach(element -> {
			JsonObject object = element.getAsJsonObject();
			String id = object.get("id").getAsString();
			String name = object.get("name").getAsString();
			int minLevel = object.get("minLevel").getAsInt();
			int maxLevel = object.get("maxLevel").getAsInt();
			for (int level = minLevel; level <= maxLevel; level++) {
				books.add(new CatalogueEntry(id, name, level));
			}
		});
		books.sort(Comparator.comparing(CatalogueEntry::name, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(CatalogueEntry::id)
				.thenComparingInt(CatalogueEntry::level));
		for (EditorTab tab : EditorTab.ALL) catalogues.put(tab, new ArrayList<>());
		catalogues.put(EditorTab.ENCHANTMENTS, books);
		var tradeItems = state.has("tradeItems") ? state.getAsJsonObject("tradeItems") : new JsonObject();
		for (var entry : state.getAsJsonObject("trades").entrySet()) {
			String id = entry.getKey();
			String profession = id.substring("minecraft:".length(), id.indexOf('/'));
			for (EditorTab tab : EditorTab.ALL) {
				if (!tab.key.equalsIgnoreCase(profession)) continue;
				int rank = entry.getValue().getAsInt();
				catalogues.get(tab).add(CatalogueEntry.trade(id, tradeItems.getAsJsonObject(id), tab, rank));
			}
		}
		for (var entries : catalogues.values()) {
			entries.sort(Comparator.comparingInt(entry -> entry.repeatable() ? entry.defaultRank() : 6));
		}
		sharedLibrary = LibrarySettings.read(state.getAsJsonObject("global"));
		worldLibrary = LibrarySettings.read(state.getAsJsonObject("world"));
		sharedTrades.read(state.getAsJsonObject("global"));
		worldTrades.read(state.getAsJsonObject("world"));
		if (state.has("job")) {
			for (EditorTab tab : EditorTab.ALL) if (tab.key.equals(state.get("job").getAsString())) job = tab;
		}
		books = catalogues.get(job);
		if (!worldOverride && !worldDraftStarted) {
			copyAssignments(sharedAssignments, worldAssignments);
			worldTrades.copyFrom(sharedTrades);
			worldLibrary = sharedLibrary;
		}
	}

	private void readAssignments(JsonObject config, Map<String, TreeMap<Integer, Integer>> target) {
		target.clear();
		JsonObject assignments = config.getAsJsonObject("assignments");
		for (Map.Entry<String, com.google.gson.JsonElement> enchantment : assignments.entrySet()) {
			TreeMap<Integer, Integer> levels = new TreeMap<>();
			for (Map.Entry<String, com.google.gson.JsonElement> level : enchantment.getValue().getAsJsonObject().entrySet()) {
				levels.put(Integer.parseInt(level.getKey()), level.getValue().getAsInt());
			}
			target.put(enchantment.getKey(), levels);
		}
	}

	private void refreshLists() {
		// Collapse only the catalogue. Chests still need every original ID and saved copy.
		var standardRoll = books.stream().filter(CatalogueEntry::standardRoll).findFirst().orElse(null);
		filteredBooks = books.stream()
				.filter(book -> !book.standardRoll() || book == standardRoll)
				.filter(book -> searchText.isBlank()
						|| book.id().toLowerCase(Locale.ROOT).contains(searchText)
						|| book.name().toLowerCase(Locale.ROOT).contains(searchText)
						|| book.exchange().toLowerCase(Locale.ROOT).contains(searchText)
						|| book.level() > 0 && ((book.name() + " " + romanLevel(book.level())).toLowerCase(Locale.ROOT).contains(searchText)
						|| (book.name() + " " + book.level()).toLowerCase(Locale.ROOT).contains(searchText)
						|| romanLevel(book.level()).toLowerCase(Locale.ROOT).contains(searchText)
						|| Integer.toString(book.level()).equals(searchText)))
				.toList();
		int maxPage = maxBookPage();
		bookPage = clamp(bookPage, 0, maxPage);
		previousBookPage.active = bookPage > 0;
		nextBookPage.active = bookPage < maxPage;
		bookBoardScroll = clamp(bookBoardScroll, 0, maxBookBoardScroll());
		scopeButton.setMessage(Component.literal(editingWorld ? "This World" : "Shared"));
		resetWorldButton.active = editingWorld;
		libraryButton.setVisible(job == EditorTab.ENCHANTMENTS);
		rankDefaultsButton.setVisible(job == EditorTab.ENCHANTMENTS);
	}

	private int maxBookPage() {
		return Math.max(0, (filteredBooks.size() - 1) / catalogueRows);
	}

	private void toggleScope() {
		editingWorld = !editingWorld;
		if (editingWorld && !worldOverride && !worldDraftStarted) {
			copyAssignments(sharedAssignments, worldAssignments);
			worldTrades.copyFrom(sharedTrades);
			worldLibrary = sharedLibrary;
			worldDraftStarted = true;
		}
		refreshLists();
	}

	private void resetWorld() {
		JsonObject request = new JsonObject();
		request.addProperty("job", job.key);
		request.addProperty("kind", "reset_world");
		request.addProperty("revision", revision);
		ClientPlayNetworking.send(new EditorPayload(GSON.toJson(request)));
	}

	private void save() {
		JsonObject request = new JsonObject();
		request.addProperty("job", job.key);
		request.addProperty("kind", "save");
		request.addProperty("revision", revision);
		request.addProperty("scope", editingWorld ? "world" : "global");
		JsonObject config = new JsonObject();
		config.addProperty("schemaVersion", 1);
		JsonObject assignments = new JsonObject();
		for (Map.Entry<String, TreeMap<Integer, Integer>> enchantment : assignmentsForScope().entrySet()) {
			JsonObject levels = new JsonObject();
			for (Map.Entry<Integer, Integer> level : enchantment.getValue().entrySet()) {
				levels.addProperty(Integer.toString(level.getKey()), level.getValue());
			}
			assignments.add(enchantment.getKey(), levels);
		}
		config.add("assignments", assignments);
		config.add("library", GSON.toJsonTree(editingWorld ? worldLibrary : sharedLibrary));
		config.add("tradeRanks", tradeDraft().toJson());
		request.add("config", config);
		ClientPlayNetworking.send(new EditorPayload(GSON.toJson(request)));
	}

	private Map<String, TreeMap<Integer, Integer>> assignmentsForScope() {
		return editingWorld ? worldAssignments : sharedAssignments;
	}

	private void startDragging(CatalogueEntry book, double mouseX, double mouseY) {
		draggedBook = book;
		draggedMouseX = mouseX;
		draggedMouseY = mouseY;
		hoveredMouseX = mouseX;
		hoveredMouseY = mouseY;
		setDragging(true);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!event.isLeftMouse()) {
			return super.mouseClicked(event, doubleClick);
		}

		CatalogueEntry catalogueBook = catalogueBookAt(event.x(), event.y());
		if (catalogueBook != null) {
			draggingFromCatalogue = true;
			startDragging(catalogueBook, event.x(), event.y());
			return true;
		}
		if (isInsideBoard(event.x(), event.y())) {
			for (int rank = 1; rank <= RANK_NAMES.length; rank++) {
				if (!isVisibleOnBoard(chestBounds(rank))) {
					continue;
				}
				List<CatalogueEntry> books = booksAtRank(rank);
				for (int slot = 0; slot < books.size(); slot++) {
					if (bookSlotBounds(rank, slot).contains(event.x(), event.y())) {
						draggingFromCatalogue = false;
						startDragging(books.get(slot), event.x(), event.y());
						return true;
					}
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		hoveredMouseX = mouseX;
		hoveredMouseY = mouseY;
		super.mouseMoved(mouseX, mouseY);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (draggedBook != null) {
			draggedMouseX = event.x();
			draggedMouseY = event.y();
			hoveredMouseX = event.x();
			hoveredMouseY = event.y();
			return true;
		}
		return super.mouseDragged(event, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (draggedBook != null) {
			int rank = rankAt(event.x(), event.y());
			if (draggingFromCatalogue && draggedBook.repeatable()) {
				if (rank > 0) {
					var template = draggedBook.standardRoll() ? books.stream()
							.filter(entry -> entry.standardRoll() && entry.defaultRank() == rank)
							.findFirst().orElse(draggedBook) : draggedBook;
					tradeDraft().addCopy(template, rank);
				}
			} else if (rank >= 0) {
				setBookRank(draggedBook, rank);
			} else if (isInsideCatalogue(event.x(), event.y())) {
				setBookRank(draggedBook, 0);
			}
			draggedBook = null;
			setDragging(false);
			refreshLists();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (isInsideCatalogue(mouseX, mouseY) && maxBookPage() > 0) {
			bookPage = clamp(bookPage - (int) Math.signum(verticalAmount), 0, maxBookPage());
			refreshLists();
			return true;
		}
		if (isInsideBoard(mouseX, mouseY) && maxBookBoardScroll() > 0) {
			bookBoardScroll = clamp(bookBoardScroll - (int) Math.signum(verticalAmount) * 24, 0, maxBookBoardScroll());
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	private UiBounds catalogueRowBounds(int row) {
		return new UiBounds(
				catalogueLeft(),
				CATALOGUE_TOP + row * CATALOGUE_ROW_HEIGHT,
				catalogueWidth(),
				CATALOGUE_ROW_HEIGHT - 2
		);
	}

	private CatalogueEntry catalogueBookAt(double x, double y) {
		if (!isInsideCatalogue(x, y)) {
			return null;
		}
		int row = (int) ((y - CATALOGUE_TOP) / CATALOGUE_ROW_HEIGHT);
		UiBounds rowBounds = catalogueRowBounds(row);
		if (!rowBounds.contains(x, y)) {
			return null;
		}
		int index = bookPage * catalogueRows + row;
		return index < filteredBooks.size() ? filteredBooks.get(index) : null;
	}

	private boolean isInsideCatalogue(double x, double y) {
		int left = catalogueLeft();
		return x >= left && x < left + catalogueWidth()
				&& y >= CATALOGUE_TOP && y < CATALOGUE_TOP + catalogueRows * CATALOGUE_ROW_HEIGHT;
	}

	private void renderBookCatalogue(GuiGraphicsExtractor graphics) {
		int left = catalogueLeft();
		if (filteredBooks.isEmpty()) {
			graphics.text(font, "No matches", left + 4, CATALOGUE_TOP + 8, 0xFFAAAAAA);
			return;
		}

		for (int row = 0; row < catalogueRows; row++) {
			int index = bookPage * catalogueRows + row;
			if (index >= filteredBooks.size()) {
				break;
			}
			CatalogueEntry book = filteredBooks.get(index);
			UiBounds bounds = catalogueRowBounds(row);
			if (bounds.contains(hoveredMouseX, hoveredMouseY)) {
				graphics.fill(bounds.x, bounds.y, bounds.x + bounds.width, bounds.y + bounds.height, 0x60404040);
			}
			if (!book.equals(draggedBook)) {
				graphics.item(createBookStack(book), bounds.x + 3, bounds.y + 1);
			}
			String label = font.plainSubstrByWidth(book.level() == 0 ? book.name() : book.name() + " " + romanLevel(book.level()), bounds.width - 25);
			graphics.text(font, label, bounds.x + 23, bounds.y + 6, 0xFFFFFFFF);
		}
	}

	private UiBounds unassignBounds() {
		return new UiBounds(boardLeft() + 210, 35, 24, 24);
	}

	private void renderRankHeader(GuiGraphicsExtractor graphics) {
		if (!job.dragHint.isEmpty()) graphics.text(font, job.dragHint, boardLeft(), 36, 0xFFFFFFFF);
		graphics.text(font, job.resetHint, boardLeft(), 48, 0xFFCCCCCC);
		UiBounds box = unassignBounds();
		boolean hovered = box.contains(hoveredMouseX, hoveredMouseY);
		graphics.fill(box.x, box.y, box.x + box.width, box.y + box.height, hovered ? 0xFFBB3838 : 0xFF762626);
		drawBorder(graphics, box, hovered ? 0xFFFFFF55 : 0xFFFF8888);
		graphics.centeredText(font, "X", box.x + box.width / 2, box.y + 8, 0xFFFFFFFF);
	}

	private void renderBookBoard(GuiGraphicsExtractor graphics) {
		graphics.enableScissor(boardLeft(), BOOK_GRID_TOP, boardLeft() + 234, boardBottom());
		for (int rank = 1; rank <= RANK_NAMES.length; rank++) {
			UiBounds bounds = chestBounds(rank);
			if (!isVisibleOnBoard(bounds)) {
				continue;
			}
			boolean hovered = draggedBook != null && bounds.contains(draggedMouseX, draggedMouseY);
			graphics.fill(bounds.x, bounds.y, bounds.x + bounds.width, bounds.y + bounds.height, 0xFF49321E);
			drawBorder(graphics, bounds, hovered ? 0xFFFFFF55 : 0xFF24170D);
			graphics.fill(bounds.x + 1, bounds.y + 1, bounds.x + bounds.width - 1,
					bounds.y + CHEST_HEADER_HEIGHT, hovered ? 0xFF9C713E : 0xFF79532D);
			List<CatalogueEntry> assignedBooks = booksAtRank(rank);
			String label = RANK_NAMES[rank - 1];
			graphics.text(font, label, bounds.x + 5, bounds.y + 4, 0xFFFFFFFF);
			String unit = job == EditorTab.ENCHANTMENTS ? " book" : " choice";
			String count = assignedBooks.size() + unit + (assignedBooks.size() == 1 ? "" : "s");
			graphics.text(font, count, bounds.x + bounds.width - font.width(count) - 5, bounds.y + 4, 0xFFFFE0C0);

			for (int slot = 0; slot < chestSlotCount(rank); slot++) {
				UiBounds slotBounds = bookSlotBounds(rank, slot);
				if (!isVisibleOnBoard(slotBounds)) {
					continue;
				}
				graphics.fill(slotBounds.x, slotBounds.y, slotBounds.x + slotBounds.width,
						slotBounds.y + slotBounds.height, 0xFF292929);
				drawBorder(graphics, slotBounds, 0xFF171717);
				if (slot < assignedBooks.size() && (!assignedBooks.get(slot).equals(draggedBook)
						|| (draggingFromCatalogue && draggedBook.repeatable()))) {
					CatalogueEntry book = assignedBooks.get(slot);
					graphics.item(createBookStack(book), slotBounds.x + 4, slotBounds.y + 4);
					String level = book.level() == 0 ? "" : romanLevel(book.level());
					graphics.text(font, level, slotBounds.x + slotBounds.width - font.width(level) - 1,
							slotBounds.y + slotBounds.height - 9, 0xFFFFFFFF);
				}
			}
		}
		graphics.disableScissor();

		if (draggedBook != null) {
			graphics.item(createBookStack(draggedBook),
					(int) draggedMouseX - 8, (int) draggedMouseY - 8);
		}
	}

	private void renderBookTooltip(GuiGraphicsExtractor graphics, CatalogueEntry book) {
		List<Component> lines;
		if (book.level() > 0) {
			lines = Screen.getTooltipFromItem(minecraft, createBookStack(book));
		} else if (book.repeatable()) {
			lines = List.of(Component.literal(book.name()), Component.literal(book.exchange()),
					Component.literal("The level it's assigned to sets the book's rank."));
		} else {
			lines = List.of(Component.literal(book.name()), Component.literal(book.exchange()),
					Component.literal(book.id().substring(book.id().indexOf('/') + 1)),
					Component.literal("Default rank: " + RANK_NAMES[book.defaultRank() - 1]));
		}
		List<ClientTooltipComponent> tooltip = lines
				.stream()
				.map(component -> ClientTooltipComponent.create(component.getVisualOrderText()))
				.toList();
		graphics.tooltip(font, tooltip, (int) hoveredMouseX, (int) hoveredMouseY,
				DefaultTooltipPositioner.INSTANCE, null, 0);
	}

	private CatalogueEntry getHoveredBook() {
		CatalogueEntry catalogueBook = catalogueBookAt(hoveredMouseX, hoveredMouseY);
		if (catalogueBook != null) {
			return catalogueBook;
		}
		if (!isInsideBoard(hoveredMouseX, hoveredMouseY)) {
			return null;
		}
		for (int rank = 1; rank <= RANK_NAMES.length; rank++) {
			if (!isVisibleOnBoard(chestBounds(rank))) {
				continue;
			}
			List<CatalogueEntry> assignedBooks = booksAtRank(rank);
			for (int slot = 0; slot < assignedBooks.size(); slot++) {
				CatalogueEntry book = assignedBooks.get(slot);
				if (!book.equals(draggedBook) && bookSlotBounds(rank, slot).contains(hoveredMouseX, hoveredMouseY)) {
					return book;
				}
			}
		}
		return null;
	}

	private ItemStack createBookStack(CatalogueEntry bookEntry) {
		if (minecraft.level == null) {
			throw new IllegalStateException("Cannot display enchantment books without a loaded world");
		}
		if (bookEntry.level() == 0) return bookEntry.icon();
		Identifier id = Identifier.parse(bookEntry.id());
		Holder.Reference<Enchantment> enchantment = minecraft.level.registryAccess()
				.lookupOrThrow(Registries.ENCHANTMENT)
				.get(id)
				.orElseThrow(() -> new IllegalStateException("Client is missing enchantment " + id));
		ItemEnchantments.Mutable storedEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		storedEnchantments.set(enchantment, bookEntry.level());
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		book.set(DataComponents.STORED_ENCHANTMENTS, storedEnchantments.toImmutable());
		return book;
	}

	private List<CatalogueEntry> booksAtRank(int rank) {
		if (job != EditorTab.ENCHANTMENTS) return tradeDraft().atRank(books, rank);
		var ranks = assignmentsForScope();
		return books.stream().filter(book -> ranks.containsKey(book.id())
				&& ranks.get(book.id()).getOrDefault(book.level(), 0) == rank).toList();
	}

	private void setBookRank(CatalogueEntry book, int rank) {
		if (book.level() == 0) {
			tradeDraft().assign(book, rank);
			return;
		}
		TreeMap<Integer, Integer> levels = assignmentsForScope().get(book.id());
		if (rank == 0) {
			if (levels == null) {
				return;
			}
			levels.remove(book.level());
			if (levels.isEmpty()) {
				assignmentsForScope().remove(book.id());
			}
		} else {
			assignmentsForScope().computeIfAbsent(book.id(), ignored -> new TreeMap<>()).put(book.level(), rank);
		}
	}

	private int rankAt(double x, double y) {
		if (unassignBounds().contains(x, y)) {
			return 0;
		}
		if (!isInsideBoard(x, y)) {
			return -1;
		}
		for (int rank = 1; rank <= RANK_NAMES.length; rank++) {
			UiBounds chest = chestBounds(rank);
			if (isVisibleOnBoard(chest) && chest.contains(x, y)) {
				return rank;
			}
		}
		return -1;
	}

	private UiBounds bookSlotBounds(int rank, int slotIndex) {
		int column = slotIndex % CHEST_COLUMNS;
		int row = slotIndex / CHEST_COLUMNS;
		int gridWidth = CHEST_COLUMNS * CHEST_SLOT_SIZE + (CHEST_COLUMNS - 1) * CHEST_SLOT_GAP;
		UiBounds chest = chestBounds(rank);
		return new UiBounds(
				chest.x + (chest.width - gridWidth) / 2 + column * (CHEST_SLOT_SIZE + CHEST_SLOT_GAP),
				chest.y + CHEST_HEADER_HEIGHT + row * (CHEST_SLOT_SIZE + CHEST_SLOT_GAP),
				CHEST_SLOT_SIZE,
				CHEST_SLOT_SIZE
		);
	}

	private UiBounds chestBounds(int rank) {
		int top = BOOK_GRID_TOP - bookBoardScroll;
		for (int previousRank = 1; previousRank < rank; previousRank++) {
			top += chestHeight(previousRank) + CHEST_GAP;
		}
		return new UiBounds(
				boardLeft(),
				top,
				234,
				chestHeight(rank)
		);
	}

	private int chestHeight(int rank) {
		int rows = chestRows(booksAtRank(rank).size() + 1);
		return CHEST_HEADER_HEIGHT + rows * CHEST_SLOT_SIZE + (rows - 1) * CHEST_SLOT_GAP
				+ CHEST_PADDING;
	}

	private int chestSlotCount(int rank) {
		return chestRows(booksAtRank(rank).size() + 1) * CHEST_COLUMNS;
	}

	private static int chestRows(int bookCount) {
		return Math.max(1, (bookCount + CHEST_COLUMNS - 1) / CHEST_COLUMNS);
	}

	private int chestStackHeight() {
		int contentHeight = 0;
		for (int rank = 1; rank <= RANK_NAMES.length; rank++) {
			contentHeight += chestHeight(rank);
		}
		contentHeight += (RANK_NAMES.length - 1) * CHEST_GAP;
		return contentHeight;
	}

	private int maxBookBoardScroll() {
		return Math.max(0, chestStackHeight() - (boardBottom() - BOOK_GRID_TOP));
	}

	private int catalogueLeft() {
		return Math.max(6, this.width / 2 - 236);
	}

	private int catalogueWidth() {
		return Math.min(230, boardLeft() - catalogueLeft() - 8);
	}

	private int boardLeft() {
		return Math.min(this.width / 2 + 12, this.width - 240);
	}

	private int boardBottom() {
		return this.height - 64;
	}

	private boolean isInsideBoard(double x, double y) {
		return x >= boardLeft() && x < boardLeft() + 234 && y >= BOOK_GRID_TOP && y < boardBottom();
	}

	private boolean isVisibleOnBoard(UiBounds bounds) {
		return bounds.y < boardBottom() && bounds.y + bounds.height > BOOK_GRID_TOP;
	}

	private static void drawBorder(GuiGraphicsExtractor graphics, UiBounds bounds, int color) {
		graphics.fill(bounds.x, bounds.y, bounds.x + bounds.width, bounds.y + 1, color);
		graphics.fill(bounds.x, bounds.y + bounds.height - 1, bounds.x + bounds.width, bounds.y + bounds.height, color);
		graphics.fill(bounds.x, bounds.y, bounds.x + 1, bounds.y + bounds.height, color);
		graphics.fill(bounds.x + bounds.width - 1, bounds.y, bounds.x + bounds.width, bounds.y + bounds.height, color);
	}

	private static String romanLevel(int level) {
		return switch (level) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			case 6 -> "VI";
			case 7 -> "VII";
			case 8 -> "VIII";
			case 9 -> "IX";
			case 10 -> "X";
			default -> Integer.toString(level);
		};
	}

	private record UiBounds(int x, int y, int width, int height) {
		private boolean contains(double pointX, double pointY) {
			return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
		}
	}

	private static void copyAssignments(
			Map<String, TreeMap<Integer, Integer>> source,
			Map<String, TreeMap<Integer, Integer>> target
	) {
		target.clear();
		source.forEach((id, levels) -> target.put(id, new TreeMap<>(levels)));
	}

	private static int clamp(int value, int minimum, int maximum) {
		return Math.max(minimum, Math.min(value, maximum));
	}
}
