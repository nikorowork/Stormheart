tag @e[type=#stormheart:enemies,tag=!sh_arc,distance=..5.5,sort=nearest,limit=1] add sh_arc
execute at @e[tag=sh_arc,distance=..7] run particle minecraft:electric_spark ~ ~1 ~ 0.23 0.47 0.23 0.16 10 normal
damage @e[tag=sh_arc,tag=!sh_done,distance=..7,limit=1] 5 minecraft:magic by @s
tag @e[tag=sh_arc,distance=..7] add sh_done
