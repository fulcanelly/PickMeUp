# PickMeUp 
### Carry your Entities around gently or throw them away 

# How to use

Sneak and click with empty hand on entity you want to pick. Sneak again to put it down.

Dropped items work too: sneak and right-click while looking at an item lying within reach, it sits on your head until you put it down.

![alt text](imgs/image-1.png)

![alt text](imgs/image-2.png)

# Config

`plugins/PickMeUp/config.yml` is generated on first start, apply changes with `/pickmeup reload`.
Every key is optional. A missing one is `false`, except `allowPlayers`, `allowItems` and `allowAllPeacefulMobs` which are `true`; missing mob lists are empty.

```yml
carrySettings:
  # Allow picking up entities that already have passengers
  # (players with pickmeup.bypass.nostack ignore this)
  allowStacking: true

mobSettings:
  allowPlayers: true
  # Dropped items: sneak + right-click while looking at one. Needs pickmeup.pickup.item if requirePermission is on
  allowItems: true
  allowAllPeacefulMobs: true
  allowAllHostileMobs: false
  # If true, players need pickmeup.pickup.<entity_type> (e.g. pickmeup.pickup.pig)
  requirePermission: false
  # Always allowed, regardless of the flags above
  allowedMobs:
    - PIG
    - CHICKEN
    - RABBIT
    - WOLF
    - BOAT
    - SHEEP
    - PARROT
  # Never allowed
  blackListedMobs:
    - ENDER_DRAGON
    - WITHER

worldSettings:
  # false: works in all worlds
  restrictWorlds: false
  # false: only the listed worlds, true: every world except the listed ones
  blacklist: false
  worlds:
    - world
```

Configs written by the old version load as they are. `generalSettings` and `carrySettings.throwForce` are not used anymore and can be removed, a warning is logged for them.

# Permissions
- `pickmeup.reload` => Allows to reload the plugin (`/pickmeup reload`)
- `pickmeup.pickup.<entity_type>` => Allows to pickup a specific entity (only when `mobSettings.requirePermission` is `true`)
- `pickmeup.bypass.nostack` => Allows to pickup an entity with a passenger even if the config does not allow it.


# Integrations
Protection plugins are respected without any per-plugin hooks: PickMeUp runs after them and ignores the interaction if another plugin has cancelled it (e.g. WorldGuard, GriefPrevention, PlotSquared, Towny, RedProtect).
