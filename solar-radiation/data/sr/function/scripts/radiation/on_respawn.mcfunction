# Reset again on the new player entity; death counters survive respawning.
function sr:scripts/radiation/reset_after_death
scoreboard players set @s sr_deaths 0
tag @s remove sr_dead
