execute unless score @s sh_lift matches 1.. run title @s actionbar [{"text":"✦ Взлёт   ","color":"gold","italic":false},{"text":"ПКМ","color":"white","italic":false},{"text":"   •   Shift + ПКМ → Вихрь","color":"gray","italic":false}]
execute if score @s sh_lift matches 1.. run scoreboard players operation @s sh_sec = @s sh_lift
execute if score @s sh_lift matches 1.. run scoreboard players add @s sh_sec 19
execute if score @s sh_lift matches 1.. run scoreboard players operation @s sh_sec /= #second sh_sec
execute if score @s sh_lift matches 1.. run title @s actionbar [{"text":"✦ Взлёт   ","color":"gold","italic":false},{"score":{"name":"@s","objective":"sh_sec"},"color":"yellow"},{"text":" с","color":"yellow","italic":false},{"text":"   •   Shift + ПКМ → Вихрь","color":"gray","italic":false}]
