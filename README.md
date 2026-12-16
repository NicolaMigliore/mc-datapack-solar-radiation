# mc-datapack-solar-radiation
Solar Radiation Datapack. Add a layer of challenge to minecraft survival, by making the sun dangerous for the player.

**Version 2.0.0** for **Minecraft Java Edition 26.3**. Use version 2.0.0 of both the datapack and companion resource pack.

Development now includes translation support from PR #2, with complete English keys and Russian translations in progress. Missing translations fall back to English. See [translation contribution notes and in-game checks](docs/TRANSLATIONS.md). The published 2.0.0 release assets remain unchanged; local test ZIPs are rebuilt with the same version during development.

![Solar Radiation Title](/assets/sr-title.png)

## Intro
**Welcome to Solar Radiation!**

You find yourself in a post apocalyptic world. The planet has moved closer to the sun, the earth's atmosphere has thinned and with it, the protection it provided.

Solar radiation is poisonous and can lead to death, so to survive in this new world you will have to avoid the sun as much as possible. Live under ground or in shelters and only venture out at night.

## Data pack goal
This data pack adds new radiation mechanics designed to encourage players to venture out at night and make preparations before braving the sunlight.

Build a secure bunker, a grand underground city or revert to a cave dwelling lifestyle. 
As always, how you chose to play is up to you, now you simply have a new threat to take into consideration!


## Features
### Radiation mechanic
The sun is toxic, if you stay under the sun for too long you will gain radiation poisoning which will bring you several side effects.

New sunlight exposure and sunlight-related hazmat wear occur **only in the Overworld**. The Nether and End do not cause solar radiation, even during Overworld daytime. Existing contamination travels with the player: its symptoms, radiation bar, screen haze, and normal recovery continue in other dimensions.

Shelter still requires three shielding blocks above the player. Ordinary air, cave air, and void air provide no shielding; leaves and ordinary glass remain transparent to radiation, while tinted glass counts as cover. The scan stops before Y=320, the vanilla Overworld's exclusive build ceiling in 26.3 (highest block Y=319).

Death clears radiation levels, radiation symptoms, exposure state, the radiation bar, and the screen haze. Dead players do not accumulate radiation while on the death screen. Respawning starts clean; sunlight can cause fresh exposure afterward.

![Radiation level indicator](/assets/screenshots/05-radbar.png)

Each player sees only their own radiation bar. It appears when radiation is above zero, survives reconnects with the correct value, and hides after death or recovery. New players joining do not reset anyone else's radiation. Reloading preserves existing values; uninstalling removes this pack's bars, including offline players' bars, while preserving unrelated bossbars.

The green bar's label updates once per second: **↑ Rising** when radiation increases and **↓ Recovering** when it decreases. When the level stays unchanged, only the radiation title appears. Radiation held at the maximum is still dangerous; full recovery hides the bar.

### Radiation visuals
The companion resource pack adds a pronounced haze and broad green vignette around the edges of the screen. The center stays mostly clear. The effect begins at 10 radiation and strengthens at the existing thresholds of 30, 60, 90, 120, and 180. It weakens as radiation falls and disappears below 10; decontamination and milk update it immediately. Other packs' post effects are preserved.

Update both the datapack and resource pack, then run `/reload` and press **F3+T** to refresh client resources. For a quick preview while sheltered, run `/scoreboard players set @s sr_rad_levels 80`. Set it back to zero to remove the haze on the next update. To remove the visuals immediately, use `/function sr:scripts/radiation/clear_visuals`; the normal loop reapplies them if radiation remains high.

### Radiation spread
If you get radiation poisoning, not only will your health suffer, but you may risk spreading the sickness to nearby mobs. Always be aware of your radiation level and develop a protocol to avoid incidents.

![Mob contamination](/assets/screenshots/06-mob-contamination.png)

### Hazmat suits
Need to go outside? The you may want to dress for the occasion. You can craft hazmat suits that will keep you safe. However, nothing lasts for ever so you may need to keep an eye on your equipment durability.

