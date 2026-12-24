# Gibs and Gunpowder

Minecraft with guns. Comically violent guns.

A Fabric mod for Minecraft Java 26.4.1 with nine guns, grenades, exploding chickens and a lot of blood. Everything is crafted, looted or taken from whoever was shooting at you.

![All ten weapons, from the pistol to the Cluck Cannon](docs/arsenal.png)

## What it adds

- **Nine guns and a hand grenade.** Each gun has its own recoil, clip size and ammo. Reloading is always manual, so count your shots.
- **Gore.** Explosions and close shotgun blasts burst mobs into their own body parts. Blood stains floors and walls, and every kind of mob bleeds something different.
- **Armed pillagers and piglins.** They're rare in a new world and get more common as it gets harder. Watch for the glint on the gun, then move or hide.
- **Night vision goggles.** Three glowing lenses, powered by redstone.
- **Tactical armour.** Black, and exactly as strong as diamond.
- **Loot.** Guns, ammo and gear turn up in the game's own chests. Skeletons and zombies never carry guns, so early caves stay as they were.

| Tactical armour and goggles | Goggles off and on at night |
|---|---|
| ![The armour with and without goggles, and the goggles worn alone](docs/gear.png) | ![The same view in the dark and through the goggles](docs/goggles.png) |

## Install it

You need Minecraft Java 26.4.1, [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer, and [Fabric API](https://modrinth.com/mod/fabric-api).

1. Download the mod from the [latest release](https://github.com/retro-specced/gibs-and-gunpowder/releases/latest).
2. Put the `.jar` file in your `mods` folder, next to Fabric API. In Prism Launcher, use **Add file** on the instance's **Mods** page.

To play with friends, the server and everyone on it need the mod. That hasn't been tested yet, so do say how it goes.

Use a new world or a copy. Opening an older world in 26.4.1 upgrades it for good, and removing the mod later deletes its items from any world that had them.

## Controls

| Key | What it does |
|---|---|
| Left click | Fire |
| Right click | Aim. The sniper rifle uses its scope |
| R | Reload |
| N | Switch the goggles on or off |

You can change R and N under Controls. Your other hand does nothing while you hold a gun, so a shield won't work until you put it away.

## Recipes

Recipes show up in the recipe book as you find the ingredients. Every gun starts with two parts:

- **Gun barrel:** three iron ingots in a column
- **Firing mechanism:** flint, redstone and an iron nugget

| Weapon | Made from | Ammo |
|---|---|---|
| Pistol | Barrel, mechanism, planks | Light rounds |
| Revolver | Barrel, mechanism, 2 gold ingots, leather | Heavy rounds |
| SMG | Barrel, mechanism, 3 iron ingots | Light rounds |
| Pump shotgun | 2 barrels, mechanism, 2 planks | Shells |
| Assault rifle | 2 barrels, mechanism, 3 iron ingots, log | Heavy rounds |
| Sniper rifle | 2 barrels, mechanism, spyglass, 2 diamonds, log | Heavy rounds |
| Gatling gun | 6 barrels, mechanism, iron block, redstone block | Light rounds |
| Rocket launcher | 2 iron blocks, dispenser, mechanism, blaze rod | Rockets |
| Cluck Cannon | Barrel, mechanism, hopper, hay bale, 2 copper ingots | Eggs |
| Hand grenade | Iron ingot, gunpowder, string | None |

| Ammo and gear | Made from |
|---|---|
| 12 light rounds | Copper ingot, gunpowder |
| 8 heavy rounds | Copper ingot, iron nugget, gunpowder |
| 6 shells | Paper, iron nugget, gunpowder |
| 2 rockets | TNT, iron ingot, paper |
| Night vision goggles | 2 copper ingots, leather, 2 glass panes, redstone |
| 2 tactical plating | Diamond, iron ingot, leather, black dye |
| Tactical armour | The usual armour shapes, using plating |

Craft the goggles together with the tactical helmet to attach them. The helmet keeps its enchantments.

## Commands

- `/gore off`, `mild`, `comical` or `ridiculous` sets how bloody your own screen gets.
- `/gibs testroom` opens a sealed room with every weapon and plenty of mobs. It needs cheats. Add `gunmen` or `piglins` for a fight, `dark` or `light` for the lights, `reset` to start over and `leave` to go back.

Everyone's explosions break blocks. Turn off the `mobGriefing` game rule if you don't want mobs' rockets to.

## Build it yourself

You only need Docker. Nothing else is installed on your computer.

```
docker build -t gibs-and-gunpowder-build - < dev/Dockerfile
dev/gradle.sh jar
```

The mod lands in `build/libs/`. To run all the tests, use `dev/client-test.sh`. It plays the real game without opening a window.

## Not tested yet

- Playing with other people over a real connection
- Frame rate on a range of computers

## Ideas for version 2.0

- The Sergeant, a rare pillager captain with a gatling gun
- Two enchantments, one for bouncing bullets and one for extra gore
- Joke advancements
- Body parts you can kick around
- A settings file

## Credits

The sounds are public domain recordings, listed in [CREDITS.md](CREDITS.md). Built with Claude Code.

## Licence

[LGPL-3.0-or-later](LICENSE). You can use, share and change the mod, and put it in modpacks. If you share a changed version, its source has to stay open too. The sound recordings are public domain.

This is a fan-made mod. It isn't made or approved by Mojang or Microsoft.
