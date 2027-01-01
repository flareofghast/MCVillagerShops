# VillagerShops decision log

These are the current decisions for the 0.1 alpha line. When a decision changes, add a dated entry identifying the previous decision, the reason, compatibility impact and verification. Preserve history when superseding an entry.

## 2027-01-01 · Alpha 5 release verification

Alpha 5 targets Minecraft 26.4.1, Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1 and Java 25. A full offline rebuild passed 49 tests with none skipped and both packaging checks. Verified the version, GPL license and client-only manifest entries. In an isolated dedicated development server, configuration validation passed and an administrator function added Power IV to an Expert librarian and confirmed the saved field. The integrated checks below used a separate development world. No multiplayer client joined the dedicated server.

## 2027-01-01 · Operator-added librarian books

Register addVillagerTrade under the existing admin-only villagershops command. Use the Minecraft 26.4.1 serializable IntegerArgument used by enchant. Store explicit enchantment and level IDs separately in the optional villagershops_added_books list. A missing list means no additions. This keeps random rolls and learned order intact. Apply normal eligibility and pricing on refresh, promote matching shelf offers to personal rows and reconcile open menus on the next tick. No payload changes. An isolated integrated server verified Power IV, denied permissions, level and rank checks, duplicate rejection, entity save/load and promotion of a used chiseled offer to a personal trade.

## 2027-01-01 · Natural books take precedence

Supersede the previous overlap rule. Draw earned books independently of both shelf types. Once the shared catalogue is complete, omit exact personal matches for this reader only. Preserve the natural row, stock and demand without substituting another title. Existing chiseled duplicate price discounts still apply. Old replacement rows can disappear on refresh. Saved learned order, shelf locks and network formats are unchanged. An isolated integrated-server check covered both acquisition orders, retained uses, another reader and removal of the chiseled copy.

## 2027-01-01 · Natural trades before shelf titles

Keeping surviving rows in place left promoted trades below shelf offers. Group ordinary trades and personal books before the shared catalogue. Use the original book as the ordering key for both previews and unlocked trades so rank and offer history cannot split the shelf order. Reuse offer objects and remap the selection on promotion. No save or network format changes. An isolated integrated-server check compared ordered titles through three shelf placements, four promotions and a reversed offer list.

## 2027-01-01 · Expanding a locked library

Previously an untraded reader could give a new shelf a provisional roll until a traded librarian opened. Resolve the whole scan first. New shelves inherit the first locked seed in absolute scan order, regardless of who opens first. Preserve each existing lock and the chunk format. An isolated integrated-server test reproduced the second-shelf mismatch before the fix. Both opening orders and a new reader matched after the fix, with one, two and four titles as shelves were added.

## 2027-01-01 · Shared shelf titles and Novice rolls

This supersedes per-librarian ordinary shelf selection and the unlocked-ranks-only shelf pool. Give each job a provisional draw (villagershops_shelf_seed). On the first XP trade, or when an already locked shop sees new shelves, store the first seed per block position in the owning chunk (villagershops:shelf_seeds). Locks survive the original librarian leaving. Only loaded shelves in lectern range participate. This avoids tracking unloaded villagers. Draw from all assigned tradeable ranks and reuse locked previews. Existing shelf titles may change once. Preserve learned order, per-villager prices and stock, existing save keys and payloads. Minecraft 26.4.1 clears offers on profession change. Discard the session then and randomize the first earned Novice draw separately.

An isolated 26.4.1 integrated server produced eight different provisional selections. After a trade, 32 Novice and Master readers at two lecterns saw the same 13 titles. A restart retained the locks. All 46 tests and both archive checks passed.

## 2027-01-01 · Book roll choices

Present the five standard librarian templates as one catalogue entry because the destination rank determines the book. Keep original IDs and copies in the chests and prefer the destination template when adding a roll. Custom templates stay separate. Counts show choices in the pool. Minecraft 26.4.1 librarian trade sets specify 2, 2, 2, 2 and 3 new offers respectively. The editor leaves these limits under server data control. No migration or change to learned offers is required. Alpha 4 passed all 42 tests and both archive checks.

## 2027-01-01 · Validate release archives

