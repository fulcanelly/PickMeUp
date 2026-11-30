package me.fulcanelly.pickmeup;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Folia's region API, called by reflection so the plugin still compiles against plain Spigot.
 * On Spigot (where these methods don't exist) every entity counts as owned by the current thread.
 */
final class Folia {
    private static final Method OWNED_BY_CURRENT_REGION = method(Bukkit.class, "isOwnedByCurrentRegion", Entity.class);
    private static final Method GET_SCHEDULER = method(Entity.class, "getScheduler");
    private static final Method SCHEDULER_RUN = schedulerRun();

    private Folia() {
    }

    /** Whether the current thread may touch this entity. Always true outside Folia. */
    static boolean isOwnedByCurrentRegion(Entity entity) {
        if (OWNED_BY_CURRENT_REGION == null) return true;
        try {
            return (boolean) OWNED_BY_CURRENT_REGION.invoke(null, entity);
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    /** Runs the task right away if this thread owns the entity, otherwise hands it to the entity's own scheduler. */
    static void runOnOwner(Plugin plugin, Entity entity, Runnable task) {
        if (isOwnedByCurrentRegion(entity) || GET_SCHEDULER == null || SCHEDULER_RUN == null) {
            task.run();
            return;
        }
        try {
            Consumer<Object> scheduled = ignored -> task.run();
            SCHEDULER_RUN.invoke(GET_SCHEDULER.invoke(entity), plugin, scheduled, null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // e.g. the plugin is already being disabled and the scheduler refuses new tasks
            plugin.getLogger().log(Level.FINE, "Could not schedule a task on the entity's region", e);
        }
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) {
        try {
            return type.getMethod(name, parameters);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Method schedulerRun() {
        try {
            return Class.forName("io.papermc.paper.threadedregions.scheduler.EntityScheduler")
                    .getMethod("run", Plugin.class, Consumer.class, Runnable.class);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
