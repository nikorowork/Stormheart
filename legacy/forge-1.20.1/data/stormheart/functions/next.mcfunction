scoreboard players add @s sh_mode 1
execute if score @s sh_mode matches 3.. run scoreboard players set @s sh_mode 0
scoreboard players set @s sh_lock 6
playsound minecraft:block.amethyst_block.chime player @a[distance=..28] ~ ~ ~ 0.8 1.6