Alpha 2 contained an orphaned EnchantmentsEditorScreen$UiBounds class after the editor rename. JDK 25 rejected it with `jar --validate`. CurseForge reported an archive verification failure without identifying the cause. Run the JDK check as part of verifyModJar. Alpha 3 removes the stale output without changing gameplay or saved data. Standard and isolated builds passed all 42 tests and both packaging checks. Use the standard build for distribution because its manifest includes Loom's client-only entry list.

## 2027-01-01 · Mod licensing

Use GPL-3.0-only for Villager Shops and its original artwork so distributed modifications stay open. Check the Fabric license identifier and bundled license text in the built JAR.

## 2027-01-01 · Mod icon

The build pads the root `villager-shops-icon.png` export to a transparent square so mod lists preserve its proportions. Fabric now references `assets/villagershops/icon.png` in place of the template icon. This affects packaging only. The offline build passed and the JAR contains the declared icon.

## 2027-01-01 · Square icon export

The new 512 × 512 PNG makes padding unnecessary. Gradle now copies the export unchanged to the same Fabric resource path. Verify the packaged icon against the root PNG byte for byte.

## 2026-12-30 · Shared platform and profession boundaries

One Fabric JAR serves both client and server. The Gradle version combines `mod_version` and `minecraft_version`. Fabric entrypoints and mixins must resolve in the packaged JAR. Client rendering and screens live in the client source set so the server does not load GUI classes.

`Professions` lists the 13 trading jobs. Each job owns its workstation and stateless `ProfessionRules` subclass. The registry drives tab order and combines watched blocks for fast lookups. `ShopSession` handles the current profession and live menu reconciliation. A job that needs mutable state creates a per-villager `VillagerShop`. Replacing a profession invalidates its old session. Standard jobs use the shared stateless implementation.

This keeps profession-specific mechanics out of vanilla hooks. Changes to registry paths must also update Fabric metadata. The build checks those paths, while a game launch checks injection targets and initialization order.

## 2026-12-30 · Authority and persistence

Server operators control shared settings and optional world overrides. The server checks permissions on commands and editor messages, validates the request and compares revisions before writing. Config files use schema 1 and the existing `villagershops/enchantments.json` locations. The editor saves one scope at a time. Validation is read-only. Reload publishes both scopes together after both pass. Keep last-known-good backups and preserve invalid originals for recovery.

Keep stored profession/trade identifiers and numbered copies stable across Java package changes. A disabled original roll has rank zero. Removing an extra copy deletes its override. A normal trade returns to its default rank. Changes to trade pools affect future rolls. Existing villagers retain earned slots.

## 2026-12-30 · Librarian rolls and libraries

The lectern controls **when slots can be earned**. The enchanted-book tab controls **which enchantments qualify**. Standard Minecraft 26.4.1 has one possible book entry at each of the first four ranks. VillagerShops adds an independently configurable Master entry using the Expert template. Extra copies participate in vanilla pool selection. The former guaranteed `baseTrades` bonus is retired.

Each successful roll records the actual villager rank, including moved rolls. Exact ranks reserve distinct books before legacy slots choose from all unlocked ranks. An empty tier leaves its slot unused. Old records with no known rank retain the legacy behaviour. Stable selection and persisted ordering prevent rerolls when reopening the menu.

Normal rolls and ordinary shelves respect the live tradeable tag. Ordinary shelves add capacity across unlocked ranks. Chiseled shelves supply exact books, including otherwise unavailable enchantments, subject to the highest assigned rank on the book. Unassigned levels stay unavailable. A higher-rank book gets a locked preview. Shelves are shared, and only loaded blocks around the lectern count. Badges describe the server's selection. Payment items must be returned if the selected offer disappears.

## 2026-12-30 · Prices, rank defaults and XP

Vanilla default ranks use mean base emerald cost including double pricing and the cap. Non-Minecraft enchantments start at Novice. Preserve explicit operator edits, cleared levels and unavailable modded IDs. The README records the thresholds and bounds.

Prices are deterministic per villager and book. Identical copies discount the cost without adding stock. Apply the configured floor after demand and discounts. Villager XP follows the highest required rank on the book, with rewards of 1, 5, 10, 15 and 30. Master follows vanilla librarian candle trades. Player XP stays under vanilla control.

## 2026-12-30 · Regression checks

Use JUnit for deterministic rules and malformed input. Keep JUnit on the test classpath. Gradle `check` also inspects the built JAR for resource and class references that Java compilation cannot validate. The existing CI build invokes both checks. Use the runtime checklist for Minecraft-specific behaviour.
