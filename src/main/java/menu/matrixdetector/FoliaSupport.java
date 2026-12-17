package menu.matrixdetector;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Runs tasks on the right thread on Spigot/Paper (main thread) and on Folia
 * (global region scheduler for server state, entity scheduler for players)
 * without depending on Folia classes at compile time.
 */
final class FoliaSupport {

   private FoliaSupport() {
   }

   static void runGlobal(Plugin plugin, Runnable task) {
      if (Bukkit.isPrimaryThread()) {
         run(task);
         return;
      }
      try {
         Object server = Bukkit.getServer();
         Object scheduler = server.getClass().getMethod("getGlobalRegionScheduler").invoke(server);
         scheduler.getClass().getMethod("execute", Plugin.class, Runnable.class).invoke(scheduler, plugin, task);
         return;
      } catch (Throwable ignored) {
         // Not Folia.
      }
      try {
         Bukkit.getScheduler().runTask(plugin, task);
      } catch (Throwable ignored) {
         run(task);
      }
   }

   static void runFor(Plugin plugin, Player player, Runnable task) {
      if (player == null) {
         runGlobal(plugin, task);
         return;
      }
      try {
         Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
         scheduler.getClass()
            .getMethod("execute", Plugin.class, Runnable.class, Runnable.class, long.class)
            .invoke(scheduler, plugin, task, null, 1L);
         return;
      } catch (Throwable ignored) {
         // Not Folia: fall back to the global/main thread.
      }
      runGlobal(plugin, task);
   }

   private static void run(Runnable task) {
      try {
         task.run();
      } catch (Throwable t) {
         Bukkit.getLogger().severe("[Server] task failed: " + t.getMessage());
      }
   }
}
