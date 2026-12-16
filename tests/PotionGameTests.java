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
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:totem_advancement")),
                PotionGameTests::totemAdvancement);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:translations")),
                PotionGameTests::translations);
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
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:decontamination_trades")),
                PotionGameTests::decontaminationTrades);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:exposure")),
                PotionGameTests::exposure);
            register.accept(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:radiation_dimensions")),
                PotionGameTests::radiationDimensions);
        });
        net.minecraft.gametest.Main.main(args);
    }

    private static void totemAdvancement(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-totem-test");
        var player = connectRadbarPlayer(test, profile);
        player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        player.setGameMode(GameType.SURVIVAL);
        var award = server.getAdvancements().get(Identifier.parse("sr:solar_radiation/cure/survive_the_sun"));
        var trigger = server.getAdvancements().get(Identifier.parse("sr:solar_radiation/survive_the_sun_check"));
        var radiation = level.getScoreboard().getOrCreatePlayerScore(player, level.getScoreboard().getObjective("sr_rad_levels"));
        try {
            // Actual lethal damage consumes a totem and fires the used_totem trigger.
            // A clean use must revoke the hidden criterion so a later irradiated use can award it.
            for (int dose : new int[]{0, 90}) {
                radiation.set(dose);
                player.removeAllEffects();
                player.setAbsorptionAmount(0);
                player.setHealth(1);
                player.setInvulnerableTime(0);
                player.damageCooldownTime = 0;
                player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                test.assertTrue(player.hurtServer(level, player.damageSources().magic(), 50), "Native lethal damage is accepted");
                test.assertTrue(player.isAlive() && player.getHealth() > 0, "A real totem saves the player");
                test.assertTrue(player.getOffhandItem().isEmpty(), "Native totem use consumes one item");
                test.assertTrue(player.getAdvancements().getOrStartProgress(award).isDone() == (dose > 0),
                    "Survive the Sun is awarded only while contaminated");
                test.assertTrue(player.getAdvancements().getOrStartProgress(trigger).isDone() == (dose > 0),
                    "A clean totem use resets the hidden trigger for a later irradiated use");
            }
            System.out.println("SR_TOTEM_ADVANCEMENT_CLEAN_THEN_IRRADIATED_PASS");
            test.succeed();
        } finally {
            server.getPlayerList().remove(player);
        }
    }

    private static java.util.Map<String, String> readLanguage(String locale) throws java.io.IOException {
        var path = java.nio.file.Path.of(System.getProperty("sr.validation.lang"), locale + ".json");
        try (var reader = java.nio.file.Files.newBufferedReader(path)) {
            var result = new java.util.HashMap<String, String>();
            com.google.gson.JsonParser.parseReader(reader).getAsJsonObject().entrySet()
                .forEach(entry -> result.put(entry.getKey(), entry.getValue().getAsString()));
            return result;
        }
    }

    private static void translations(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level);
        var pos = new BlockPos(40, 100, 40);
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var samples = (Container) level.getBlockEntity(pos);
        String[] loot = {"custom_armor/hazmat_helmet", "custom_armor/hazmat_chestplate",
            "custom_armor/hazmat_leggings", "custom_armor/hazmat_boots", "decontamination_powder",
            "unstable_copper_solution", "decont_drinkable", "decont_potion",
            "books/intro_book", "books/decont_for_dummies"};
        String[] keys = {"item.sr.hazmat_helmet.name", "item.sr.hazmat_chestplate.name",
            "item.sr.hazmat_leggings.name", "item.sr.hazmat_boots.name", "item.sr.decontamination_powder.name",
            "item.sr.unstable_copper_solution.name", "item.sr.decontamination_potion.name",
            "item.sr.splash_decontamination_potion.name"};
        for (int i = 0; i < loot.length; i++) {
            server.getCommands().performPrefixedCommand(source,
                "loot replace block 40 100 40 container." + i + " loot sr:" + loot[i]);
        }
        var original = net.minecraft.locale.Language.getInstance();
        try {
            var english = readLanguage("en_us");
            for (int i = 0; i < keys.length; i++) {
                var name = samples.getItem(i).getHoverName();
                test.assertTrue(name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents,
                    "Generated " + loot[i] + " must retain a translatable name");
                var contents = (net.minecraft.network.chat.contents.TranslatableContents) name.getContents();
                test.assertTrue(contents.getKey().equals(keys[i]), "Correct item name key for " + loot[i]);
                test.assertTrue(name.getString().equals(english.get(keys[i])), "English fallback without custom client resources");
            }
            var powderInput = CraftingInput.of(2, 1, List.of(new ItemStack(Items.RAW_COPPER), new ItemStack(Items.SPIDER_EYE)));
            var powder = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, powderInput, level).orElseThrow().value().assemble(powderInput);
            test.assertTrue(ItemStack.isSameItemSameComponents(powder, samples.getItem(4)), "Crafted and generated powder must stack");
            // Opening books resolves their pages on the server. Translation must survive that step.
            for (int i = 8; i < 10; i++) {
                net.minecraft.world.item.component.WrittenBookContent.resolveForItem(samples.getItem(i),
                    net.minecraft.network.chat.ResolutionContext.create(source), level.registryAccess());
            }
            for (var locale : List.of("en_us", "ru_ru")) {
                var entries = new java.util.HashMap<>(english);
                entries.putAll(readLanguage(locale));
                net.minecraft.locale.Language.inject(new net.minecraft.locale.Language() {
                    public String getOrDefault(String key, String fallback) { return entries.getOrDefault(key, original.getOrDefault(key, fallback)); }
                    public boolean has(String key) { return entries.containsKey(key) || original.has(key); }
                    public boolean isDefaultRightToLeft() { return false; }
                    public net.minecraft.util.FormattedCharSequence getVisualOrder(net.minecraft.network.chat.FormattedText text) { return original.getVisualOrder(text); }
                });
                for (var key : english.keySet()) {
                    test.assertTrue(Component.translatableWithFallback(key, english.get(key)).getString().equals(entries.get(key)),
                        "Native component translation for " + locale + ": " + key);
                }
                for (int i = 0; i < keys.length; i++) {
                    test.assertTrue(samples.getItem(i).getHoverName().getString().equals(entries.get(keys[i])), "Localized " + loot[i] + " in " + locale);
                }
                String[] bookKeys = {"books.intro_book.1", "books.decont_for_dummies.1"};
                for (int i = 8; i < 10; i++) {
                    var book = samples.getItem(i).get(DataComponents.WRITTEN_BOOK_CONTENT);
                    test.assertTrue(book.getPages(false).getFirst().getString().contains(entries.get(bookKeys[i - 8])),
                        "Resolved book retains client translation in " + locale);
                }
            }
        } catch (java.io.IOException error) {
            throw new RuntimeException(error);
        } finally {
            net.minecraft.locale.Language.inject(original);
        }
        System.out.println("SR_TRANSLATIONS_ENGLISH_RUSSIAN_FALLBACK_ITEMS_BOOKS_PASS");
        test.succeed();
    }

    private static void decontaminationTrades(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level);
        var registry = level.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE);
        var sets = level.registryAccess().lookupOrThrow(Registries.TRADE_SET);
        var cleric = new net.minecraft.world.entity.npc.villager.Villager(EntityTypes.VILLAGER, level);
        cleric.setVillagerData(cleric.getVillagerData().withProfession(level.registryAccess(),
            net.minecraft.world.entity.npc.villager.VillagerProfession.CLERIC).withLevel(1));
        var trader = new net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader(EntityTypes.WANDERING_TRADER, level);
        var pos = new BlockPos(16, 100, 8);
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var samples = (Container) level.getBlockEntity(pos);
        String[] trades = {"cleric/decontamination_powder", "wandering_trader/decontamination_powder",
            "wandering_trader/decontamination_potion"};
        String[] pools = {"cleric/level_1", "wandering_trader/uncommon", "wandering_trader/uncommon"};
        String[] loot = {"decontamination_powder", "decontamination_powder", "decont_drinkable"};
        int[] prices = {10, 15, 20};
        for (int i = 0; i < trades.length; i++) {
            var definition = registry.getOrThrow(ResourceKey.create(Registries.VILLAGER_TRADE,
                Identifier.parse("sr:" + trades[i])));
            var pool = sets.getOrThrow(ResourceKey.create(Registries.TRADE_SET,
                Identifier.parse("minecraft:" + pools[i]))).value();
            test.assertTrue(pool.trades().contains(definition), "Include " + trades[i] + " in the native trade pool");
            test.assertTrue(pool.trades().stream().anyMatch(holder -> holder.unwrapKey().orElseThrow()
                .identifier().getNamespace().equals("minecraft")), "Preserve vanilla trades in " + pools[i]);
            var merchant = i == 0 ? cleric : trader;
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, merchant)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, merchant.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED,
                    net.minecraft.util.Unit.INSTANCE)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.VILLAGER_TRADE);
            var context = new net.minecraft.world.level.storage.loot.LootContext.Builder(params)
                .create(java.util.Optional.empty());
            var offer = definition.value().getOffer(context);
            test.assertTrue(offer != null, "Generate a native merchant offer for " + trades[i]);
            test.assertTrue(offer.getBaseCostA().is(Items.EMERALD), "Charge emeralds for " + trades[i]);
            test.assertValueEqual(offer.getBaseCostA().getCount(), prices[i], "Correct base price for " + trades[i]);
            test.assertTrue(offer.getCostB().isEmpty(), "No second ingredient required for " + trades[i]);
            server.getCommands().performPrefixedCommand(source,
                "loot replace block 16 100 8 container." + i + " loot sr:" + loot[i]);
            test.assertTrue(ItemStack.isSameItemSameComponents(offer.getResult(), samples.getItem(i)),
                "Purchased item must match the working loot item, including brewing signature: " + trades[i]);
            test.assertValueEqual(offer.getResult().getCount(), 1, "Sell one item per purchase");
            test.assertFalse(offer.satisfiedBy(new ItemStack(Items.EMERALD, prices[i] - 1), ItemStack.EMPTY),
                "Reject insufficient payment for " + trades[i]);
            var payment = new ItemStack(Items.EMERALD, prices[i]);
            test.assertTrue(offer.take(payment, ItemStack.EMPTY), "Accept the exact payment for " + trades[i]);
            test.assertTrue(payment.isEmpty(), "Consume the payment for " + trades[i]);
        }
        test.assertValueEqual(cleric.getOffers().size(), 2, "Novice clerics still choose two offers");
        test.assertValueEqual(trader.getOffers().size(), 9, "Wandering traders retain all three native offer groups");
        // Exercise the same fresh-cleric summon command used for manual testing.
        for (int i = 0; i < 30; i++) {
            server.getCommands().performPrefixedCommand(source,
                "summon minecraft:villager 16 101 8 {NoAI:1b,PersistenceRequired:1b,Tags:[\"sr_validation_trade\"],"
                + "VillagerData:{type:\"minecraft:plains\",profession:\"minecraft:cleric\",level:1}}");
        }
        var summoned = level.getEntities(EntityTypes.VILLAGER,
            villager -> villager.entityTags().contains("sr_validation_trade"));
        test.assertValueEqual(summoned.size(), 30, "The manual test command must summon fresh villagers");
        int powderSellers = 0;
        for (var villager : summoned) {
            test.assertTrue(villager.getVillagerData().profession().is(
                net.minecraft.world.entity.npc.villager.VillagerProfession.CLERIC), "The summoned villager must be a cleric");
            var offers = villager.getOffers();
            test.assertValueEqual(offers.size(), 2, "Freshly summoned novice clerics must generate two offers");
            for (var offer : offers) {
                if (ItemStack.isSameItemSameComponents(offer.getResult(), samples.getItem(0))) {
                    test.assertValueEqual(offer.getBaseCostA().getCount(), 10, "Naturally selected powder costs ten emeralds");
                    powderSellers++;
                }
            }
            villager.discard();
        }
        // Report the random sample rather than asserting a flaky frequency threshold.
        System.out.println("SR_TRADE_SAMPLE: " + powderSellers + " of 30 fresh novice clerics offered powder");
        test.succeed();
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

    private static void radiationDimensions(GameTestHelper test) {
        var overworld = test.getLevel();
        var server = overworld.getServer();
        var player = connectRadbarPlayer(test,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-dimensions"));
        var source = server.createCommandSourceStack();
        var radiation = overworld.getScoreboard().getOrCreatePlayerScore(player,
            overworld.getScoreboard().getObjective("sr_rad_levels"));
        try {
            for (var dimension : List.of(net.minecraft.world.level.Level.NETHER, net.minecraft.world.level.Level.END)) {
                var destination = server.getLevel(dimension);
                test.assertTrue(destination != null, "Load the Nether and End for dimension regression checks");
                player.teleportTo(destination, 8.5, 100, 8.5, java.util.Set.of(), 0, 0, false);
                var playerSource = source.withEntity(player).withLevel(destination);
                // Simulate travelling from sunlight with stale exposure state and a full suit.
                player.addTag("not_covered");
                player.addTag("sr_is_radiated");
                radiation.set(0);
                server.getCommands().performPrefixedCommand(playerSource,
                    "function sr:scripts/exposure_handler");
                test.assertFalse(player.entityTags().contains("not_covered"),
                    "Direct exposure checks must ignore non-Overworld dimensions");
                String[] parts = {"helmet", "chestplate", "leggings", "boots"};
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
                for (int i = 0; i < parts.length; i++) {
                    String slot = switch (slots[i]) {
                        case HEAD -> "head";
                        case CHEST -> "chest";
                        case LEGS -> "legs";
                        default -> "feet";
                    };
                    server.getCommands().performPrefixedCommand(playerSource,
                        "loot replace entity @s armor." + slot + " loot sr:custom_armor/hazmat_" + parts[i]);
                }
                player.addTag("not_covered");
                server.getCommands().performPrefixedCommand(source, "scoreboard players set $is_day sr_boolean 1");
                server.getCommands().performPrefixedCommand(source, "function sr:main_loop");
                test.assertValueEqual(radiation.get(), 0, "A clean player must gain no sunlight radiation outside the Overworld");
                test.assertFalse(player.entityTags().contains("not_covered") || player.entityTags().contains("sr_is_radiated"),
                    "Dimension travel must clear stale sunlight exposure flags");
                for (var slot : slots) {
                    test.assertValueEqual(player.getItemBySlot(slot).getDamageValue(), 0,
                        "Sunlight must not damage hazmat armor outside the Overworld");
                    player.setItemSlot(slot, ItemStack.EMPTY);
                }
                radiation.set(80);
                player.addTag("sr_is_radiated");
                player.addTag("not_covered");
                server.getCommands().performPrefixedCommand(source, "function sr:main_loop");
                test.assertValueEqual(radiation.get(), 79, "Carried contamination must recover normally in other dimensions");
                test.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "Carried contamination must still cause symptoms");
                test.assertTrue(player.getPostEffects().contains(Identifier.parse("sr:radiation_3")),
                    "Carried contamination must retain its screen haze");
                test.assertTrue(server.getCustomBossEvents().get(radiationBarId(player)).isVisible(),
                    "The radiation bar must remain visible for carried contamination");
                player.removeAllEffects();
            }
            // Returning to open Overworld sky must resume normal solar exposure.
            player.teleportTo(overworld, 8.5, 318, 8.5, java.util.Set.of(), 0, 0, false);
            radiation.set(0);
            server.getCommands().performPrefixedCommand(source, "scoreboard players set $is_day sr_boolean 1");
            server.getCommands().performPrefixedCommand(source, "function sr:main_loop");
            test.assertValueEqual(radiation.get(), 1, "Returning to daylight in the Overworld must resume exposure");
            test.succeed();
        } finally {
            server.getPlayerList().remove(player);
        }
    }

    private static void exposure(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var player = connectRadbarPlayer(test,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-exposure"));
        var source = server.createCommandSourceStack().withEntity(player).withLevel(level);
        try {
            test.assertValueEqual(level.getMaxY(), 319, "Vanilla Overworld's highest valid block is still Y=319");
            server.getCommands().performPrefixedCommand(source, "forceload add 64 64");
            for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
                level.setBlockAndUpdate(new BlockPos(64, y, 64), Blocks.AIR.defaultBlockState());
            }
            player.teleportTo(64.5, 100.5, 64.5);
            var cover = level.getScoreboard().getOrCreatePlayerScore(player,
                level.getScoreboard().getObjective("sr_cur_cover_thickness"));
            for (var air : List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR)) {
                for (int y = 102; y <= 104; y++) {
                    level.setBlockAndUpdate(new BlockPos(64, y, 64), air.defaultBlockState());
                }
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/exposure_handler");
                test.assertValueEqual(cover.get(), 0, "Every air variant must provide zero shielding");
                test.assertTrue(player.entityTags().contains("not_covered"), "Air must leave the player exposed");
            }
            for (int count = 1; count <= 3; count++) {
                level.setBlockAndUpdate(new BlockPos(64, 101 + count, 64), Blocks.STONE.defaultBlockState());
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/exposure_handler");
                test.assertValueEqual(cover.get(), count, "Count real roof blocks accurately");
                test.assertTrue(player.entityTags().contains("not_covered") == (count < 3),
                    "Keep the existing three-block shelter requirement");
            }
            for (var roof : List.of(Blocks.GLASS, Blocks.OAK_LEAVES, Blocks.TINTED_GLASS)) {
                for (int y = 102; y <= 104; y++) {
                    level.setBlockAndUpdate(new BlockPos(64, y, 64), roof.defaultBlockState());
                }
                server.getCommands().performPrefixedCommand(source, "function sr:scripts/exposure_handler");
                test.assertValueEqual(cover.get(), roof == Blocks.TINTED_GLASS ? 3 : 0,
                    "Preserve transparent roof and tinted-glass behaviour");
            }
            player.teleportTo(64.5, 317.5, 64.5);
            level.setBlockAndUpdate(new BlockPos(64, 319, 64), Blocks.STONE.defaultBlockState());
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/exposure_handler");
            test.assertValueEqual(cover.get(), 1, "Out-of-world air above Y=319 must never complete a shelter");
            test.assertValueEqual(level.getScoreboard().getOrCreatePlayerScore(player,
                level.getScoreboard().getObjective("sr_raycast")).get(), 320, "Stop exactly at the exclusive ceiling");
            player.teleportTo(64.5, 318.5, 64.5);
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/exposure_handler");
            test.assertValueEqual(cover.get(), 0, "A scan starting above the build ceiling must inspect no blocks");
            player.teleportTo(64.5, -20.5, 64.5);
            for (int y = -19; y <= -17; y++) {
                level.setBlockAndUpdate(new BlockPos(64, y, 64), Blocks.STONE.defaultBlockState());
            }
            server.getCommands().performPrefixedCommand(source, "function sr:scripts/exposure_handler");
            test.assertValueEqual(cover.get(), 3, "Roof checks must work at fractional negative player heights");
            test.succeed();
        } finally {
            server.getPlayerList().remove(player);
            server.getCommands().performPrefixedCommand(source, "forceload remove 64 64");
        }
    }

    private static List<String> hazmatPattern(String part) {
        // validate.py runs from its temporary directory with a snapshot of the pack.
        var path = java.nio.file.Path.of("packs", "solar-radiation", "data", "sr", "recipe",
            "hazmat_" + part + ".json");
        try (var reader = java.nio.file.Files.newBufferedReader(path)) {
            return com.google.gson.JsonParser.parseReader(reader).getAsJsonObject()
                .getAsJsonArray("pattern").asList().stream().map(element -> element.getAsString()).toList();
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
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
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            Item[] plainItems = {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE,
                Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
            var gear = new ItemStack[parts.length];
            var pos = new BlockPos(12, 100, 8);
            level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
            var samples = (Container) level.getBlockEntity(pos);
            for (int i = 0; i < parts.length; i++) {
                var rows = hazmatPattern(parts[i]);
                var pattern = String.join("", rows);
                server.getCommands().performPrefixedCommand(source,
                    "loot replace block 12 100 8 container." + i + " loot sr:custom_armor/hazmat_" + parts[i]);
                // Check iron, copper, mixed ingots, and rejection of unsmelted copper.
                // Skip metal variants for any piece whose pattern contains none.
                for (int metalMode = 0; metalMode < (pattern.indexOf('I') < 0 ? 1 : 4); metalMode++) {
                    for (var sealant : List.of(Items.HONEY_BOTTLE, Items.SLIME_BALL, Items.HONEYCOMB,
                            Items.GLASS_BOTTLE, Items.AIR)) {
                        var ingredients = new ArrayList<ItemStack>();
                        int metalIndex = 0;
                        for (char symbol : pattern.toCharArray()) {
                            ingredients.add(switch (symbol) {
                                case 'L' -> new ItemStack(Items.LEATHER);
                                case 'I' -> new ItemStack(switch (metalMode) {
                                    case 0 -> Items.IRON_INGOT;
                                    case 1 -> Items.COPPER_INGOT;
                                    case 2 -> metalIndex++ % 2 == 0 ? Items.IRON_INGOT : Items.COPPER_INGOT;
                                    default -> Items.RAW_COPPER;
                                });
                                case 'G' -> new ItemStack(Items.GLASS);
                                case 'S' -> sealant == Items.AIR ? ItemStack.EMPTY : new ItemStack(sealant);
                                default -> ItemStack.EMPTY;
                            });
                        }
                        var input = CraftingInput.of(rows.getFirst().length(), rows.size(), ingredients);
                        var matched = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
                        if (metalMode == 3 || (sealant != Items.HONEY_BOTTLE && sealant != Items.SLIME_BALL)) {
                            test.assertTrue(matched.isEmpty(), "Reject invalid metal or sealant for " + parts[i]);
                            continue;
                        }
                        var recipe = matched.orElseThrow();
                        test.assertTrue(recipe.id().identifier().equals(Identifier.parse("sr:hazmat_" + parts[i])),
                            "Expected the hazmat " + parts[i] + " recipe with either metal and sealant");
                        gear[i] = recipe.value().assemble(input);
                        test.assertTrue(ItemStack.isSameItemSameComponents(samples.getItem(i), gear[i]),
                            "Both metals and sealants must produce the same working hazmat " + parts[i]);
                        var remainders = recipe.value().getRemainingItems(input);
                        long bottles = remainders.stream().filter(item -> item.is(Items.GLASS_BOTTLE)).count();
                        long sealantCount = pattern.chars().filter(symbol -> symbol == 'S').count();
                        test.assertTrue(bottles == (sealant == Items.HONEY_BOTTLE ? sealantCount : 0),
                            "Each honey bottle must return a glass bottle; slime leaves none for " + parts[i]);
                        test.assertTrue(remainders.stream().allMatch(item -> item.isEmpty()
                            || (item.is(Items.GLASS_BOTTLE) && item.getCount() == 1)), "Only the empty bottle may remain");
                    }
                }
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
        // Mock players share a scoreboard name; use an isolated real player so parallel
        // visual/armor tests cannot overwrite this test's radiation measurements.
        ServerPlayer player = connectRadbarPlayer(test,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "sr-potion-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(12.5, 100, 12.5);
        for (int y = 102; y <= 104; y++) {
            level.setBlockAndUpdate(new BlockPos(12, y, 12), Blocks.STONE.defaultBlockState());
        }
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
                        server.getPlayerList().remove(player);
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
