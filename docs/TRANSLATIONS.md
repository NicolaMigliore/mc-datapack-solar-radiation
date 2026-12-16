# Translation support

The translation framework started in [PR #2](https://github.com/NicolaMigliore/mc-datapack-solar-radiation/pull/2). Its contributor's commits and Russian translations are preserved. English is complete; Russian remains in progress. The framework is included in version 2.0.1 for Minecraft 26.3. Russian wording can be completed in follow-up translation PRs.

## Continuing the Russian translation

After integration, update your fork from upstream `main` and open a follow-up PR for the remaining translations. Edit `solar-radiation-resourcepack/assets/sr/lang/ru_ru.json`, using `en_us.json` as the list of supported keys and the English reference. Some existing Russian entries still contain English prose; those also need translating. The newly added `text.sr.uninstall` entry is currently English-only.

Keep existing keys unchanged. Missing locale entries fall back to English; do not insert empty strings or untranslated key names. Preserve paragraph breaks, brewing ingredients, quantities, and the warning about drinking unstable potions. Book translations need an in-game page-layout check.

Item name keys use `item.sr.<item>.name`; shared hazmat lore uses `item.sr.hazmat.lore.1` and `.2`. Crafting, brewing, loot, and trading must produce the same item components. Adding different aliases for each source prevents identical items from stacking.

If English text changes, update its `fallback` everywhere the key is used in the datapack. The validator checks that each reference exists, English fallbacks match, language values are strings, and JSON keys are unique. Translated text is presentation only: retain all custom data and brewing signatures.

## Validation and local test ZIPs

```powershell
python scripts/validate.py --server-jar C:/path/server.jar --client-jar C:/path/.minecraft/versions/26.4/26.4.jar
python scripts/build_test.py --validation C:/path/printed-by-validator/validation.json
```

Requires a Java 25 JDK and the official bundled 26.4 server. The installed client argument additionally checks post-effect codecs and shader compilation. Validation runs in a new temporary world and reports 12 scenarios, including English fallback, actual item names, crafted/loot powder equality, English/Russian component rendering, and book translation after native server page resolution. Existing tests cover armor, merchant item equality, brewing, radiation, multiplayer, dimensions, death cleanup, and clean/contaminated totem use.

The builder checks the validated pack fingerprint and rebuilds both versioned ZIPs under `dist/`, with checksums and validation metadata. It keeps the current version and does not publish or replace GitHub release assets. Update both client and server packs together.

## In-game checks

1. Enable the updated resource pack, run `/reload`, and press F3+T. Check item names, lore, radiation-bar states, advancements, and install/reload messages in English.
2. Switch the client to Russian. Obtain armor, powder, and both potions, and check localized names. Unfinished translations should show readable English.
3. Generate fresh books with `/loot give @s loot sr:books/intro_book` and `/loot give @s loot sr:books/decont_for_dummies`. Open them, use the contents links, and check page clipping. Change language and reopen the same books to verify translation persists after opening.
4. Compare freshly crafted, traded, and generated powder: they should stack. Check all brewing steps and genuine hazmat protection. A world restart is needed to refresh trade registries.

Old items retain their original literal names and lore, so they may not stack with newly translated copies. Their identity and brewing signatures remain valid. Existing books do not acquire the new content automatically; obtain fresh copies.

Headless tests cannot confirm the rendered fonts, page layout, or screen appearance. The Russian wording still needs its contributor's review.
