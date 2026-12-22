scoreboard players remove @a[scores={sh_bolt=1..}] sh_bolt 1
scoreboard players remove @a[scores={sh_lift=1..}] sh_lift 1
scoreboard players remove @a[scores={sh_vortex=1..}] sh_vortex 1
scoreboard players remove @a[scores={sh_lock=1..}] sh_lock 1
scoreboard players remove @a[scores={sh_wind=1..}] sh_wind 1
execute as @a[scores={sh_wind=1..},gamemode=!spectator] at @s run function stormheart:wind
execute as @a[gamemode=!spectator,predicate=stormheart:held] at @s run function stormheart:held
scoreboard players reset @a[scores={sh_use=1..}] sh_use
