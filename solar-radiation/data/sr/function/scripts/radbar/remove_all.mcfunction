# Each entry is removed from storage after removing its bar.
execute if data storage sr:radbar players[0] run function sr:scripts/radbar/remove_bar with storage sr:radbar players[0]
data remove storage sr:radbar players[0]
execute if data storage sr:radbar players[0] run function sr:scripts/radbar/remove_all
