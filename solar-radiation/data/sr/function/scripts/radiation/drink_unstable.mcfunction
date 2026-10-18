# Drinking unfinished copper solution adds a dose of radiation.
scoreboard players add @s sr_rad_levels 30
execute if score @s sr_rad_levels > $_sr_max_rad_level sr_int run scoreboard players operation @s sr_rad_levels = $_sr_max_rad_level sr_int

# Allow the next bottle to trigger the same consumption reward.
advancement revoke @s only sr:solar_radiation/drink_unstable_check

function sr:scripts/radiation/update_visuals
