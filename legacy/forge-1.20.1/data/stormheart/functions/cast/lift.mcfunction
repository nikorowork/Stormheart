scoreboard players set @s sh_lift 200
execute if score @s sh_master matches 1 run scoreboard players set @s sh_lift 160
advancement grant @s only stormheart:master lift
playsound minecraft:entity.firework_rocket.launch player @a[distance=..28] ~ ~ ~ 0.8 1.35
effect give @s minecraft:levitation 1 5 true
effect give @s minecraft:slow_falling 6 0 true
effect give @s minecraft:speed 5 1 true
particle minecraft:cloud ~ ~0.2 ~ 0.35 0.1 0.35 0.08 30 normal
particle minecraft:dust 1 0.7 0.19 1 ~1.15 ~0.20 ~0.00 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~1.11 ~0.27 ~0.30 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~1.00 ~0.35 ~0.57 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.81 ~0.42 ~0.81 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.58 ~0.49 ~1.00 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.30 ~0.56 ~1.11 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.00 ~0.64 ~1.15 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.30 ~0.71 ~1.11 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.57 ~0.78 ~1.00 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.81 ~0.86 ~0.81 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-1.00 ~0.93 ~0.57 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-1.11 ~1.00 ~0.30 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-1.15 ~1.07 ~0.00 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-1.11 ~1.15 ~-0.30 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-1.00 ~1.22 ~-0.57 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.81 ~1.29 ~-0.81 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.58 ~1.37 ~-1.00 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.30 ~1.44 ~-1.11 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~-0.00 ~1.51 ~-1.15 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.30 ~1.59 ~-1.11 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.58 ~1.66 ~-1.00 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~0.81 ~1.73 ~-0.81 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~1.00 ~1.80 ~-0.58 0 0 0 0 1 normal
particle minecraft:dust 1 0.7 0.19 1 ~1.11 ~1.88 ~-0.30 0 0 0 0 1 normal
