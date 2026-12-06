# XLuke44's MeeCreeps

Remaster of [McJty's MeeCreeps Mod](https://www.curseforge.com/minecraft/mc-mods/meecreeps) with new content, bugfixes, improvements and various quality-of-life features.

Summon little helpers to build, mine, harvest and collect items, or use the Portal Gun to travel between locations and dimensions. With configurable portals, redstone automation and plenty of destination management options, there's quite a bit more to do than in the original mod.

## Features

### MeeCreeps

Summon MeeCreeps using the Creep Cube and let them handle various tasks for you.

- Build houses and platforms in configurable sizes.
- Flatten areas and prepare terrain.
- Chop down trees, with or without collecting the drops.
- Dig shafts to bedrock, staircases and tunnels.
- Find and mine nearby ores.
- Harvest crops, with the option to replant them.
- Light up dark areas.
- Collect nearby items or have MeeCreeps follow you around.
- Pick up certain movable inventory contents.
- Summon angry MeeCreeps (disabled by default).

The Creep Cube remembers your last task and its settings, making it easy to repeat the same job elsewhere. You can also place the cube in the world and pick it up again later.

### Portal Gun

Travel between locations using linked portals, with support for custom destinations and multiple dimensions.

- Save and manage up to 24 destinations.
- Organise destinations into three rings.
- Mark favourite destinations for quick access.
- Set custom destinations using coordinates or player usernames.
- Travel between dimensions using different transport solutions.
- Switch between Normal and Dual Linked modes.
- Place portals in the air.
- Fast Return to your previous portal entry location.
- Configure automatic portal closing and portal lifetime.
- Close portals created by your Portal Gun.

### Transport Solutions

The Portal Gun uses different cartridges to determine how it travels and how it is refilled.

- **Intradimensional:** Water-based refilling, with travel restricted to the same dimension or configured dimension groups.
- **Interdimensional:** Refilled using Ender Pearls.
- **Extradimensional:** Refilled using Gold Ingots.
- **Hyperdimensional:** Refilled using Redstone.

Each cartridge has its own charge capacity and refill amount, which can be configured.

### Portal Gun Station

Automate portal creation without having to fire the Portal Gun manually.

- Insert a Portal Gun and configure its destination.
- Select saved or custom destinations.
- Configure portal modes and placement options.
- Set portal duration and activation intervals.
- Refill the installed Portal Gun.
- Activate and close portals using redstone.
- Eject the installed Portal Gun when needed.

The Portal Gun Station Controller also allows you to activate and close a bound station remotely.

### Portal Spawners

Create redstone-controlled portal connections.

- Standard Portal Spawners can be configured using a Portal Gun.
- Powering a standard spawner opens its portal, while removing power closes it.
- Linked Portal Spawners come as permanently connected pairs.
- Power either linked spawner to activate the connection.
- Both spawner types support the four transport solution variants.

### Improvements

- Improved portal placement and destination validation.
- Better destination information, including coordinates and dimensions.
- Configurable MeeCreep limits, task behaviour and harvesting speeds.
- Configurable portal lifetimes, cartridge capacities and refill amounts.
- Dimension blacklists and custom dimension groups.
- Optional compatibility with GalaxySpace and Galacticraft.

## Default Controls

### Portal Gun

| Key | Action |
| --- | --- |
| `R` | Toggle air placement |
| `J` | Close all portals |
| `L` | Fast Return |
| `X` | Favourite destination |
| `Insert` | Custom destination |
| `Q` | Saved destinations |
| `C` | Toggle automatic portal closing |
| `M` | Switch Portal Gun mode |
| `Shift + /` | List available dimensions |

### Creep Cube

| Key / Action | Description |
| --- | --- |
| `Right-click` | Select a task |
| `Left-click` | Repeat the last task |
| `Shift + Left-click` | Place or pick up the Creep Cube |
| `Punch MeeCreep` | Remove the targeted MeeCreep |
| `J` | Despawn MeeCreeps summoned by the held cube |
