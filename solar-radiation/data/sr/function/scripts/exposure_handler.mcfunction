#####################################################################
#                                                                   #
#       Author: NicolaMigliore                                      # 
#       Github: NicolaMigliore                                      #
#                                                                   #
# ---------------------------------------------------------------   #
#                         FUNCTION INFO                             #
# ---------------------------------------------------------------   #
#       Check if players are exposed to radiation                   #
#       and update scoreboard.                                      #
#                                                                   #
#####################################################################
# Reset player current shelter thickness
scoreboard players set @s sr_cur_cover_thickness 0
tag @s remove not_covered
execute at @s unless dimension minecraft:overworld run return 0

# Start at the first block above a standing player's head. Track the same block
# Y as the ray position, and never inspect positions above the build ceiling.
execute store result score @s sr_raycast run data get entity @s Pos[1] 1
scoreboard players add @s sr_raycast 2
execute at @s align xyz positioned ~ ~2 ~ if score @s sr_raycast < $_sr_world_height sr_int run function sr:scripts/raycast

# If minimum cover thickess is matched, add tag
execute if score @s sr_cur_cover_thickness >= $_min_shelter sr_int run tag @s remove not_covered
execute if score @s sr_cur_cover_thickness < $_min_shelter sr_int run tag @s add not_covered
