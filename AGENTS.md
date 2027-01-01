# VillagerShops engineering standards

Work as a senior Java and Fabric engineer. Treat the mod as production software that players install into existing worlds. Read [the decision log](docs/DECISIONS.md) and the relevant parts of [the README](README.md) before changing behaviour. Check the implementation against both, and flag conflicts.

## Before editing

- Inspect `git status` and the relevant diff. Preserve unrelated and uncommitted work, including new files. Keep generated files, test worlds, credentials and local configs out of commits.
- Check the Java, Minecraft, Loader and Fabric API versions in the build files. For vanilla behaviour, inspect the matching local game data or code. Distinguish vanilla defaults, operator overrides and mod policy.
- Trace changes across the dedicated server, integrated server, client, saved data and network messages where relevant. Describe the player-visible outcome and compatibility risks.

## Design and implementation

- Use the package root `io.github.flareofghast.villagershops`. Keep shared infrastructure in `common/`, job-specific rules and state in `professions/<job>/`, and client classes under `src/client/java`. Use the existing registration and shop lifecycle described in the README.
- Keep mixins thin. Keep profession definitions stateless and per-villager state isolated. Prefer small, typed domain operations and immutable values. Introduce abstractions when they solve an identified problem.
- Keep the server authoritative for permissions, ranks, prices, inventory and saves. Validate external input before mutation. Protect existing JSON, NBT and payload contracts. Document migrations and test older data.
- Avoid forced chunk loads and unbounded work in ticks or rendering. Preserve offer identity, stock, demand and player payment items during refresh. Avoid early creation of component-dependent item stacks.
- Follow the surrounding Java style. Explain non-obvious reasons and constraints. Remove dead code and template comments. Keep changes focused.

## Review and handoff

- Add a regression test for each reproducible defect when practical. Run `./gradlew build` or `.\gradlew.bat --offline build` with a populated cache. This includes JUnit and `verifyModJar`. Inspect the test report for skipped or missing tests.
- Use [the verification checklist](docs/VERIFICATION.md) for relevant runtime changes. Use isolated test worlds. Avoid `clean` or deleting the build directory to work around Windows locks.
- Review the final diff, including untracked files, and run `git diff --check`. Record consequential decisions, rationale, compatibility and verification in the decision log. Update the README for user-facing changes.
- Report actual checks, failures and gaps. Distinguish a successful compile, automated tests, in-game checks and dedicated multiplayer verification. Leave commits and publishing to an explicit request.
