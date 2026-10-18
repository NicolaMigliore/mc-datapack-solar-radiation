// Server-side integration tests only; this file is not shipped in either pack.
import net.minecraft.core.BlockPos;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunctionLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.scores.ScoreAccess;
import java.util.List;
import java.util.ArrayList;

public class PotionGameTests {
    public static void main(String[] args) throws Exception {
        TestFunctionLoader.registerLoader(register -> {
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:potion_use")),
                PotionGameTests::usePotions);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:custom_reagent")),
                PotionGameTests::customReagent);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:hazmat_equipment")),
                PotionGameTests::hazmatEquipment);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:radiation_visuals")),
                PotionGameTests::radiationVisuals);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:radiation_death")),
                PotionGameTests::radiationDeath);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:multiplayer_radbar")),
                PotionGameTests::multiplayerRadbar);
        });
        net.minecraft.gametest.Main.main(args);
    }

    private static Identifier radiationBarId(ServerPlayer player) {
        var uuid = player.getUUID();
        return Identifier.parse("sr:radiation/" + (int)(uuid.getMostSignificantBits() >> 32) + "_"
            + (int)uuid.getMostSignificantBits() + "_" + (int)(uuid.getLeastSignificantBits() >> 32) + "_"
            + (int)uuid.getLeastSignificantBits());
    }

    private static void assertRadiationTrend(GameTestHelper test, ServerPlayer player, String trend) {
        var bar = test.getLevel().getServer().getCustomBossEvents().get(radiationBarId(player));
        test.assertTrue(bar.getName().getString().equals("\u2622 Radiation Levels \u2622" + (trend.isEmpty() ? "" : " " + trend)),
            "Expected " + trend + " for " + player.getScoreboardName() + ", got " + bar.getName().getString());
        test.assertTrue(bar.getColor() == net.minecraft.world.BossEvent.BossBarColor.GREEN,
            "Radiation trend must preserve the green bar colour");
    }

    private static ServerPlayer connectRadbarPlayer(GameTestHelper test, com.mojang.authlib.GameProfile profile) {
        var server = test.getLevel().getServer();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, test.getLevel(), profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.CREATIVE);
        server.getCommands().performPrefixedCommand(
            server.createCommandSourceStack().withEntity(player).withLevel(player.level()),
            "advancement grant @s only sr:solar_radiation/root");
        return player;
    }

    private static void multiplayerRadbar(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level);
        var events = server.getCustomBossEvents();
        var players = new ArrayList<ServerPlayer>();
        int[] levels = {0, 12, 25, 35, 50, 65, 80, 95, 110, 125, 145, 175};
        try {
            // Use unique profiles so every actual scoreboard and connection is independent.
            for (int i = 0; i < levels.length; i++) {
                var player = connectRadbarPlayer(test,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-bar-" + i));
                players.add(player);
                level.getScoreboard().getOrCreatePlayerScore(player,
                    level.getScoreboard().getObjective("sr_rad_levels")).set(levels[i]);
            }
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            var ids = new java.util.HashSet<Identifier>();
            for (int i = 0; i < players.size(); i++) {
                var player = players.get(i);
                var id = radiationBarId(player);
                test.assertTrue(ids.add(id), "Every player must have a unique radiation bar ID");
                var bar = events.get(id);
                test.assertTrue(bar != null, "Create a bar for player " + i + ", including players beyond four");
                test.assertValueEqual(bar.value(), levels[i], "Independent radiation value for player " + i);
                test.assertValueEqual(bar.max(), 180, "Keep the existing radiation scale");
                test.assertTrue(bar.getPlayers().size() == 1 && bar.getPlayers().contains(player),
                    "Only the owning player may see their radiation bar");
                test.assertTrue(bar.isVisible() == (levels[i] > 0), "Hide only the zero-radiation player's bar");
                assertRadiationTrend(test, player, levels[i] > 0 ? "\u2191 Rising" : "");
            }
            var newcomer = connectRadbarPlayer(test,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-bar-new"));
            players.add(newcomer);
            assertRadiationTrend(test, newcomer, "");
            for (int i = 0; i < levels.length; i++) {
                test.assertValueEqual(level.getScoreboard().getOrCreatePlayerScore(players.get(i),
                    level.getScoreboard().getObjective("sr_rad_levels")).get(), levels[i],
                    "A new player's welcome reward must not reset existing radiation");
            }
            // Migration and reload must preserve unrelated bars and player values.
            var unrelatedId = Identifier.parse("sr_validation:unrelated_bar");
            var unrelated = events.create(level.getRandom(), unrelatedId, Component.literal("Unrelated"));
            for (int i = 1; i <= 4; i++) {
                events.create(level.getRandom(), Identifier.parse("minecraft:bossbar" + i), Component.literal("Legacy"));
            }
            int beforeReload = events.getIds().size();
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_init");
            test.assertValueEqual(events.getIds().size(), beforeReload - 4, "Reload removes legacy bars without duplicates");
            test.assertTrue(events.get(unrelatedId) == unrelated, "Migration must preserve unrelated bars");
            for (int i = 0; i < levels.length; i++) {
                test.assertValueEqual(events.get(radiationBarId(players.get(i))).value(), levels[i],
                    "Reload must preserve the correct radiation value");
                assertRadiationTrend(test, players.get(i), "");
            }
            // Simultaneous increases, recovery, and unchanged readings stay private.
            var radiationObjective = level.getScoreboard().getObjective("sr_rad_levels");
            level.getScoreboard().getOrCreatePlayerScore(players.get(1), radiationObjective).set(levels[1] + 10);
            level.getScoreboard().getOrCreatePlayerScore(players.get(2), radiationObjective).set(levels[2] - 10);
            level.getScoreboard().getOrCreatePlayerScore(players.get(11), radiationObjective).set(180);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            assertRadiationTrend(test, players.get(1), "\u2191 Rising");
            assertRadiationTrend(test, players.get(2), "\u2193 Recovering");
            assertRadiationTrend(test, players.get(3), "");
            assertRadiationTrend(test, players.get(11), "\u2191 Rising");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            assertRadiationTrend(test, players.get(2), "");
            assertRadiationTrend(test, players.get(11), "");
            for (int i = 0; i < levels.length; i++) {
                level.getScoreboard().getOrCreatePlayerScore(players.get(i), radiationObjective).set(levels[i]);
            }
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            // Recreating an already contaminated player's bar must not invent an increase.
            var removedBar = events.get(radiationBarId(players.get(6)));
            removedBar.removeAllPlayers();
            events.remove(removedBar);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            assertRadiationTrend(test, players.get(6), "");
            test.assertValueEqual(events.get(radiationBarId(players.get(6))).value(), levels[6],
                "Recreating a bar must preserve its owner's radiation");
            var leaving = players.get(4);
            var reconnectId = radiationBarId(leaving);
            var profile = leaving.getGameProfile();
            server.getPlayerList().remove(leaving);
            test.assertTrue(events.get(reconnectId).getPlayers().isEmpty(), "Disconnect must detach the old connection");
            var returning = connectRadbarPlayer(test, profile);
            players.set(4, returning);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            test.assertTrue(radiationBarId(returning).equals(reconnectId), "Reconnect must reuse the same UUID bar");
            test.assertValueEqual(events.get(reconnectId).value(), levels[4], "Reconnect must retain radiation");
            test.assertTrue(events.get(reconnectId).getPlayers().size() == 1
                && events.get(reconnectId).getPlayers().contains(returning), "Reconnect must bind only the new connection");
            assertRadiationTrend(test, returning, "");
            var dying = players.get(8);
            dying.setHealth(0);
            dying.die(dying.damageSources().genericKill());
            server.getCommands().performPrefixedCommand(source, "function sr:tick");
            var deathBar = events.get(radiationBarId(dying));
            test.assertValueEqual(deathBar.value(), 0, "Death clears only the owner's bar value");
            test.assertFalse(deathBar.isVisible(), "Death hides the owner's bar immediately");
            var respawned = server.getPlayerList().respawn(dying, false, Entity.RemovalReason.KILLED);
            players.set(8, respawned);
            server.getCommands().performPrefixedCommand(source, "function sr:tick");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_main");
            test.assertTrue(events.get(radiationBarId(respawned)) == deathBar, "Respawn must reuse the owner's bar");
            test.assertFalse(deathBar.isVisible(), "A clean respawn keeps the bar hidden");
            assertRadiationTrend(test, respawned, "");
            for (int i = 0; i < levels.length; i++) {
                if (i != 8) test.assertValueEqual(events.get(radiationBarId(players.get(i))).value(), levels[i],
                    "Another player's reconnect or death must not change this player's bar");
            }
            // Include an offline owner in the uninstall check.
            server.getPlayerList().remove(players.get(3));
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radbar/radbar_uninstall");
            test.assertTrue(events.getIds().stream().noneMatch(id -> id.toString().startsWith("sr:radiation/")),
                "Uninstall must remove registered bars for online and offline players");
            test.assertTrue(events.get(unrelatedId) == unrelated, "Uninstall must preserve unrelated bars");
            unrelated.removeAllPlayers();
            events.remove(unrelated);
            test.succeed();
        } finally {
            for (var player : players) {
                if (server.getPlayerList().getPlayers().contains(player)) server.getPlayerList().remove(player);
            }
        }
    }

    private static void radiationDeath(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        // A unique real player avoids the shared scoreboard name and forced
        // creative mode of GameTest's standard test-mock-player instances.
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-death-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        var source = server.createCommandSourceStack().withEntity(player).withLevel(level);
        server.getCommands().performPrefixedCommand(source, "advancement grant @s only sr:solar_radiation/root");
        test.runAfterDelay(5, () -> {
            var scoreboard = level.getScoreboard();
            var radiation = scoreboard.getOrCreatePlayerScore(player, scoreboard.getObjective("sr_rad_levels"));
            radiation.set(180);
            player.addTag("sr_is_radiated");
            player.addTag("not_covered");
            player.addTag("sr_rad_level_6");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/set_rad_level_6");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
            test.assertTrue(player.hasEffect(MobEffects.WITHER), "Seed radiation symptoms before death");
            test.assertFalse(player.getPostEffects().isEmpty(), "Seed radiation visuals before death");
            // Enter Minecraft's native death handler, then its respawn path.
            player.setHealth(0);
            player.die(player.damageSources().genericKill());
            var deaths = scoreboard.getOrCreatePlayerScore(player, scoreboard.getObjective("sr_deaths"));
            test.assertTrue(deaths.get() > 0, "A real player death must increment the tracking objective");
            test.runAfterDelay(2, () -> {
                test.assertValueEqual(radiation.get(), 0, "Death must clear radiation on the next tick");
                test.assertTrue(player.entityTags().contains("sr_dead"), "Keep dead players out of exposure updates");
                test.assertTrue(deaths.get() > 0, "Death remains pending until the player respawns");
                test.assertTrue(player.getPostEffects().isEmpty(), "Death must clear radiation visuals");
                test.assertTrue(player.getActiveEffects().isEmpty(), "Death must clear radiation symptoms");
                // Force a daytime exposure update while the player is still on
                // the death screen: symptoms must not be reapplied to the body.
                server.getCommands().performPrefixedCommand(source, "scoreboard players set $is_day sr_boolean 1");
                server.getCommands().performPrefixedCommand(source, "function sr:main_loop");
                test.assertValueEqual(radiation.get(), 0, "A death-screen player must not accumulate fresh radiation");
                test.assertTrue(player.getActiveEffects().isEmpty(), "The main loop must not reapply symptoms while dead");
                server.getCommands().performPrefixedCommand(source, "scoreboard players set $is_day sr_boolean 0");
                var respawned = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                var respawnSource = server.createCommandSourceStack().withEntity(respawned).withLevel(respawned.level());
                test.runAfterDelay(2, () -> {
                    var current = scoreboard.getOrCreatePlayerScore(respawned, scoreboard.getObjective("sr_rad_levels"));
                    var pending = scoreboard.getOrCreatePlayerScore(respawned, scoreboard.getObjective("sr_deaths"));
                    test.assertValueEqual(current.get(), 0, "Respawn must start at zero radiation");
                    test.assertValueEqual(pending.get(), 0, "Respawn must consume the pending death counter");
                    test.assertFalse(respawned.entityTags().contains("sr_dead"), "Respawn must release the death guard");
                    test.assertTrue(respawned.getPostEffects().isEmpty(), "Respawn must not retain the green vignette");
                    test.assertTrue(respawned.getActiveEffects().isEmpty(), "Respawn must not retain radiation symptoms");
                    respawned.addTag("sr_is_radiated");
                    server.getCommands().performPrefixedCommand(respawnSource, "function sr:scripts/radiation/radiation_manager");
                    test.assertValueEqual(current.get(), 1, "Fresh radiation must still work after respawn");
                    server.getCommands().performPrefixedCommand(respawnSource, "function sr:tick");
                    test.assertValueEqual(current.get(), 1, "The same death must not clear fresh radiation again");
                    current.set(0);
                    server.getPlayerList().remove(respawned);
                    test.succeed();
                });
            });
        });
    }

    private static void radiationVisuals(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var player = test.makeMockServerPlayerInLevel();
        var source = server.createCommandSourceStack().withEntity(player).withLevel(level);
        server.getCommands().performPrefixedCommand(source, "advancement grant @s only sr:solar_radiation/root");
        test.runAfterDelay(5, () -> {
            var score = level.getScoreboard().getOrCreatePlayerScore(
                player, level.getScoreboard().getObjective("sr_rad_levels"));
            var unrelated = Identifier.parse("sr_validation:unrelated_effect");
            player.addPostEffect(unrelated);
            int[] values = {0, 9, 10, 29, 30, 59, 60, 89, 90, 119, 120, 179, 180, 120, 60, 10, 0};
            int[] stages = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 5, 3, 1, 0};
            for (int i = 0; i < values.length; i++) {
                score.set(values[i]);
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
                var expected = new ArrayList<Identifier>();
                expected.add(unrelated);
                if (stages[i] > 0) expected.add(Identifier.parse("sr:radiation_" + stages[i]));
                test.assertTrue(player.getPostEffects().equals(expected),
                    "Expected only visual stage " + stages[i] + " at radiation " + values[i]);
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
                test.assertTrue(player.getPostEffects().equals(expected), "Visual updates must not stack effects");
            }
            score.set(180);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/rad_decont/decont_player");
            test.assertTrue(player.getPostEffects().equals(List.of(unrelated)),
                "Curing must immediately remove radiation visuals and preserve unrelated effects");
            score.set(120);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/advance/drink_milk");
            test.assertTrue(player.getPostEffects().equals(List.of(unrelated)), "Milk clearing radiation must clear visuals");
            // Simulate client-state loss on reconnect, then resynchronize from the score.
            player.removePostEffect(unrelated);
            score.set(60);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
            player.removePostEffect(Identifier.parse("sr:radiation_3"));
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/update_visuals");
            test.assertTrue(player.getPostEffects().equals(List.of(Identifier.parse("sr:radiation_3"))),
                "Visual state must recover without cached player tags");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/radiation/clear_visuals");
            test.assertTrue(player.getPostEffects().isEmpty(), "Explicit cleanup must remove all radiation visuals");
            score.set(0);
            test.succeed();
        });
    }

    private static void hazmatEquipment(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var source = server.createCommandSourceStack().withEntity(player).withLevel(level);
        server.getCommands().performPrefixedCommand(source, "advancement grant @s only sr:solar_radiation/root");
        test.runAfterDelay(5, () -> {
            String[] parts = {"helmet", "chestplate", "leggings", "boots"};
            String[] patterns = {"LILIGILIL", "L LLILLIL", "LILL LL L", "L LI I   "};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            Item[] plainItems = {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE,
                Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
            var gear = new ItemStack[parts.length];
            var pos = new BlockPos(12, 100, 8);
            level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
            var samples = (Container) level.getBlockEntity(pos);
            for (int i = 0; i < parts.length; i++) {
                var ingredients = new ArrayList<ItemStack>();
                for (char symbol : patterns[i].toCharArray()) {
                    ingredients.add(switch (symbol) {
                        case 'L' -> new ItemStack(Items.LEATHER);
                        case 'I' -> new ItemStack(Items.IRON_INGOT);
                        case 'G' -> new ItemStack(Items.GLASS);
                        default -> ItemStack.EMPTY;
                    });
                }
                var input = CraftingInput.of(3, 3, ingredients);
                var recipe = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
                test.assertTrue(recipe.id().identifier().equals(Identifier.parse("sr:hazmat_" + parts[i])),
                    "Expected the hazmat " + parts[i] + " crafting recipe");
                gear[i] = recipe.value().assemble(input);
                server.getCommands().performPrefixedCommand(source,
                    "loot replace block 12 100 8 container." + i + " loot sr:custom_armor/hazmat_" + parts[i]);
                test.assertTrue(ItemStack.isSameItemSameComponents(samples.getItem(i), gear[i]),
                    "Loot and crafting components must agree for " + parts[i]);
                player.setItemSlot(slots[i], gear[i].copy());
            }
            server.getCommands().performPrefixedCommand(source, "scoreboard players set $is_day sr_boolean 1");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/equipment_handler");
            test.assertTrue(player.entityTags().contains("sr_has_equipment"), "A complete crafted suit must protect");
            for (int i = 0; i < parts.length; i++) {
                test.assertTrue(player.getItemBySlot(slots[i]).getDamageValue() > 0,
                    "Exposure must still wear down " + parts[i]);
                var saved = player.getItemBySlot(slots[i]).copy();
                player.setItemSlot(slots[i], ItemStack.EMPTY);
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/equipment_handler");
                test.assertFalse(player.entityTags().contains("sr_has_equipment"),
                    "Missing " + parts[i] + " must stop protection");
                var renamed = new ItemStack(plainItems[i]);
                renamed.set(DataComponents.CUSTOM_NAME, gear[i].get(DataComponents.CUSTOM_NAME));
                // Even copying the old marker onto ordinary chainmail must not
                // substitute for the real hazmat model components.
                renamed.set(DataComponents.CUSTOM_DATA, gear[i].get(DataComponents.CUSTOM_DATA));
                player.setItemSlot(slots[i], renamed);
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/equipment_handler");
                test.assertFalse(player.entityTags().contains("sr_has_equipment"),
                    "Renamed chainmail must not replace " + parts[i]);
                test.assertValueEqual(player.getItemBySlot(slots[i]).getDamageValue(), 0,
                    "Ordinary chainmail must not take hazmat exposure wear");
                player.setItemSlot(slots[i], saved);
            }
            var renamedHelmet = gear[0].copy();
            renamedHelmet.set(DataComponents.CUSTOM_NAME, Component.literal("My radiation hat"));
            renamedHelmet.setDamageValue(30);
            player.setItemSlot(EquipmentSlot.HEAD, renamedHelmet);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/equipment_handler");
            test.assertTrue(player.entityTags().contains("sr_has_equipment"),
                "Renaming or damaging genuine hazmat armor must preserve protection");
            for (int i = 0; i < parts.length; i++) {
                var broken = gear[i].copy();
                broken.setDamageValue(broken.getMaxDamage());
                player.setItemSlot(slots[i], broken);
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/equipment_handler");
                test.assertTrue(player.getItemBySlot(slots[i]).isEmpty(), "Broken " + parts[i] + " must be removed");
                test.assertFalse(player.entityTags().contains("sr_has_equipment"),
                    "Breakage must stop protection in the same update");
                player.setItemSlot(slots[i], gear[i].copy());
            }
            // The advancement is about obtaining each piece, as before. Exercise
            // the native inventory trigger rather than granting its criteria.
            for (var slot : slots) player.setItemSlot(slot, ItemStack.EMPTY);
            player.getInventory().clearContent();
            var advancement = server.getAdvancements().get(Identifier.parse("sr:solar_radiation/suit_up"));
            server.getCommands().performPrefixedCommand(source, "advancement revoke @s only sr:solar_radiation/suit_up");
            for (int i = 0; i < parts.length; i++) {
                var plain = new ItemStack(plainItems[i]);
                player.getInventory().setItem(i, plain);
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), plain);
                var renamed = plain.copy();
                renamed.set(DataComponents.CUSTOM_NAME, gear[i].get(DataComponents.CUSTOM_NAME));
                player.getInventory().setItem(i, renamed);
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), renamed);
            }
            test.assertFalse(player.getAdvancements().getOrStartProgress(advancement).hasProgress(),
                "Ordinary and renamed chainmail must not earn any suit criteria");
            for (int i = 0; i < parts.length; i++) {
                var item = gear[i].copy();
                player.getInventory().setItem(i, item);
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), item);
            }
            test.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(),
                "Obtaining genuine hazmat pieces must earn Suit up");
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/equipment_handler");
            test.assertFalse(player.entityTags().contains("sr_has_equipment"),
                "Keeping a suit in the inventory must not provide protection");
            server.getCommands().performPrefixedCommand(source, "scoreboard players set $is_day sr_boolean 0");
            test.succeed();
        });
    }

    private static void customReagent(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        // Assemble through Minecraft's loaded crafting recipe, rather than
        // constructing the positive reagent with a /give command.
        var input = CraftingInput.of(2, 1, List.of(
            new ItemStack(Items.RAW_COPPER), new ItemStack(Items.SPIDER_EYE)));
        var recipe = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        test.assertTrue(recipe.id().identifier().equals(Identifier.parse("sr:decontamination_powder")),
            "Unexpected crafting recipe");
        var crafted = recipe.value().assemble(input);
        test.assertTrue(crafted.is(Items.PAPER), "Crafting must produce paper-based reagent");
        test.assertValueEqual(crafted.getCount(), 1, "Crafting output count");
        test.assertTrue(crafted.has(DataComponents.POTION_CONTENTS), "Crafting must retain the effect signature");
        test.assertTrue(crafted.getHoverName().getString().equals("Decontamination Powder"), "Powder name");
        test.assertTrue(Identifier.parse("sr:decontamination_powder").equals(crafted.get(DataComponents.ITEM_MODEL)),
            "Powder must use its resource-pack model");
        test.assertFalse(crafted.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT)
            .shows(DataComponents.POTION_CONTENTS), "The internal effect signature must be hidden from the tooltip");
        test.assertFalse(crafted.has(DataComponents.CONSUMABLE), "Powder must not be edible");

        var plain = new ItemStack(Items.PAPER);
        var renamed = plain.copy();
        renamed.set(DataComponents.CUSTOM_NAME, crafted.get(DataComponents.CUSTOM_NAME));
        var dataOnly = renamed.copy();
        dataOnly.set(DataComponents.CUSTOM_DATA, crafted.get(DataComponents.CUSTOM_DATA));
        var wrongSignature = crafted.copy();
        wrongSignature.set(DataComponents.POTION_CONTENTS,
            PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(MobEffects.LUCK, 1, 6)));
        var signatureOnly = plain.copy();
        signatureOnly.set(DataComponents.POTION_CONTENTS, crafted.get(DataComponents.POTION_CONTENTS));
        ItemStack[] reagents = {crafted, plain, renamed, dataOnly, wrongSignature, signatureOnly};
        String[] labels = {"crafted reagent", "ordinary paper", "renamed paper", "custom data only",
            "wrong effect signature", "effect signature only"};
        boolean[] accepted = {true, false, false, false, false, true};
        var weakness = PotionContents.createItemStack(Items.POTION, Potions.WEAKNESS);
        var stands = new BrewingStandBlockEntity[reagents.length];
        for (int i = 0; i < reagents.length; i++) {
            var pos = new BlockPos(1 + i * 2, 100, 12);
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos, Blocks.BREWING_STAND.defaultBlockState());
            var stand = (BrewingStandBlockEntity) level.getBlockEntity(pos);
            stands[i] = stand;
            if (accepted[i]) {
                test.assertTrue(stand.canPlaceItem(3, reagents[i]), labels[i] + " must fit the ingredient slot");
            }
            for (int slot = 0; slot < 3; slot++) {
                stand.setItem(slot, weakness.copy());
            }
            // Force negative controls into the slot too, even if the UI would
            // reject them, to check that no recipe or ingredient consumption occurs.
            stand.setItem(3, reagents[i].copyWithCount(2));
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level),
                "item replace block " + pos.getX() + " 100 12 container.4 with "
                + "minecraft:blaze_powder[minecraft:brewing_fuel={uses:20,speed_multiplier:400.0}]");
        }
        test.runAfterDelay(40, () -> {
            var unstable = PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
            for (int i = 0; i < stands.length; i++) {
                var stand = stands[i];
                for (int slot = 0; slot < 3; slot++) {
                    var result = stand.getItem(slot);
                    if (accepted[i]) {
                        test.assertTrue(result.is(Items.POTION), labels[i] + " must produce a potion");
                        var contents = result.get(DataComponents.POTION_CONTENTS);
                        test.assertTrue(contents != null && contents.customEffects().equals(unstable.customEffects()),
                            labels[i] + " must brew the unstable effect in bottle " + slot);
                        test.assertTrue(result.getHoverName().getString().equals("Unstable Decontamination Potion"),
                            labels[i] + " must produce the named intermediate");
                    } else {
                        test.assertTrue(ItemStack.isSameItemSameComponents(result, weakness),
                            labels[i] + " must leave bottle " + slot + " unchanged");
                    }
                }
                test.assertValueEqual(stand.getItem(3).getCount(), accepted[i] ? 1 : 2,
                    labels[i] + " ingredient consumption");
                test.assertTrue(ItemStack.isSameItemSameComponents(stand.getItem(3), reagents[i]),
                    labels[i] + " remaining ingredient components");
            }
            test.succeed();
        });
    }

    private static void usePotions(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var samples = (Container) level.getBlockEntity(new BlockPos(0, 100, 0));
        var stand = (Container) level.getBlockEntity(new BlockPos(0, 100, 4));
        ItemStack intermediate = samples.getItem(2).copy();
        ItemStack drinkable = samples.getItem(1).copy();
        ItemStack splash = stand.getItem(0).copy();
        test.assertTrue(drinkable.is(Items.POTION), "Missing brewed drinkable cure");
        test.assertTrue(splash.is(Items.SPLASH_POTION), "Missing brewed splash cure");
        ServerPlayer player = test.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        // Settle the initial advancement rewards before measuring treatment.
        server.getCommands().performPrefixedCommand(
            server.createCommandSourceStack().withEntity(player).withLevel(level),
            "advancement grant @s only sr:solar_radiation/root");
        test.runAfterDelay(5, () -> {
            ScoreAccess radiation = level.getScoreboard().getOrCreatePlayerScore(
                player, level.getScoreboard().getObjective("sr_rad_levels"));
            radiation.set(0);
            // The same name and nausea contents without the identifying data
            // must not trigger the unstable solution's radiation dose.
            ItemStack renamed = new ItemStack(Items.POTION);
            renamed.set(DataComponents.CUSTOM_NAME, intermediate.get(DataComponents.CUSTOM_NAME));
            renamed.set(DataComponents.POTION_CONTENTS, intermediate.get(DataComponents.POTION_CONTENTS));
            renamed.finishUsingItem(level, player);
            test.assertValueEqual(radiation.get(), 0, "Renamed ordinary potions must not add radiation");
            intermediate.copy().finishUsingItem(level, player);
            test.assertValueEqual(radiation.get(), 30, "First unstable bottle must add 30 radiation");
            intermediate.copy().finishUsingItem(level, player);
            test.assertValueEqual(radiation.get(), 60, "Repeated unstable bottles must add another dose");
            radiation.set(170);
            intermediate.copy().finishUsingItem(level, player);
            test.assertValueEqual(radiation.get(), 180, "Unstable potion radiation must be capped");
            intermediate.copy().finishUsingItem(level, player);
            test.assertValueEqual(radiation.get(), 180, "Further doses must remain capped");
            test.runAfterDelay(3, () -> {
                test.assertTrue(player.hasEffect(MobEffects.NAUSEA), "Intermediate should cause nausea");
                test.assertFalse(player.hasEffect(MobEffects.LUCK), "Intermediate must not apply the cure effect");
                test.assertTrue(radiation.get() > 0, "Intermediate must not clear radiation");
                drinkable.finishUsingItem(level, player);
                test.runAfterDelay(3, () -> {
                    test.assertValueEqual(radiation.get(), 0, "Drinking must clear radiation");
                    radiation.set(120);
                    splashAt(player, splash);
                    test.runAfterDelay(3, () -> {
                        test.assertValueEqual(radiation.get(), 0, "Splashing must clear player radiation");
                        var pig = test.spawn(EntityTypes.PIG, new BlockPos(1, 2, 1));
                        pig.setNoAi(true);
                        var mobScore = level.getScoreboard().getOrCreatePlayerScore(
                            pig, level.getScoreboard().getObjective("sr_rad_levels"));
                        mobScore.set(120);
                        pig.addTag("sr_is_radiated");
                        var projectile = new ThrownSplashPotion(level, pig.getX(), pig.getY(), pig.getZ(), splash.copy());
                        projectile.onHitAsPotion(level, splash.copy(), new EntityHitResult(pig));
                        server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withLevel(level),
                            "function sr:scripts/rad_decont/rad_decont_main");
                        test.assertFalse(pig.entityTags().contains("sr_is_radiated"), "Splashing must cure contaminated mobs");
                        test.succeed();
                    });
                });
            });
        });
    }

    private static void splashAt(ServerPlayer player, ItemStack potion) {
        var level = player.level();
        var projectile = new ThrownSplashPotion(level, player.getX(), player.getY(), player.getZ(), potion.copy());
        projectile.onHitAsPotion(level, potion.copy(), new EntityHitResult(player));
    }
}
