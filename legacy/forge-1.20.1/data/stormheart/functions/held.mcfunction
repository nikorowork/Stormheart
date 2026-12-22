execute unless score @s sh_mode matches 0..2 run scoreboard players set @s sh_mode 0
execute if score @s sh_use matches 1.. unless score @s sh_lock matches 1.. run function stormheart:use
execute if score @s sh_mode matches 0 run function stormheart:hud/bolt
execute if score @s sh_mode matches 1 run function stormheart:hud/lift
execute if score @s sh_mode matches 2 run function stormheart:hud/vortex