Only hazmat pieces count toward protection and the "Suit up!" advancement; ordinary chainmail and renamed substitutes do not. Protection requires all four pieces to be worn. Renaming or enchanting genuine hazmat armor preserves its identity. Crafting and `/function sr:scripts/debug/give_full_hazmat` provide the same equipment.

Craft each piece using the patterns below. **L** = leather, **I** = either an iron ingot or a copper ingot, **G** = glass, and **S** = either a honey bottle or a slime ball. Each honey bottle returns an empty glass bottle. You can mix metals and sealants within a recipe.

```text
Helmet   Chestplate   Leggings   Boots
LLL      L L          LIL        L L
LGL      LSL          L L        S S
SSS      LIL          S S
```

A full suit costs **17 leather, 2 iron or copper ingots, 1 glass, and 8 sealants**. Slime provides an alternative to beekeeping; no custom intermediate material is needed.

### Decontamination potions
Craft **Decontamination Powder** by combining **one raw copper and one spider eye** in any crafting grid. This shapeless recipe makes one powder, enough for a brewing batch of up to three bottles. The companion resource pack gives it the original powder texture.

Use a normal brewing stand, fueled with blaze powder, to prepare a radiation cure:

| Step | Input | Ingredient | Result |
|---|---|---|---|
| 1 | Water Bottle | Fermented Spider Eye | Potion of Weakness |
| 2 | Potion of Weakness | Decontamination Powder | Unstable Decontamination Potion |
| 3 | Unstable Decontamination Potion | Bone Meal | Potion of Decontamination |
| 4 (optional) | Potion of Decontamination | Gunpowder | Splash Potion of Decontamination |

Brew up to three bottles at a time. Drinking the orange intermediate adds **30 radiation per bottle**, capped at 180, and causes five seconds of nausea. Stabilize it with bone meal before drinking. Drink the finished green potion to treat yourself, or use its splash version to treat players and mobs. The cure clears current contamination; existing symptoms take time to fade, and sunlight can contaminate you again.

Custom cauldron kits remain retired; use a normal brewing stand. Craft fresh powder: powder from older cauldron-based releases lacks the brewing signature and will not work. Previously brewed Unstable Copper Solutions can still be stabilized with bone meal and retain their radiation effect when drunk. Remove the experimental reagent test addon from the world before using this version; its demonstration recipe bypasses the intended brewing steps. Newly generated copies of *Decontamination for Dummies* explain the new brewing process; get a fresh guide with `/loot give @s loot sr:books/decont_for_dummies`.

### Villager trades
Novice clerics can sell one Decontamination Powder for **10 emeralds**. Wandering traders can sell one powder for **15 emeralds** or one drinkable Potion of Decontamination for **20 emeralds**.

These offers join the existing trade pools, so they are not guaranteed on every merchant. They are available across all villager biome variants. Clerics stock 12 powder purchases per restock; wandering traders stock six powder purchases and three potion purchases when those offers appear. Prices shown are base prices and follow normal trading adjustments. Existing generated offers are kept: find a new merchant or reroll an untraded novice cleric to try the expanded pool.

After installing or changing trade definitions, **exit and reopen the world**, or restart the server. `/reload` alone does not reload the trade registries. With this pack and vanilla trade pools, a fresh novice cleric chooses two of three offers, giving a **2/3 chance** of selling powder.

For an in-game test with cheats enabled, summon fresh clerics with the command below. Repeat for independent rolls; these test villagers have their AI disabled so they keep their profession without a brewing stand.

```mcfunction
/summon minecraft:villager ~ ~ ~ {NoAI:1b,PersistenceRequired:1b,VillagerData:{type:"minecraft:plains",profession:"minecraft:cleric",level:1}}
```

### Advancements
Custom advancements will guide players through the new mechanics as well as offer some end goals.

![Custom advancements](/assets/screenshots/04-custom-advancements.png)

