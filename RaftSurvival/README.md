# RaftSurvival

RaftSurvival is a standalone Paper plugin that adds an original ocean-survival and raft-building game mode to the server.

It is designed as a separate plugin project inside this repository. It does not modify or replace the existing LifestealCore plugin.

## First playable foundation (0.1.0)

- A dedicated generated ocean world with a stable water surface and no vanilla land, structures, or natural mob spawning.
- A separate starting raft location for every player.
- A starter raft with a supply barrel, raft-plank items, a fishing rod, and fresh water.
- Persistent player profiles for raft coordinates, raft block count, and thirst.
- A thirst loop with configurable drain rate, warnings, and dehydration damage.
- Custom raft-plank placement restricted to each player's building radius.
- Fishing loot with ten original custom fish species and ocean debris resources.
- Admin test command for spawning resources and fish.

## Requirements

- Paper 26.2
- Java 25
- No paid plugins or external runtime dependencies

## Build

From the repository root:

```bash
mvn -B -f RaftSurvival/pom.xml clean package
```

The output is:

```
RaftSurvival/target/RaftSurvival-0.1.0.jar
```

Install that JAR in the server's `plugins/` directory and start the server. Use `/raft start` to enter the ocean survival world.

## Player commands

- `/raft start` – create or return to your starter raft.
- `/raft info` – view your thirst and raft progress.
- `/raft help` – command help.

Admins with `raft.admin` can use `/raft give <player> <item-id> [amount]` to test resources and fish.

## Configuration

The generated `plugins/RaftSurvival/config.yml` controls the ocean world name, sea level, raft spacing, build radius, starting supplies, thirst timing, and fishing debris chance.

## Design note

The plugin uses original names, item descriptions, and fish concepts. It does not include assets, music, copied interface artwork, or proprietary files from the commercial Raft game.
