execute unless score @s sh_vortex matches 1.. run title @s actionbar [{"text":"✦ Вихрь   ","color":"light_purple","italic":false},{"text":"ПКМ","color":"white","italic":false},{"text":"   •   Shift + ПКМ → Разряд","color":"gray","italic":false}]
execute if score @s sh_vortex matches 1.. run scoreboard players operation @s sh_sec = @s sh_vortex
execute if score @s sh_vortex matches 1.. run scoreboard players add @s sh_sec 19
execute if score @s sh_vortex matches 1.. run scoreboard players operation @s sh_sec /= #second sh_sec
execute if score @s sh_vortex matches 1.. run title @s actionbar [{"text":"✦ Вихрь   ","color":"light_purple","italic":false},{"score":{"name":"@s","objective":"sh_sec"},"color":"yellow"},{"text":" с","color":"yellow","italic":false},{"text":"   •   Shift + ПКМ → Разряд","color":"gray","italic":false}]
