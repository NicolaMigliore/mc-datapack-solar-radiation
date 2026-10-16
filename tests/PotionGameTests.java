// Server-side integration tests only; this file is not shipped in either pack.
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunctionLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.scores.ScoreAccess;

public class PotionGameTests {
    public static void main(String[] args) throws Exception {
        TestFunctionLoader.registerLoader(register -> register.accept(
            ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("sr_validation:potion_use")),
            PotionGameTests::usePotions));
        net.minecraft.gametest.Main.main(args);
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