## Notes
- This checkout contains **Solar Radiation 2.0.0**, targeting **Minecraft Java Edition 26.3**. Use the matching datapack and resource pack together; older releases are retained in `dist/`.
- Solar Radiation comes with a companion resource pack; find it [here](https://github.com/NicolaMigliore/mc-datapack-solar-radiation) or on the project's [GitHub page](https://github.com/NicolaMigliore/mc-datapack-solar-radiation)
- Each player has an independent radiation bar; there is no datapack-imposed player limit.

## Installation for Minecraft Java 26.3
1. Put `dist/solar-radiation_2.0.0_mc_26.3.zip` in your world's `datapacks` folder, replacing the previous Solar Radiation datapack.
2. Put `dist/solar-radiation-resourcepack_2.0.0_mc_26.3.zip` in Minecraft's `resourcepacks` folder and enable it, replacing the previous resource pack.
3. Open the world in Minecraft Java 26.3. After updating trade definitions, exit and reopen the world or restart the server; `/reload` is sufficient for function changes but does not reload trade registries. When upgrading an existing world, make a backup first.

This version uses native brewing recipes, data pack format 121.0, and resource pack format 97.1; see the [official 26.3 release notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-3). Radiation thresholds are unchanged. UUID-based radiation bars replace the old four-player limit. Reloading automatically removes the four legacy bars.

## Developer validation (optional)
With Python 3 and a Java 25 JDK installed, download the official Java 26.3 server JAR and run:

```text
python scripts/validate.py --server-jar /path/to/server.jar
```

The script checks JSON, function references, and internal resource-pack references, then runs Minecraft's GameTest server in a new temporary directory. It loads the complete datapack and checks installation, day/night detection, generated items, armor durability and breakage, and curing detection. A visual-effects test checks every stage boundary, rising and falling radiation, repeated updates, cure and milk cleanup, state resynchronization, and preservation of unrelated post effects. A native player death/respawn test verifies immediate cleanup, no radiation accumulation on the death screen, a clean respawn, and normal fresh exposure afterward. A multiplayer bar test connects twelve players with independent values and a thirteenth newcomer, then checks ownership, legacy-bar migration, reload, reconnect, death/respawn, and online/offline cleanup. A hazmat integration test crafts all four pieces, compares them with loot-table output, and checks full-suit protection, missing pieces, renamed substitutes, durability wear and breakage, and advancement recognition. Actual brewing stands run all four brewing steps with three bottles, checking ingredient consumption and rejecting skipped steps, raw copper, and renamed substitutes. The powder test uses the loaded crafting recipe and checks that its effect signature survives crafting, ordinary paper and custom-data-only copies fail, and the internal effect tooltip is hidden. A small Java test launcher also exercises drinking the intermediate, drinking the cure, and applying the splash cure to a player and a contaminated mob. Brewing fuel is accelerated only in the test world. Logs and the test world stay in that temporary directory.

The merchant trade test checks the native trade pools, preserves vanilla offers, verifies all three prices and payment consumption, and compares purchased items with their loot-table equivalents so brewing and curing components stay intact.

Exposure tests cover all three air variants, roof thickness, glass/leaves/tinted glass, negative heights, and the build ceiling. A dimension test moves a real server player through the Nether, End, and Overworld to check that only Overworld daylight causes new solar exposure or armor wear, while existing contamination continues normally elsewhere.

To also validate the post-effect format with Minecraft's client codec and compile the shaders offline, add `--client-jar /path/to/.minecraft/versions/26.3/26.3.jar`. This needs a complete launcher installation, including the adjacent version JSON and downloaded libraries. It opens no client window. Shader compilation and server tests do not verify the final appearance: check the haze in-game at different radiation levels, in bright and dark areas, and at your normal screen resolution.

In-game checks still needed: join and reconnect with the companion resource pack enabled, inspect item and armor textures and book links, craft the hazmat suit and powder, test exposed versus sheltered radiation, drink and splash the finished cure, check the brewing advancements, and repeat `/reload` with multiple players and active brewing stands.
