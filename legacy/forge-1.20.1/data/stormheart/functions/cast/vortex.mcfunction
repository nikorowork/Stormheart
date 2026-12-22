scoreboard players set @s sh_vortex 300
execute if score @s sh_master matches 1 run scoreboard players set @s sh_vortex 240
advancement grant @s only stormheart:master vortex
scoreboard players set @s sh_wind 80
effect give @s minecraft:resistance 4 1 true
effect give @s minecraft:regeneration 4 1 true
playsound minecraft:block.beacon.power_select player @a[distance=..28] ~ ~ ~ 0.8 0.72
function stormheart:pulse
