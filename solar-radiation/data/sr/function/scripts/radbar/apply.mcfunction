# Create on demand, including recovery if an administrator removed the bar.
$execute store success score $sr_bar_exists sr_boolean run bossbar get sr:radiation/$(a)_$(b)_$(c)_$(d) max
execute if score $sr_bar_exists sr_boolean matches 0 run function sr:scripts/radbar/create with storage sr:radbar args
# Binding only @s prevents values or visibility from leaking between players.
$bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) players @s
# Compare with the last displayed value before publishing the new one.
$execute store result score $sr_previous_radiation sr_int run bossbar get sr:radiation/$(a)_$(b)_$(c)_$(d) value
$execute if score @s sr_rad_levels > $sr_previous_radiation sr_int run bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) name {"translate":"text.sr.radbar.1","fallback":"☢ Radiation Levels ☢ ↑ Rising","color":"green"}
$execute if score @s sr_rad_levels = $sr_previous_radiation sr_int run bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) name {"translate":"text.sr.radbar.2","fallback":"☢ Radiation Levels ☢","color":"green"}
$execute if score @s sr_rad_levels < $sr_previous_radiation sr_int run bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) name {"translate":"text.sr.radbar.3","fallback":"☢ Radiation Levels ☢ ↓ Recovering","color":"green"}
$execute store result bossbar sr:radiation/$(a)_$(b)_$(c)_$(d) value run scoreboard players get @s sr_rad_levels
$execute if score @s sr_rad_levels matches 1.. unless entity @s[tag=sr_dead] run bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) visible true
$execute unless score @s sr_rad_levels matches 1.. run bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) visible false
$execute if entity @s[tag=sr_dead] run bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) visible false
