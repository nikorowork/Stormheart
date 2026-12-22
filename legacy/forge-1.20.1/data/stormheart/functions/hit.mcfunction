scoreboard players set @s sh_step 0
playsound minecraft:entity.lightning_bolt.impact player @a[distance=..28] ~ ~ ~ 0.42 1.8
tag @e[type=#stormheart:enemies,distance=..1.45,sort=nearest,limit=1] add sh_arc
execute at @e[tag=sh_arc,distance=..7] run particle minecraft:electric_spark ~ ~1 ~ 0.23 0.47 0.23 0.16 10 normal
damage @e[tag=sh_arc,tag=!sh_done,distance=..7,limit=1] 9 minecraft:magic by @s
tag @e[tag=sh_arc,distance=..7] add sh_done
execute if entity @e[type=#stormheart:enemies,tag=!sh_arc,distance=..5.5,sort=nearest,limit=1] run function stormheart:arc
execute if entity @e[type=#stormheart:enemies,tag=!sh_arc,distance=..5.5,sort=nearest,limit=1] run function stormheart:arc
effect give @e[tag=sh_arc,distance=..7] minecraft:glowing 2 0 true
tag @e[tag=sh_arc,distance=..7] remove sh_done
tag @e[tag=sh_arc,distance=..7] remove sh_arc
