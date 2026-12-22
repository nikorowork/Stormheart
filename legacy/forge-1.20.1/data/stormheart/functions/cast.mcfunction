scoreboard players set @s sh_lock 4
execute if score @s sh_mode matches 0 unless score @s sh_bolt matches 1.. run function stormheart:cast/bolt
execute if score @s sh_mode matches 1 unless score @s sh_lift matches 1.. run function stormheart:cast/lift
execute if score @s sh_mode matches 2 unless score @s sh_vortex matches 1.. run function stormheart:cast/vortex
