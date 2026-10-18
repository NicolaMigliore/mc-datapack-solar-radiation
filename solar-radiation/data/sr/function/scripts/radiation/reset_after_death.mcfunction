# Clear radiation state without awarding a cure advancement or resetting progress.
scoreboard players set @s sr_rad_levels 0
tag @s remove sr_is_radiated
tag @s remove not_covered
tag @s remove sr_has_equipment
tag @s remove sr_rad_level_0
tag @s remove sr_rad_level_1
tag @s remove sr_rad_level_2
tag @s remove sr_rad_level_3
tag @s remove sr_rad_level_4
tag @s remove sr_rad_level_5
tag @s remove sr_rad_level_6

# Remove the status effect types applied by radiation.
effect clear @s minecraft:slowness
effect clear @s minecraft:glowing
effect clear @s minecraft:mining_fatigue
effect clear @s minecraft:hunger
effect clear @s minecraft:nausea
effect clear @s minecraft:poison
effect clear @s minecraft:wither

function sr:scripts/radiation/clear_visuals
function sr:scripts/radbar/update
