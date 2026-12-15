# FarmSimulator 0.1.1

A fresh Paper 26.2 farming-simulator plugin. This project replaces the previous RaftSurvival gameplay direction on the dedicated feature branch; it does not delete or overwrite existing server worlds.

## First playable stage

### No crafting by design
- Crafting is not part of this simulator stage.
- The personal 2x2 crafting grid cannot accept ingredients or produce an output.
- Crafting tables and 3x3 workbench menus are disabled.
- Anvils, smithing tables, cartography tables, stonecutters, looms, grindstones, furnaces, blast furnaces, smokers and crafters are blocked as well.
- The normal player inventory remains usable. The restrictions apply to crafting slots and manufacturing stations, not to ordinary inventory storage.



### First join
- Creates a persistent farmer profile and allocates a personal farm.
- Gives the player a 5x5 Dirt field (25 blocks), a permanent Wooden Hoe and 100 Coins.
- Opens a short tutorial GUI.
- Each player gets their own plot, stored in `plugins/FarmSimulator/farmers.yml`.

### Soil preparation
- The Wooden Hoe is marked Unbreakable.
- Right-clicking Dirt with the starter hoe changes only the clicked block into Farmland.
- It never tills a 3x3 area.
- Players can only till the 5x5 area assigned to them.

### First crop
- The Shop NPC opens a category GUI with Hoes, Crops & Seeds and Pets.
- The first available product is a pack of 5 White Seeds. The Hoes category explains the starter hoe; Pets are marked as coming soon.
- White Seeds can be planted on the player's Farmland. They grow as vanilla Wheat.
- Fully grown Wheat can be harvested for Wheat and additional White Seeds.

### Sell stand and Coins
- The Crop Buyer NPC opens a selling GUI.
- Players can sell their Wheat for Coins.
- The wallet is saved persistently and the seed shop checks the balance before purchases.

### Admin dashboard
- `/manage` – open the server management GUI (permission `farm.admin`).
- Inspect loaded worlds, online players and installed plugins.
- View FarmSimulator diagnostics and relevant Paper `logs/latest.log` entries.
- Save farmer data and every loaded world; reload only FarmSimulator's config.
- Text commands: `/manage worlds`, `players`, `plugins`, `logs`, `save`, `reload`, `tp <world>`.
- Diagnostics are stored in `plugins/FarmSimulator/logs/diagnostics.log`.
- Management is restricted by `farm.admin`; it does not run arbitrary console commands or manage unrelated plugin configurations.

### Commands
- `/farm` – command help.
- `/farm plot` – teleport to your own field.
- `/farm hub` – teleport to the Shop and Crop Buyer stands.
- `/farm tutorial` – reopen the tutorial.
- `/farm balance` – view your Coins.
- `/farm reload` – reload config (permission `farm.admin`).

## World and data safety

FarmSimulator uses its own configurable world (`farm-world`) and creates it as a flat world when it does not yet exist. If the world already exists, it is loaded without wiping it. No main world, Nether, End, or other plugin world is deleted. Player data is stored in `plugins/FarmSimulator/farmers.yml`.

## Planned next systems
- Potato, carrot and other crop types with their own growth and harvest behavior.
- More seed shop stock, crop prices and sell categories.
- Hoe upgrades, larger plots and farm progression.
- Pets and helpers.
- Rebirths, multipliers and long-term progression.

## Requirements and build
- Paper 26.2
- Java 25
- No external runtime dependencies or paid plugins

Build from the repository root:

```bash
mvn -B -f FarmSimulator/pom.xml clean package
```

Artifact: `FarmSimulator/target/FarmSimulator-0.1.0.jar`
