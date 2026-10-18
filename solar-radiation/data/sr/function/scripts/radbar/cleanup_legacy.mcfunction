# Remove only the four IDs and bookkeeping used by the old implementation.
bossbar remove minecraft:bossbar1
bossbar remove minecraft:bossbar2
bossbar remove minecraft:bossbar3
bossbar remove minecraft:bossbar4
scoreboard objectives remove bossbar
scoreboard objectives remove sr_radbar_left
scoreboard players reset $_sr_max_player_count sr_int
tag @a remove user
