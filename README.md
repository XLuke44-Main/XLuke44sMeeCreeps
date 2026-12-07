# XLuke44's MeeCreeps

Remaster of [McJty's MeeCreeps Mod](https://www.curseforge.com/minecraft/mc-mods/meecreeps), featuring new content, bug fixes, improvements and various quality-of-life features.

MeeCreeps gives you two tools to make life in Minecraft a little easier: the Creep Cube, which summons small helpers to take care of jobs around your world, and the Portal Gun, which lets you connect different locations and travel between them.

## MeeCreeps

MeeCreeps are small workers that can help you with all sorts of tasks. Summon one using a Creep Cube, select what you want it to do and let it get on with the job. Once the task is complete, the MeeCreep disappears.

Available tasks depend on the block you're interacting with. Some tasks also offer additional options, such as choosing the size of a building or the direction in which you want to dig.

### Available tasks

- **Building:** Build houses and platforms, or flatten an area to prepare the terrain.
- **Digging:** Dig shafts down to bedrock, create staircases or excavate 3×3 tunnels.
- **Mining:** Search for and mine nearby ores.
- **Tree chopping:** Cut down trees, with the option to collect their drops.
- **Harvesting:** Harvest crops, either with or without replanting them.
- **Lighting:** Place torches or follow you around while lighting up the surrounding area.
- **Item collection:** Pick up nearby dropped items or follow you and collect items along the way.

## Creep Cubes

The Creep Cube remembers the last task you selected, along with any additional options you chose. This makes it easy to send another MeeCreep to perform the same job elsewhere without having to configure everything again.

You can also place Creep Cubes in the world and pick them up later. Each cube has its own identity and tracks the MeeCreeps it summons, allowing you to manage multiple cubes independently.

By default, each cube can have up to **four active MeeCreeps** at a time. This limit is counted per cube instead of per player and can be changed in the configuration.

There's also a **Mini Creep Cube**, which summons a smaller version of the MeeCreep.

## Portal Lighting

All portals now emit light

## Portal Gun

The Portal Gun lets you create connections between different locations in the world. Choose a destination, fire the gun and its projectile will establish a portal connection to your selected location.

### Destinations

You can save up to **24 destinations per portal gun**, arranged into three rings of eight slots each.

Press `Q` to open the destination wheel. From there, you can select a saved destination, save a new one or mark a location as your favourite for quick access.

You can also enter custom destinations using coordinates or the username of an online player.

Press `Insert` to open the custom destination editor. Coordinates can be entered in the following formats:

```text
X;Y;Z
X;Y;Z;DIMID
X;Y;Z;DIRECTION
X;Y;Z;DIRECTION;DIMID
```

The direction is optional and can be `U`, `D`, `W`, `E`, `N` or `S`. When a dimension isn't specified, the current dimension is used.

Online player usernames can also be entered as destinations. Press `Tab` to cycle through matching players who are currently online.

### Portal modes

The Portal Gun has two operating modes:

**Normal Mode**

Fire the gun towards your selected destination. The resulting portal connects the location where the projectile lands to the destination you've chosen.

**Dual Linked Mode**

Instead of selecting a saved destination, you choose both ends of the connection yourself. Fire once at the first location and again at the second to link them together.

Press `M` to switch between the two modes.

### Other features

The Portal Gun also includes several additional features:

- **Air placement:** Place portals without needing a suitable solid surface.
- **Favourite destinations:** Quickly travel to your selected favourite by pressing `X`.
- **Fast Return:** Return to your previous portal entry location.
- **Automatic closing:** Toggle automatic portal closing on or off.
- **Close portals:** Manually close all portals created by the Portal Gun you're holding.

## Transport Solutions

The Portal Gun uses different Transport Solutions to determine which dimensions it can reach. Each solution has its own refill material, charge capacity and refill amount.

| Transport Solution | Refill material | Travel |
| --- | --- | --- |
| Intradimensional | Water | Within the same dimension or a configured dimension group |
| Interdimensional | Ender Pearls | Between dimensions |
| Extradimensional | Gold Ingots | Between dimensions |
| Hyperdimensional | Redstone | Between dimensions |

The Intradimensional solution is intended for travelling within a single dimension or between dimensions belonging to the same configured group. The other three solutions allow travel between dimensions.

Access to individual dimensions can be restricted using the dimension blacklist. Charge capacities and refill amounts can also be adjusted separately for each solution.

## Portal Automation

### Portal Gun Station

The Portal Gun Station allows you to automate portal creation without having to fire the Portal Gun yourself.

Insert Portal Gun into the station and use its interface to configure a connection. You can choose a saved destination or enter custom coordinates, change the Portal Gun's mode, rename it or adjust its settings.

You can also configure an activation interval, which determines how long the station waits after the current portal closes before attempting to establish another connection.

Frequency controls Portal Gun Station's Native Dual Link mode. When this mode is active, two portals opened at the same frequency will connect to each other.

The station can open and close portals manually, activate them at configured intervals or be triggered by a redstone impulse.

It can also automatically recharge the installed Portal Gun, provided you supply the appropriate refill material.

### Portal Gun Station Controller

The Portal Gun Station Controller lets you operate a Portal Gun Station remotely.

To bind it, sneak and interact with a Portal Gun Station while holding the controller. Once bound, you can use it to request portal activation or close an active connection without returning to the station.

When requesting activation, the controller uses the location you're looking at as the destination.

### Portal Spawners

Portal Spawners let you create portal connections that open and close in response to redstone signals.

There are two types:

- **Standard Portal Spawners:** Configure one using a Portal Gun and its selected destination. Powering the spawner opens the portal, while removing the redstone signal closes it.
- **Linked Portal Spawners:** Place these as a pair to connect two locations. Power either spawner to open the connection, and remove the signal to close it.

Both types are available in all four Transport Solution variants, allowing you to build connections within or between dimensions depending on the solution you're using.

## Configuration

The configuration file is generated at:

`config/meecreeps.cfg`

It includes settings for MeeCreep limits, Creep Cube usage, individual task permissions, harvesting behaviour, portal lifetimes, Transport Solution charge capacities and dimension restrictions.

- `maxMeecreepsPerCube`: Maximum number of active MeeCreeps per Creep Cube. Default: `4`. Set to `-1` for unlimited.
- `meeCreepBoxMaxUsage`: Maximum number of uses for an individual Creep Cube. Default: `-1` for unlimited.
- `portalTimeout`: Time before a portal closes, measured in ticks.
- `portalTimeoutAfterEntry`: Time before a portal closes after an entity travels through it, measured in ticks.
- `DimensionBlacklist`: Dimensions that cannot be accessed using portal travel and in which portal travel is disabled.
- `EnableGalaxySpaceSupport` and `EnableGalactiCraftSupport`: Optional compatibility settings for dimension groups.

Each Transport Solution also has separate `MaxCharge` and `RefillAmount` settings. Individual MeeCreep tasks can be enabled or disabled through the permission configuration.

## Default Controls

### Portal Gun

| Key | Action |
| --- | --- |
| `R` | Toggle air placement |
| `J` | Close all portals |
| `L` | Fast Return |
| `X` | Favourite destination |
| `Insert` | Open custom destination editor |
| `Q` | Open saved destinations |
| `C` | Toggle automatic portal closing |
| `M` | Switch Portal Gun mode |
| `Shift + /` | List available dimensions |

Press `X` while the destination wheel is open to mark or unmark the selected destination as a favourite.
When the destination wheel is closed, press `X` to fire the Portal Gun with your favourite destination set as the target.

### Creep Cube

| Interaction | Action |
| --- | --- |
| `Right-click` a solid block | Open task selection |
| `Left-click` a solid block | Repeat the last task |
| `Shift + click` a solid block | Place the Creep Cube |
| `Shift + click` a placed cube | Pick up the Creep Cube |
| `Left-click` a MeeCreep while holding its cube | Remove that MeeCreep |
| `J` | Despawn all MeeCreeps summoned by the held cube |

### Migration

You can migrate an existing world from the original MeeCreeps mod by simply replacing its JAR file in your `mods` folder with this mod's JAR file.

**Important:** This is a **one-way** migration. Reverting to the original mod or removing this mod entirely may cause world corruption, as blocks and other content introduced by this fork may no longer be correctly recognised.
