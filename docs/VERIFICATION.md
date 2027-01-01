# Verification checklist

## Repeatable build

Use JDK 25 and the repository wrapper. Run `./gradlew build` on Unix or `.\gradlew.bat build` in PowerShell. Add `--offline` if the cache already contains all dependencies. Run `test` for the fast suite and `verifyModJar` for packaging. Inspect `build/reports/tests/test/index.html`. A test task reporting `NO-SOURCE` means no tests ran.

The JAR check validates the mod version, icon, main and client entrypoints and listed mixin classes. It cannot verify that Minecraft still has matching injection targets. Check both environments when upgrading Minecraft or moving classes between packages.

## Runtime checks by change

Use a disposable instance and a new world. Keep test client and dedicated server directories separate from each other and from local player data. Use the same built JAR and compatible Fabric API on both sides. Record the versions, scenario and result. Never test recovery by corrupting a real server's files.

| Area | Exercise | Expected result |
| --- | --- | --- |
| Startup | Launch single-player and a dedicated server. Join with a modded client. | Both load the mod without mixin errors or early component access. No client classes load on the dedicated server. |
| Permissions | Open the editor as an operator and as a regular player. | Only the operator can edit. Both can use trade search. |
| Personal book command | Try `addVillagerTrade` with and without operator permission. Give Power IV to an Expert, repeat, then save and reload. Try a matching shelf offer with an open menu. | Invalid targets and levels fail. One personal row persists with its previous uses. Other readers and existing rolls remain unchanged. |
| Editor | Switch all 14 tabs, search, page, drag, reset, resize and return to unsaved edits. | Panels stay aligned and edits survive tab changes. Check the first and last row on each page. |
| Trade pools | Move a farmer trade from Novice to Expert. Add, move and remove a Master roll. Save and reload. | Fresh pools respect overrides. Previously earned slots persist. Changing profession drops the old job's session. |
| Promotions | Restrict each rank to one eligible book. Promote with the menu open and reopen after save/load. | Successful rolls match their earned ranks. No duplicate or lower-tier fallback. Existing uses, XP and demand survive. |
| Matching books | Add an exact copy of a learned book to a chiseled shelf. Also test a librarian learning a shelf title on promotion. | Each match appears once as a natural trade without a badge or extra title. Uses persist and other librarians retain their shelf offer. |
| Trade order | Compare two readers of a shared library. Promote one while a shelf trade is selected and reopen both. | Natural trades precede shelf rows. The same shelf titles appear in the same sequence including previews. The selected title and payment survive promotion. |
| Expanding libraries | Share one shelf between two fresh librarians. Trade with one. Add a second shelf and open the untraded librarian first. Add a third and reverse the order. | Both see identical shelf titles after each addition. A new reader inherits them too. |
| Shared shelves | Give a traded Master and a fresh Novice different lecterns in range of the same shelves. Compare badges before and after promotion and reload. | Both see the same shelf titles. Higher ranks stay locked for the Novice. Stock remains independent. |
| Lectern resets | Open an untraded Novice with shelves. Break the lectern, wait for unemployment, save and reload, then replace it. Repeat after trading. | Before trading, normal rolls and unclaimed shelf draws can change. Trading locks the profession and shelf draws. |
| Libraries | Add and remove ordinary and chiseled shelves with the menu open, then test duplicates, locked books and a second librarian. | Badges, prices, availability and selection update. Removed offers return payment. Restocking cannot unlock a preview. |
| Recovery | Change a draft on disk, validate an invalid world override, try reload, then correct it and restart. | Stale saves fail. Failed validation leaves active scopes and backups unchanged. Valid reload succeeds. Check missing modded IDs and cleared levels. |

## Review record · 2026-12-30

The package refactor and review covered registration, mixins, trade selection, persistence, input handling and the editor. The review found unchecked editor fields and lossy revision conversion. Requests now require a valid envelope and an exact nonnegative integer revision before dispatch. The test suite covers these cases, library setting boundaries, slot selection, default rank pricing and XP.

An isolated integrated-server exercise covered profession switching, a farmer override, all 14 tabs, roll editing and librarian save/load. This was a development harness outside the source tree. Dedicated multiplayer, simultaneous operator edits and full recovery scenarios still need live verification. The library scan can visit many loaded blocks at the maximum radius. Profile it with multiple active traders before increasing the radius or refresh frequency.
