#####################################################################
#                                                                   #
#       Author: NicolaMigliore                                      # 
#       Github: NicolaMigliore                                      #
#                                                                   #
# ---------------------------------------------------------------   #
#                         FUNCTION INFO                             #
# ---------------------------------------------------------------   #
#       Script triggers itself and checks                           #
#       the block above the triggering position,                    #
#       effectively checking one block higher every "loop".         #
#                                                                   #
#####################################################################
# sr_raycast is the Y coordinate of the block at the current execution position.
scoreboard players set @s sr_found_cover 0

# The vanilla air tag includes air, cave_air, and void_air.
execute unless block ~ ~ ~ #minecraft:air unless block ~ ~ ~ #minecraft:leaves unless block ~ ~ ~ #minecraft:impermeable run scoreboard players set @s sr_found_cover 1
# Tinted glass still counts as shielding.
execute if block ~ ~ ~ minecraft:tinted_glass run scoreboard players set @s sr_found_cover 1

execute if score @s sr_found_cover matches 1 run scoreboard players add @s sr_cur_cover_thickness 1

# Y=320 is still the vanilla Overworld's exclusive build ceiling in 26.3.
# Stop at the last valid block (319), or once enough shielding has been found.
scoreboard players add @s sr_raycast 1
execute positioned ~ ~1 ~ unless score @s sr_cur_cover_thickness >= $_min_shelter sr_int if score @s sr_raycast < $_sr_world_height sr_int run function sr:scripts/raycast
