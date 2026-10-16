# Clear contamination for mobs that gain the luck effect
execute as @e[type=#sr:radiation_vulnerable,predicate=sr:effect/luck] run function sr:scripts/rad_decont/decont_mob
