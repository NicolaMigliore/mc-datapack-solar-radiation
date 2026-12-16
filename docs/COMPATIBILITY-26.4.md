# Minecraft 26.4 compatibility

**Solar Radiation 2.0.2** targets **Minecraft Java Edition 26.4**. For Minecraft **26.3**, use the previous **2.0.1** release. Install matching datapack and resource-pack versions.

## Compatibility changes

- Datapack format: **129.0**. Resource-pack format: **104.0**.
- All six radiation post effects now use `minecraft:core/screentriangle`, replacing the removed `screenquad` reference. See the [official 26.4 technical changes](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4).
- Fixed the `Survive the Sun` reward function's obsolete advancement path. The advancement is under `solar_radiation/cure/`; 26.4 rejects the old reference during function compilation.
- Retargeted the validation runner, temporary test pack, client checks, and ZIP names to 26.4. The builder still requires a successful matching pack fingerprint.

Brewing recipes, merchant offers, translations, radiation thresholds, shelter rules, and hazmat recipes retain their existing behavior. The shader reference and advancement fix are the runtime changes in this compatibility pass.

## Automated validation

Validated on **16 December 2026** using the official 26.4 server and client and Temurin Java 25.0.2 on Windows. All **12 scenarios passed**, with no registry/function loading errors; the client accepted all six effects and all three shaders compiled. The shader checker now resolves 26.4's shared GLSL includes using Minecraft's cached include representation. A shared mock-player scoreboard collision was also removed from the potion-consumption test so parallel tests cannot overwrite its readings.

Use a Java 25 JDK, the official bundled 26.4 server JAR, and the 26.4 client JAR plus its matching version JSON and libraries:

```powershell
python scripts/validate.py --server-jar C:/path/26.4-server.jar --client-jar C:/path/.minecraft/versions/26.4/26.4.jar
python scripts/build_test.py --validation C:/path/printed-by-validator/validation.json
```

The runner checks JSON, resources, functions, advancement references, translation keys, and fallbacks. It runs **12 GameTest scenarios** in a fresh temporary world: installation and brewing, drinking/splash use, authentic powder crafting, hazmat equipment, radiation visual state, death cleanup, multiplayer radiation bars, merchant trades, shelter exposure, dimensions, English/Russian items and books, and actual totem-use advancement behavior. The totem test consumes real totems: a clean use must not award the advancement, while a later contaminated use must award it.

Client validation parses all six post effects using Minecraft's own codec and compiles the three referenced shaders to SPIR-V. It checks resources and compilation; it does not display the result. Inspect the printed directory's `output.log`, `report.xml`, and `validation.json` for the actual outcome.

## In-game checks

1. Install `solar-radiation_2.0.2_mc_26.4.zip` in a disposable 26.4 world's `datapacks` folder. Enable `solar-radiation-resourcepack_2.0.2_mc_26.4.zip` on the client. Replace old copies, restart the world/server, and press F3+T. Check for pack-loading or shader errors.
2. While sheltered, set `/scoreboard players set @s sr_rad_levels 80`, then try 10, 30, 60, 90, 120, and 180. The green haze should strengthen, leave the center readable, and disappear when set to zero. Test bright/dark areas, your normal resolution, and Vulkan/OpenGL if your hardware supports both.
3. Check exposed daylight versus three shielding blocks, night-time safety, Nether/End behavior, rising/recovering bar text, death cleanup, and a second player's independent bar.
4. Craft powder and each hazmat piece, complete all brewing steps, drink and splash the cure, and compare freshly crafted/traded/generated item stacks. Check normal and wrapped tooltips, especially hidden powder effects.
5. Switch between English and Russian. Inspect names, lore, advancements, and fresh guidebooks, including page links, layout, and changing language after opening. Unfinished translations should show English.
6. With a totem in hand, survive lethal damage first while clean and then while contaminated. Only the contaminated use should award `Survive the Sun`.
7. Save/reopen the world and repeat `/reload`, cure use, radiation visuals, and advancement checks. Headless checks cannot replace this rendering/persistence check.

Only Solar Radiation is covered by this compatibility pass. Other datapacks, including the separate food-contamination expansion, need their own 26.4 validation.

## Artifacts

The builder creates the two versioned 26.4 ZIPs, `SHA256SUMS.txt`, and `validation.json` under `dist/`. Keep older 26.3 ZIPs separately; a 26.4 build must not overwrite those archives. Building does not commit, tag, push, or publish a release.
