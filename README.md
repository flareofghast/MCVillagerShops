# Villager Shops

<img src="villager-shops-icon.png" width="128" alt="Villager Shops icon">

## Requirements

| Component | Required version |
| --- | --- |
| Minecraft Java Edition | 26.4.1 or a later 26.4.x patch. Tested on 26.4.1. |
| Java runtime | 25 or newer |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | Required separately. Use a release compatible with your Minecraft version. Tested with `0.170.1+26.4.1`. |

## Installation

Install Fabric Loader, then put `villagershops-0.1.0-alpha.5+mc26.4.1.jar` and the Fabric API JAR in the instance’s `mods` folder. Skip the `-sources.jar`.

- **Single-player** — Install both mods in your Minecraft instance. Enable commands to use the editor.
- **Multiplayer** — Install both mods on the server for trade rules and on each client that needs trade search, shelf icons or the editor. The server controls ranks and library settings. Operators need the client mod to open `/villagershops`. Players can search trades without operator permissions.

## Developer setup

Read the [engineering standards](AGENTS.md), [design decisions](docs/DECISIONS.md) and [verification checklist](docs/VERIFICATION.md). The Gradle `build` task runs the regression suite and checks the packaged mod metadata.

Set `mod_version` and `minecraft_version` independently in `gradle.properties`. Gradle appends `+mc` and the Minecraft version to the mod version in the JAR filename and Fabric metadata.

