# Resolve a stable, namespaced bar ID from this player's UUID.
scoreboard players add @s sr_rad_levels 0
data modify storage sr:radbar context.uuid set from entity @s UUID
data modify storage sr:radbar args.a set from storage sr:radbar context.uuid[0]
data modify storage sr:radbar args.b set from storage sr:radbar context.uuid[1]
data modify storage sr:radbar args.c set from storage sr:radbar context.uuid[2]
data modify storage sr:radbar args.d set from storage sr:radbar context.uuid[3]
function sr:scripts/radbar/apply with storage sr:radbar args
