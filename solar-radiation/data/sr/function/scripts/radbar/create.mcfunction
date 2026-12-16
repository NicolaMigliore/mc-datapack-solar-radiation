$bossbar add sr:radiation/$(a)_$(b)_$(c)_$(d) {"translate":"text.sr.radbar.2","fallback":"☢ Radiation Levels ☢","color":"green"}
$bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) max 180
$bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) style notched_6
$bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) color green
$bossbar set sr:radiation/$(a)_$(b)_$(c)_$(d) visible false
# A new bar has no previous reading; start with the current level as its baseline.
$execute store result bossbar sr:radiation/$(a)_$(b)_$(c)_$(d) value run scoreboard players get @s sr_rad_levels
# Retain a registry so uninstall also removes bars belonging to offline players.
execute unless data storage sr:radbar players run data modify storage sr:radbar players set value []
$execute unless data storage sr:radbar players[{a:$(a),b:$(b),c:$(c),d:$(d)}] run data modify storage sr:radbar players append value {a:$(a),b:$(b),c:$(c),d:$(d)}
