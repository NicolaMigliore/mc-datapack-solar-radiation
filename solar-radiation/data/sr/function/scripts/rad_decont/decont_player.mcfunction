effect clear @s minecraft:luck
effect clear @s minecraft:glowing
scoreboard players set @s sr_rad_levels 0
tag @s remove sr_is_radiated
advancement revoke @s only sr:solar_radiation/decont_player_check

# Clear the visual immediately when the cure is consumed.
function sr:scripts/radiation/clear_visuals
