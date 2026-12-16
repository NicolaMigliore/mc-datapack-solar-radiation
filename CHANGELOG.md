# Changelog

## 2.0.1 — 2026-12-16

- Added client-language translations for item names and lore, advancements, guidebook pages, radiation bars, and pack messages.
- Integrated the Russian translation work from @xai43 in PR #2. Russian remains in progress; missing entries fall back to English.
- Completed English translation keys and added English fallbacks to keep messages readable without custom language resources.
- Standardized crafted, brewed, traded, and generated item components, and corrected the helmet and splash-potion labels.
- Added translation validation, native English/Russian item and book checks, contributor notes, and reproducible ZIP builds.

Targets Minecraft Java Edition 26.3. Update both the datapack and resource pack. Existing item identities and brewing signatures remain valid; old literal-name stacks may not merge with new translated stacks. Obtain fresh guidebooks to receive the new text.

## 2.0.0

- Updated Solar Radiation for Minecraft Java Edition 26.3.
- Replaced cauldron kits with native brewing and added powder and cure merchant trades.
- Reworked hazmat recipes, removed the four-player radiation-bar limit, and added progressive radiation visuals.
- Fixed shelter checks, dimension-specific solar exposure, and death cleanup.
