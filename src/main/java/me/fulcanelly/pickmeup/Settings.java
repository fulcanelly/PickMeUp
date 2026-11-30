package me.fulcanelly.pickmeup;

import lombok.Getter;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/** Immutable snapshot of config.yml. */
public final class Settings {
    public static final String PERM_RELOAD = "pickmeup.reload";
    public static final String PERM_BYPASS_NOSTACK = "pickmeup.bypass.nostack";
    private static final String PERM_PICKUP = "pickmeup.pickup.";

    @Getter
    private final boolean allowStacking;

    private final boolean allowPlayers;
    private final boolean allowItems;
    private final boolean allowAllPeacefulMobs;
    private final boolean allowAllHostileMobs;
    private final boolean requirePermission;
    private final Set<EntityType> allowedMobs;
    private final Set<EntityType> blackListedMobs;

    private final boolean restrictWorlds;
    private final boolean blacklist;
    private final Set<String> worlds;

    private Settings(FileConfiguration c, Logger log) {
        // top-level "allowStacking" was written by earlier builds of this plugin, keep reading it as a fallback
        allowStacking = c.getBoolean("carrySettings.allowStacking", c.getBoolean("allowStacking", false));

        allowPlayers = c.getBoolean("mobSettings.allowPlayers", true);
        allowItems = c.getBoolean("mobSettings.allowItems", true);
        allowAllPeacefulMobs = c.getBoolean("mobSettings.allowAllPeacefulMobs", true);
        allowAllHostileMobs = c.getBoolean("mobSettings.allowAllHostileMobs", false);
        requirePermission = c.getBoolean("mobSettings.requirePermission", false);
        allowedMobs = types(c.getStringList("mobSettings.allowedMobs"), log);
        blackListedMobs = types(c.getStringList("mobSettings.blackListedMobs"), log);

        restrictWorlds = c.getBoolean("worldSettings.restrictWorlds", false);
        blacklist = c.getBoolean("worldSettings.blacklist", false);
        worlds = new HashSet<>(c.getStringList("worldSettings.worlds"));
    }

    public static Settings load(FileConfiguration config, Logger log) {
        return new Settings(config, log);
    }

    public boolean allowInWorld(World world) {
        if (!restrictWorlds) return true;
        return worlds.contains(world.getName()) != blacklist;
    }

    /** Dropped items: the entity type is called ITEM or DROPPED_ITEM depending on the server, so use a fixed name. */
    public boolean canPickUpItem(Player player) {
        if (!allowItems) return false;
        return !requirePermission || player.hasPermission(PERM_PICKUP + "item");
    }

    public boolean canPickUp(Player player, Entity entity) {
        if (entity instanceof Item) return canPickUpItem(player);

        EntityType type = entity.getType();

        if (requirePermission && !player.hasPermission(PERM_PICKUP + type.name().toLowerCase())) return false;
        if (blackListedMobs.contains(type)) return false;
        if (allowedMobs.contains(type)) return true;

        if (entity instanceof Player) return allowPlayers;
        if (entity instanceof Monster) return allowAllHostileMobs;
        if (entity instanceof Mob) return allowAllPeacefulMobs;
        return false;
    }

    /** Unknown names (e.g. BOAT on newer servers) are skipped with a warning instead of failing. */
    private static Set<EntityType> types(List<String> names, Logger log) {
        Set<EntityType> result = EnumSet.noneOf(EntityType.class);
        for (String name : names) {
            try {
                result.add(EntityType.valueOf(name.trim().toUpperCase()));
            } catch (IllegalArgumentException e) {
                log.warning("Unknown entity type in config: " + name);
            }
        }
        return result;
    }
}
