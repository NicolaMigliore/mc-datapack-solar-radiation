# Recognize worn hazmat pieces through item components.
scoreboard players set @s sr_damage_equipment 0
execute if score $is_day sr_boolean matches 1 run scoreboard players set @s sr_damage_equipment 1

# Apply the existing exposure wear to each genuine hazmat piece.
execute if items entity @s armor.head minecraft:chainmail_helmet[minecraft:item_model="sr:hazmat_helmet"] run item modify entity @s armor.head sr:damage_hazmat_helmet
execute if items entity @s armor.chest minecraft:chainmail_chestplate[minecraft:item_model="sr:hazmat_chestplate"] run item modify entity @s armor.chest sr:damage_hazmat_chestplate
execute if items entity @s armor.legs minecraft:chainmail_leggings[minecraft:item_model="sr:hazmat_leggings"] run item modify entity @s armor.legs sr:damage_hazmat_leggings
execute if items entity @s armor.feet minecraft:chainmail_boots[minecraft:item_model="sr:hazmat_boots"] run item modify entity @s armor.feet sr:damage_hazmat_boots

# Recheck after wear so a piece removed by breakage stops protection now.
tag @s remove sr_has_equipment
execute if predicate sr:equipment/full_hazmat run tag @s add sr_has_equipment