For setup instructions, please see the [Fabric Documentation page](https://docs.fabricmc.net/develop/getting-started/creating-a-project#setting-up) related to the IDE that you are using.

### Adding profession behaviour

The Java packages under `io.github.flareofghast.villagershops` mirror the source folders. Keep shared trade pools, configuration, session handling and Minecraft hooks in `common/`. Each of the 13 trading professions has its own `professions/<job>/` folder. The `Professions` registry supplies workstation icons and editor tab order.

For a profession such as the farmer, start with `professions/farmer/FarmerRules.java`. Keep shared rules stateless. Override `extraTrades()` for additional trade templates or `watchedBlocks()` for blocks that can affect open trades. If the job needs per-villager state, implement `VillagerShop` in the same package and return a new instance from `createShop()`. See `LibrarianRules` and `LibrarianShop` for an example. Put any job-specific screens in the corresponding `src/client/java` package so dedicated servers can load the shared classes.

## Searching trades

Librarians list ordinary trades first, followed by personal enchanted books, then chiseled shelf titles and ordinary bookshelf titles. Librarians sharing a locked library show their remaining shelf titles in the same sequence. Higher-rank previews keep their place when they unlock.

A bookshelf badge marks an ordinary shelf title. A chiseled bookshelf badge marks a curated title. Locked previews use the matching shelf badge. Personal books have no badge. If a librarian knows or later learns an exact shelf title, it appears once as a personal trade. Neither ordinary nor chiseled shelves add a replacement for that match. Other librarians still see the shelf title unless they also know it. The server sends these badges to modded clients in both single-player and multiplayer.

Click **Search trades** above a merchant's offers to filter by item name, ID, or enchantment. Both `Protection IV` and `Protection 4` match Protection IV, Blast Protection IV, Fire Protection IV and Projectile Protection IV. The filter stays active as offers change. Right-click the field to clear it.

## Profession tabs

Run `/villagershops` as an operator. Hover over a workstation to see its profession, then click to switch tabs. Edits stay in memory as you switch tabs. **Save** writes all professions in the selected scope.

All 13 workstations show trades from the server's trade pools. Drag a trade to a rank to move it, or onto the red **X** to restore its original rank. Search by trade name or ID. Minecraft still chooses offers from each pool and applies the trade's original prices and conditions. Moving a trade does not guarantee it will appear. Keep enough eligible trades in each rank for villagers to level up.

The lectern tab lists librarian trades. The enchanted-book tab beside it opens **Enchantment Ranks**. Moving an individual enchantment changes which books can fill a book slot. **Default Ranks** resets only individual enchantment ranks.

The chest count shows how many **choices** Minecraft can draw from. In standard Minecraft 26.4.1 a librarian gets up to **two new offers per rank** from Novice through Expert and **three at Master**. Data packs can change those limits. Extra book rolls increase the chance of getting books within that limit. Bookshelves can provide additional offers separately.

Minecraft includes one possible book roll at each rank through Expert. Villager Shops adds one at Master. Drag **Buy Enchanted Book** from the lectern catalogue into any rank and click **Save**. The destination chest sets the book rank. For example, adding a second roll to Novice gives the librarian two chances in the Novice pool, both for Novice books. Drag an existing roll between chests to move it or onto **X** to remove it. Changes apply to future rolls.

Trade labels use the player's perspective. **Sell Compass** shows the compass you give for emeralds. A map purchase shows the map you receive. Hover to see the payment items, including any required compass. Searching for a payment item also finds these trades.

The optional `tradeRanks` field in the existing `enchantments.json` stores profession and trade IDs with their new ranks. A book roll set to rank 0 is disabled. A numbered suffix such as `#1` identifies an extra copy of a roll and takes a rank from 1 to 5. Existing enchantment assignments still work.

## Enchantment editor

Run `/villagershops` as an operator and select the enchanted-book tab to open **Enchantment Ranks**. Search the book list by enchantment name, ID, or level, then drag a book into the Novice, Apprentice, Journeyman, Expert, or Master chest. Hover over a book to see its enchantment and level. Drag a book onto the red **X** above the chests to remove its rank. Save either the shared settings or a per-world override; clearing the world override returns that world to the shared settings.

The shared config is stored at `config/villagershops/enchantments.json`. A world override is stored in that world's `villagershops/enchantments.json`. Neither file is created until settings are saved. Default vanilla ranks use the average base emerald cost across all possible rolls, including double pricing and the 64-emerald cap. Novice starts below 16, Apprentice at 16, Journeyman at 24, Expert at 32 and Master at 40. Mending I averages 24 (Journeyman) and Protection IV averages 36 (Expert). Individual rolls, demand and discounts do not change ranks.

New enchantments outside the `minecraft` namespace start at Novice for every level, including when added to an existing configuration. Operators can rerank or clear individual levels in `/villagershops`. Saved configurations keep their assignments, including unassigned levels. When editing JSON, use an empty object (`{}`) for a modded enchantment to leave all its levels unassigned. To replace the enchantment ranks in the selected scope, click **Default Ranks** on the enchanted-book tab, then **Save**. Library settings and other professions are unchanged. Saving an empty assignment list restores vanilla librarian trades.

## Adding a personal book trade

Operators can use `/villagershops addVillagerTrade <villager> <enchantment> <level>` to give one adult librarian an extra personal book. For example, stand beside an Expert or Master librarian and run

```mcfunction
/villagershops addVillagerTrade @n[type=minecraft:villager,distance=..5] minecraft:power 4
```

The selector targets the nearest villager within five blocks. The command checks the server's tradeable tag, level bounds and configured rank. It rejects books the librarian already knows. A matching shelf offer becomes personal and keeps its stock. The command uses normal prices and XP and leaves random rolls and other villagers alone.

The addition persists through saves and promotions. It disappears while the book is ineligible. Adding a trade does not lock the profession. An untraded Novice loses the addition on losing the job.

## Editing JSON during play

Operators can run these commands in chat. In the server console, omit the leading slash.

| Command | Effect |
| --- | --- |
| `/villagershops validate` | Check both files without changing active settings or backups. |
| `/villagershops reload` | Check both files and apply them together. If either fails, both active configurations and backups stay unchanged. |

After editing a file, validate it, fix any reported errors and reload. Use the mod command even if you already ran Minecraft's `/reload`. A world override takes precedence over the shared file. Open librarian trade windows refresh automatically for enchantment and library changes. Trade pool changes for all professions affect future offer generation and preserve existing rolls.

The editor rejects saves from an outdated draft or when the target file has changed on disk. Reopen the editor after a successful reload. If validation fails, correct the file before reloading.

### Startup recovery

The mod keeps an `enchantments.json.bak` beside each valid configuration after startup, reload and editor saves. On startup, an invalid file is left untouched. The server logs the failure and tries that file's backup. If the backup is also missing or invalid, the shared configuration falls back to defaults and the world configuration falls back to shared settings. Fix the original file or copy the good backup over it, then run `/villagershops reload`.

A missing file intentionally selects defaults or shared settings, even if an older backup exists. Unknown settings, unregistered `minecraft` enchantments, unknown trade IDs and fractional ranks fail validation. Saved ranks for unavailable modded enchantments are preserved and ignored until those enchantments return. Legacy zero values for radius, duplicate limits and discounts load as 1 with a log warning.

## Librarian libraries

Open the enchanted-book tab, select the shared or world scope and click **Library Settings**. Click **Apply** to return to the editor, then **Save** to persist the changes. Older configurations use the defaults below.

Before the first trade, breaking the lectern and waiting for a Novice to lose the librarian job lets Minecraft roll new offers when they reclaim it. Their regular enchanted book can change, repeat or be absent. Unclaimed ordinary shelves can reroll too. Reopening the menu alone does not reroll them. The first trade that earns librarian XP locks the current ordinary shelf draws for everyone. New ordinary shelves inherit the lock as soon as any librarian sees them alongside a locked shelf, even if that librarian has never traded. A traded librarian can also lock shelves in a new library. Chiseled shelves still supply their contents. Once you trade, replacing the lectern does not reroll learned offers.

When you open a librarian's trade screen, the server checks loaded blocks within a sphere around their assigned lectern. Multiple librarians can share shelves. Walls do not block detection. Without a valid lectern, librarians keep their learned trades but receive no shelf bonuses. The open trading window updates on promotion and when shelves or their contents change. If a selected offer disappears, its payment items return to the player.

Librarians randomly learn only enchantments in the `#minecraft:tradeable` enchantment tag, at assigned levels their rank permits. This also applies to modded enchantments. Each successful book roll earns a permanent slot for the villager rank at which it was rolled, even without shelves. A roll moved to Expert draws only from Expert assignments. The configured rank determines eligibility, so a level I enchantment assigned to Expert can still appear. If that rank has no eligible distinct book, the slot stays empty until one becomes available. Older saved rolls without a recorded rank keep their previous all-unlocked-ranks behaviour. The old `library.baseTrades` guarantee no longer applies. Older files remain readable and the next editor save drops that field. Books provided only by that guarantee can disappear. Removing every roll prevents new permanent slots while leaving already rolled slots and shelf bonuses intact. Reopening, trading and promotion preserve learned books while they remain eligible. Regular shelves draw from all assigned tradeable ranks. Once locked, the same set of loaded shelves gives all librarians in range the same shelf titles. Higher-rank titles appear locked until promotion. Personal rolls, prices, demand and stock remain individual. Locked draws stay at the shelf positions, even if the original librarian leaves or the server restarts. Replacing a shelf in the same spot restores its draw. Different shelf layouts, eligible books or settings can change the selection. Existing worlds may see new shelf titles the first time they open the updated shop.

Chiseled shelves provide extra offers for exact enchanted books, including multi-enchantment books and enchantments outside the tradeable tag. A shelf-only offer disappears when the last matching book leaves the library. If a shelf book requires a higher rank, the trade shows a crossed-out arrow. Hover over the book to see the highest rank required by its enchantments. The offer unlocks when the librarian reaches that rank. Unassigned levels are excluded for now. The original stays on the shelf. When an ordinary shelf and a chiseled shelf would supply the same title, the ordinary shelf can draw another title. This shared selection happens before each librarian skips personal matches.

Each enchanted book purchase gives the librarian XP based on the book's assigned rank. Novice gives 1, Apprentice 5, Journeyman 10, Expert 15 and Master 30. This applies to learned and shelf trades alike. A book with multiple enchantments uses the highest required rank. The Master reward matches vanilla Master librarian candle trades. Player XP is unchanged.

Each librarian rolls a stable base price using Minecraft's enchanted-book formula. At enchantment level L, the range is 2 + 3L through 6 + 13L emeralds, independent of villager rank. For curated books with multiple enchantments, the mod adds their rolls. If any enchantment has the `minecraft:double_trade_price` tag, the whole price doubles once. The base price caps at 64 emeralds.

Identical copies lower the emerald price without adding stock. The first copy unlocks the trade. With defaults, the next five each subtract 1–3 emeralds. Removing and replacing books preserves the rolls and used stock. The trading window crosses out the original emerald price and shows the final cost beside it when the two differ. The final price cannot fall below `minimumCost`, even with duplicate books, reputation discounts and Hero of the Village combined. All library settings require positive whole numbers. Set both shelf values to the same number for a fixed amount.

In Library Settings, **Min new enchantments per shelf** and **Max new enchantments per shelf** control how many additional enchanted books each regular bookshelf can unlock.

| Setting in `library` | Default | Allowed |
| --- | ---: | --- |
| `radius` | 20 | 1–64 blocks |
| `minPerShelf`, `maxPerShelf` | 1, 2 | 1–9999 |
| `minDiscount`, `maxDiscount` | 1, 3 | 1–64 emeralds |
| `duplicateLimit` | 5 | 1–9999 extra copies |
| `minimumCost` | 1 | 1–64 emeralds |

## License

Villager Shops, including its original artwork, is licensed under the [GNU General Public License version 3 only](LICENSE) (`GPL-3.0-only`).

If you distribute a modified version, keep it under GPLv3 and mark your changes. When offering a JAR for download, provide access to its corresponding source code alongside it.

Third-party components retain their own licenses.
