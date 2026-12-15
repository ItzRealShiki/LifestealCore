# RaftSurvival

RaftSurvival is a standalone Paper plugin for cooperative ocean survival and raft building. It is maintained separately inside this repository and does not replace LifestealCore.

## Current release: 0.4.0

- Endless generated ocean with a varied seabed: sand, gravel, clay, mud, stone and deep layers.
- The lowest world layer is a continuous deepslate floor instead of bedrock. Paper's separate bedrock-generation stage is overridden, and player breaking of the bottom layer is blocked.
- A one-time full-server world reset helper, designed to run while the server is shut down.
- Persistent player profiles with individual thirst and hunger.
- Ten original custom fish species, fishing, floating salvage and drift-net collection.
- Crafting GUI, raft planks, railings, storage, lanterns, water purifier and grill.
- Salt-water collection and purification; cooked fish restores hunger.
- Cooperative teams sharing the raft, build area and salvage pool.
- Starter barrel inventory is written to a block-state snapshot, verified after update and marked with block persistent data.
- Existing empty starter barrels can be repaired with `/manage barrel <player>`.
- `/manage` admin dashboard for server overview, loaded worlds, online players, installed plugins, RaftSurvival controls, saving and diagnostics.

## Important: one-time reset of ALL server worlds

This version deliberately performs the full reset offline. Bukkit/Paper has already loaded the main world before a plugin's `onEnable` runs, so deleting every world folder from inside a running plugin is unsafe.

1. Back up the entire server folder first. This operation is destructive and does not make a backup for you.
2. Install this JAR in `plugins/` and start the server once. RaftSurvival creates the reset helper files and stays disabled until the reset is completed.
3. Stop Paper completely.
4. Run `plugins/RaftSurvival/reset-all-worlds-once.bat`.
5. Confirm by typing `SERVER IS STOPPED`, then `DELETE ALL WORLDS`.
6. Start Paper again.

The script finds directories containing Minecraft `level.dat` files throughout the server directory, including the main world, Nether, End and additional worlds created by plugins or multiworld managers. It deletes those world directories and clears RaftSurvival's own player/team data. It keeps plugins, configuration files, server.properties, permissions and logs. Paper recreates its default worlds on the next start, and RaftSurvival creates its ocean world with the new generator.

The marker `plugins/RaftSurvival/all-worlds-reset-0.4.0.done` prevents the reset from running again. Later restarts will not delete worlds. The helper also asks for two exact confirmations and refuses to write the completion marker if deletion fails.

## Manage dashboard

Only players or console senders with `raft.admin` can use management commands. The permission defaults to operators.

- `/manage` – open the dashboard.
- The dashboard can view loaded worlds, online players, installed plugins and plugin diagnostic entries.
- It can toggle RaftSurvival hunger, thirst and salvage systems; reload the RaftSurvival config; save profiles, teams and loaded worlds.
- `/manage logs` – show recent RaftSurvival warnings/errors and stack traces.
- `/manage barrel <player>` – inspect and repair an empty starter barrel without overwriting a non-empty inventory.
- `/manage worlds`, `/manage players`, `/manage plugins` – text views for console.
- `/manage tp <world>` – teleport an admin to a loaded world spawn.

The dashboard is a safe server overview and RaftSurvival control panel. It does not execute arbitrary console commands or change the configuration of unrelated plugins.

Diagnostic entries are stored at `plugins/RaftSurvival/logs/diagnostics.log`. The plugin writes warnings and errors from its own logger, including stack traces.

## Player commands

- `/raft start` – Create your raft or return to your team's shared raft.
- `/raft info` – View thirst, hunger, raft progress and team.
- `/raft craft` – Open the crafting interface.
- `/raft invite <player>` – Invite an online player (raft owner only).
- `/raft accept` – Accept your pending invite.
- `/raft team` – List team members.
- `/raft leave` – Leave your team or disband your own team.

Admins with `raft.admin` can use `/raft give <player> <item-id> [amount]` to test resources, stations and fish.

## Requirements

- Paper 26.2
- Java 25
- No paid plugins or external runtime dependencies

## Build

From the repository root:

```bash
mvn -B -f RaftSurvival/pom.xml clean package
```

The output is `RaftSurvival/target/RaftSurvival-0.4.0.jar`.

## Design note

The plugin uses original item names, descriptions and fish concepts. It does not include assets, music, copied interface artwork or proprietary files from the commercial Raft game.
