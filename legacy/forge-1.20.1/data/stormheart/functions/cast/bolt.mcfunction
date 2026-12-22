scoreboard players set @s sh_bolt 60
execute if score @s sh_master matches 1 run scoreboard players set @s sh_bolt 48
advancement grant @s only stormheart:master bolt
scoreboard players set @s sh_step 40
playsound minecraft:item.trident.throw player @a[distance=..28] ~ ~ ~ 0.8 1.5
execute anchored eyes positioned ^ ^ ^0.3 anchored feet run function stormheart:ray
