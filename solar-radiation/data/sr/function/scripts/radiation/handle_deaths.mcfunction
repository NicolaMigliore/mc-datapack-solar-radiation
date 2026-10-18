# @a includes players on the death screen; @e only selects living players.
execute as @a[scores={sr_deaths=1..},tag=!sr_dead] run function sr:scripts/radiation/on_death
execute as @e[type=minecraft:player,scores={sr_deaths=1..}] run function sr:scripts/radiation/on_respawn
