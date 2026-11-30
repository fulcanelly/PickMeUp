package me.fulcanelly.pickmeup;

import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sneak + right-click an entity with an empty hand to carry it (native passengers).
 * Carrying doesn't need sneak held; pressing sneak again puts it down.
 * <p>
 * Protection plugins are respected simply by running after them and ignoring cancelled events.
 */
@RequiredArgsConstructor
public final class CarryListener implements Listener {
    private final PickMeUp plugin;
    /** carrier -> entity picked up by this plugin. Passengers not listed here are never touched. */
    private final Map<UUID, UUID> carried = new ConcurrentHashMap<>(); // shared between Folia's region threads

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        Entity target = event.getRightClicked();
        Settings settings = plugin.settings();

        if (!player.isSneaking()) return;
        if (!Folia.isOwnedByCurrentRegion(target)) return; // across a region border, can't touch it from here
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

    /** Entries are removed by drop() itself, which on Folia may run later on the carrier's own thread. */
    public void dropAll() {
        for (UUID id : new ArrayList<>(carried.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) Folia.runOnOwner(plugin, player, () -> drop(player));
        }
    }

    /** Put down whatever this player carries (only if we picked it up). */
    private void drop(Player carrier) {
        UUID id = carried.remove(carrier.getUniqueId());
        if (id == null) return;
        for (Entity passenger : carrier.getPassengers()) {
            if (passenger.getUniqueId().equals(id)) {
                carrier.removePassenger(passenger);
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
