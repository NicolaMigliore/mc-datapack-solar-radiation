# Remove this pack's registered bars, including owners who are offline.
execute if data storage sr:radbar players[0] run function sr:scripts/radbar/remove_all
function sr:scripts/radbar/cleanup_legacy
data remove storage sr:radbar players
data remove storage sr:radbar context
data remove storage sr:radbar args
scoreboard players reset $sr_bar_exists sr_boolean
scoreboard players reset $sr_previous_radiation sr_int
