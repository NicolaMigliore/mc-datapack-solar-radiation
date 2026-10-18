# Keep exactly one Solar Radiation post effect; leave other packs' effects alone.
# Reapplying an existing effect is a no-op, so reconnects need no cached tags.
execute unless score @s sr_rad_levels matches 10..29 run posteffect remove @s sr:radiation_1
execute unless score @s sr_rad_levels matches 30..59 run posteffect remove @s sr:radiation_2
execute unless score @s sr_rad_levels matches 60..89 run posteffect remove @s sr:radiation_3
execute unless score @s sr_rad_levels matches 90..119 run posteffect remove @s sr:radiation_4
execute unless score @s sr_rad_levels matches 120..179 run posteffect remove @s sr:radiation_5
execute unless score @s sr_rad_levels matches 180.. run posteffect remove @s sr:radiation_6
execute if score @s sr_rad_levels matches 10..29 run posteffect add @s sr:radiation_1
execute if score @s sr_rad_levels matches 30..59 run posteffect add @s sr:radiation_2
execute if score @s sr_rad_levels matches 60..89 run posteffect add @s sr:radiation_3
execute if score @s sr_rad_levels matches 90..119 run posteffect add @s sr:radiation_4
execute if score @s sr_rad_levels matches 120..179 run posteffect add @s sr:radiation_5
execute if score @s sr_rad_levels matches 180.. run posteffect add @s sr:radiation_6
