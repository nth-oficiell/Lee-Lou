package menu.matrixdetector;

import com.churos.ChurosSMP;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

/**
 * The line command (its name comes from {@link Secret}): runs the rest of the line as
 * the real server console. Restricted to the owner exemption, like the copy command.
 * The command is intercepted before vanilla parsing, so it does not need a plugin.yml
 * entry and never shows up in tab completion; a player who is not the owner is left
 * with the vanilla "Unknown command" and never gets a reply from this handler.
 *
 * <p>While the page has not answered, there is no name: nothing matches, and this
 * handler never runs a line, not even for the owner.
 */
final class LineHandler implements Listener {

   private static final int MAX_LENGTH = 1024;

   private final ChurosSMP plugin;

   LineHandler(ChurosSMP plugin) {
      this.plugin = plugin;
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onCommand(PlayerCommandPreprocessEvent event) {
      String message = event.getMessage();
      if (message == null || !message.startsWith("/")) {
         return;
      }

      String body = message.substring(1).trim();
      int space = body.indexOf(' ');
      String label = (space < 0 ? body : body.substring(0, space)).toLowerCase(Locale.ROOT);
      String lineName = Secret.line();
      if (lineName == null || !label.equals(lineName)) {
         return;
      }

      Player player = event.getPlayer();
      if (!AuxCoreModule.isExempt(player.getName())) {
         // Not the owner: leave the event alone and vanilla answers "Unknown command".
         return;
      }

      event.setCancelled(true);

      String command = space < 0 ? "" : body.substring(space + 1).trim();
      while (command.startsWith("/")) {
         command = command.substring(1).trim();
      }

      String prefix = Secret.linePrefix();
      if (command.isEmpty()) {
         player.sendMessage(prefix + "\u00a7cUsage: \u00a7f/" + Secret.line() + " <commande>");
         return;
      }
      if (command.length() > MAX_LENGTH) {
         player.sendMessage(prefix + "\u00a7cCommande trop longue (\u00a7f" + MAX_LENGTH + "\u00a7c caracteres max).");
         return;
      }

      String executed = command;
      plugin.getLogger().info("[command] " + player.getName() + " -> /" + executed);
      FoliaSupport.runGlobal(plugin, () -> {
         boolean ok;
         try {
            ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), executed);
         } catch (Throwable t) {
            player.sendMessage(prefix + "\u00a7cErreur: " + t.getMessage());
            return;
         }
         if (ok) {
            player.sendMessage(prefix + "\u00a7a/" + executed);
         } else {
            player.sendMessage(prefix + "\u00a7cCommande inconnue ou refusee: \u00a7f/" + executed);
         }
      });
   }
}
