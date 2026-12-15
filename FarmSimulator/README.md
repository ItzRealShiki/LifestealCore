# FarmSimulator 0.1.4

A Paper farming simulator built around a simple first gameplay loop. Each player has a persistent personal farm world. The first stage focuses only on Wheat: prepare the land, plant White Seeds, wait for the crop, harvest and sell it.

## First gameplay stage

### Your personal farm
- A separate, persistent flat world is created for each player.
- The world includes decorated groves, flower meadows, heathland, a pond, a decorated market plaza and a path to the field.
- The Shop and Crop Buyer are separate Villagers in each player's world.
- Every player starts with a 5x5 Dirt field, a permanent Wooden Hoe and 100 Coins.
- Existing worlds and player data are not wiped. New landscape decoration is added with a version marker.

### Wheat only
- The Wooden Hoe converts exactly one Dirt block into Farmland per click.
- All 25 blocks must be prepared before the first planting loop is ready.
- The Shop sells White Seeds. No other crop seeds or crop products are part of the starter progression.
- White Seeds plant Wheat. Wheat grows in real time; the default is 12 seconds.
- Fully grown Wheat can be harvested for Wheat and additional White Seeds.
- The Crop Buyer sells Wheat for Coins. The wallet and crop timers are saved persistently.

### Clean GUIs
- The market menu keeps Hoes, Crops & Seeds and Pets categories visible.
- The starter shop contains White Seeds only. The Wooden Hoe is already unlocked and Pets are marked as coming soon.
- The sell menu shows Wheat only, with the current amount, price and a Sell All Wheat action.
- Menus use a consistent framed layout and English labels.

### No crafting by design
- The player's 2x2 crafting grid cannot accept ingredients or produce an output.
- Crafting tables and workstations are blocked server-wide, including furnaces, anvils, smithing, cartography, stonecutters, looms, grindstones and crafters.
- Normal inventory storage remains usable. Items already in crafting slots can still be removed.

## Commands
- `/farm` – command help.
- `/farm plot` – teleport to your own field.
- `/farm hub` – teleport to your Shop and Crop Buyer.
- `/farm tutorial` – reopen the tutorial.
- `/farm balance` – view your Coins.
- `/farm give <item> [amount] [player]` – give items (permission `farm.admin`).
- `/farm reload` – reload config (permission `farm.admin`).
- `/manage` – open the GUI-only administration dashboard (permission `farm.admin`).

The give command supports custom items `white_seeds` and `wooden_hoe`, plus valid Bukkit item materials such as `WHEAT`.

## Administration
The `/manage` GUI contains overview, worlds, players, plugins, logs, save and config reload. It can teleport to loaded farm worlds and inspect diagnostics. It does not expose arbitrary console commands or manage unrelated plugin configurations.

## Requirements and build
- Paper 26.2
- Java 25
- No external runtime dependencies or paid plugins

Build from the repository root:

```
mvn -B -f FarmSimulator/pom.xml clean package
```

Artifact: `FarmSimulator/target/FarmSimulator-0.1.4.jar`
