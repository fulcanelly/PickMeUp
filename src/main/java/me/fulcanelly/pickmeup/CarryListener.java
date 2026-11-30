package me.fulcanelly.pickmeup;

import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sneak + right-click an entity with an empty hand to carry it (native passengers).
 * Carrying doesn't need sneak held; pressing sneak again puts it down.
 * <p>
 * Dropped items can't be targeted by the client, so they are found by ray tracing along the player's view
 * on a sneaking right-click.
 * <p>
 * Protection plugins are respected simply by running after them and ignoring cancelled events.
 */
@RequiredArgsConstructor
public final class CarryListener implements Listener {
    private static final double ITEM_REACH = 4.0;
    private static final double ITEM_RAY_SIZE = 0.3; // dropped items are tiny, make them easier to aim at
    /** Finite on purpose: 32767 never counts down, which would leave the item unpickable forever after a crash. */
    private static final int CARRIED_PICKUP_DELAY = Short.MAX_VALUE - 1;
    /** What vanilla gives an item a player drops. */
    private static final int DROPPED_PICKUP_DELAY = 10;

    private final PickMeUp plugin;
    /** carrier -> entity picked up by this plugin. Passengers not listed here are never touched. */
    private final Map<UUID, UUID> carried = new HashMap<>();

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        Entity target = event.getRightClicked();
        Settings settings = plugin.settings();

        if (!player.isSneaking()) return;
        if (player.getInventory().getItemInMainHand().getType() != Material.AIR) return;
        if (!player.getPassengers().isEmpty()) return; // one carried entity at a time
        if (target.getVehicle() != null) return;       // don't steal from another carrier
        if (!settings.allowInWorld(player.getWorld())) return;
        if (!settings.canPickUp(player, target)) return;

        if (!target.getPassengers().isEmpty() && !settings.allowStacking()
                && !player.hasPermission(Settings.PERM_BYPASS_NOSTACK)) {
            player.sendMessage(ChatColor.RED + "This entity already has passengers.");
            return;
        }

        if (player.addPassenger(target)) {
            carried.put(player.getUniqueId(), target.getUniqueId());
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractItem(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        Settings settings = plugin.settings();

        if (!player.isSneaking()) return;
        if (player.getInventory().getItemInMainHand().getType() != Material.AIR) return;
        if (!player.getPassengers().isEmpty()) return; // one carried entity at a time
        if (!settings.allowInWorld(player.getWorld())) return;
        if (!settings.canPickUpItem(player)) return;

        Item item = findItem(player);
        if (item == null) return;

        if (player.addPassenger(item)) {
            item.setPickupDelay(CARRIED_PICKUP_DELAY); // otherwise the carrier just picks it up into the inventory
            carried.put(player.getUniqueId(), item.getUniqueId());
            event.setCancelled(true);
        }
    }

    /** The closest free dropped item the player is looking at, not through walls. */
    private static Item findItem(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();

        double reach = ITEM_REACH;
        RayTraceResult block = player.getWorld()
                .rayTraceBlocks(eye, direction, ITEM_REACH, FluidCollisionMode.NEVER, true);
        if (block != null) {
            // an item lying on the floor is just in front of the block that the view ends in
            reach = Math.min(reach, block.getHitPosition().distance(eye.toVector()) + 0.5);
        }

        RayTraceResult hit = player.getWorld().rayTraceEntities(eye, direction, reach, ITEM_RAY_SIZE,
                entity -> entity instanceof Item && entity.getVehicle() == null);
        return hit == null ? null : (Item) hit.getHitEntity();
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDespawn(ItemDespawnEvent event) {
        // a carried item must not vanish from the carrier's head after 5 minutes
        if (carried.containsValue(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        // The pickup happens while sneaking, so the next toggle is the release (keeps carrying)
        // and the one after that is the new press -> put down.
        if (event.isSneaking()) {
            drop(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer());
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        forget(event.getEntity());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        forget(event.getPlayer());
    }

    public void dropAll() {
        for (UUID id : new ArrayList<>(carried.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) drop(player);
        }
        carried.clear();
    }

    /** Put down whatever this player carries (only if we picked it up). */
    private void drop(Player carrier) {
        UUID id = carried.remove(carrier.getUniqueId());
        if (id == null) return;
        for (Entity passenger : carrier.getPassengers()) {
            if (passenger.getUniqueId().equals(id)) {
                carrier.removePassenger(passenger);
                if (passenger instanceof Item) ((Item) passenger).setPickupDelay(DROPPED_PICKUP_DELAY);
            }
        }
    }

    /** Entity is leaving the game / being moved: drop its load and stop tracking it as a load. */
    private void forget(Entity entity) {
        if (entity instanceof Player) {
            drop((Player) entity);
        }
        carried.values().remove(entity.getUniqueId());
    }
}
