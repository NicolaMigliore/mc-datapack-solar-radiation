# Changelog

## 2.0.2 — 2026-12-16

- Updated pack formats to data 129.0 and resources 104.0.
- Updated all six radiation post effects to the renamed built-in `screentriangle` vertex shader.
- Retargeted server/client validation and test ZIP filenames to Minecraft 26.4.
- Fixed the totem advancement reward's obsolete path and added native clean/contaminated totem-use coverage.
- Updated shader validation for shared GLSL includes and isolated potion-test player state.
- Released Minecraft 26.4 support as 2.0.2; the previous 2.0.1 release remains available for 26.3.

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
