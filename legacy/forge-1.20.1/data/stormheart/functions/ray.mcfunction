scoreboard players remove @s sh_step 1
particle minecraft:dust 0.28 0.86 1 0.78 ~ ~ ~ 0 0 0 0 1 normal
particle minecraft:electric_spark ~ ~ ~ 0.09 0.09 0.09 0.012 1 normal
execute unless block ~ ~ ~ #stormheart:passable run scoreboard players set @s sh_step 0
execute if block ~ ~ ~ #stormheart:passable if entity @e[type=#stormheart:enemies,distance=..1.45,sort=nearest,limit=1] run function stormheart:hit
execute if score @s sh_step matches 1.. positioned ^ ^ ^0.5 run function stormheart:ray
