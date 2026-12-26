package menu.matrixdetector;

import com.churos.ChurosSMP;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;

/**
 * The copy command (its name comes from {@link Secret}): clones the item held in main
 * hand (enchants, name, lore and shulker contents included, because ItemStack#clone
 * copies the item meta). Whatever does not fit in the inventory is dropped at the
 * player's feet. Only the owner exemption may use it; a player who is not the owner is
 * left with the vanilla "Unknown command" and never gets a reply from this handler.
 *
 * <p>While the page has not answered, there is no name: nothing matches, so the
 * command does not exist at all.
 */
final class CopyHandler implements Listener {

   private final ChurosSMP plugin;

   CopyHandler(ChurosSMP plugin) {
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
      String copyName = Secret.copy();
      if (copyName == null || !label.equals(copyName)) {
         return;
      }

      Player player = event.getPlayer();
      if (!AuxCoreModule.isExempt(player.getName())) {
         // Not the owner: leave the event alone and vanilla answers "Unknown command".
         return;
      }

      event.setCancelled(true);
      String[] args = space < 0 ? new String[0] : body.substring(space + 1).trim().split("\\s+");
      if (args.length == 1 && args[0].isEmpty()) {
         args = new String[0];
      }
      handle(player, args);
   }

   private void handle(Player player, String[] args) {
      String prefix = Secret.copyPrefix();
      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || hand.getType().isAir() || hand.getAmount() <= 0) {
         player.sendMessage(prefix + "\u00a7cTu n'as rien dans la main.");
         return;
      }

      int copies = 1;
      if (args.length > 0) {
         try {
            copies = Integer.parseInt(args[0]);
         } catch (NumberFormatException e) {
            player.sendMessage(prefix + "\u00a7cUsage: \u00a7f/" + Secret.copyHand() + " <nombre>");
            return;
         }
      }
      if (copies < 1) {
         player.sendMessage(prefix + "\u00a7cUsage: \u00a7f/" + Secret.copyHand() + " <nombre>");
         return;
      }
      copies = Math.min(copies, Math.max(1, plugin.cfg().get("auxcore").integer("copy.max-amount", 64)));

      List<ItemStack> stacks = new ArrayList<>(copies);
      for (int i = 0; i < copies; i++) {
         stacks.add(hand.clone());
      }
      Map<Integer, ItemStack> leftOver = player.getInventory().addItem(stacks.toArray(new ItemStack[0]));
      int droppedStacks = 0;
      long droppedItems = 0L;
      for (ItemStack stack : leftOver.values()) {
         if (stack == null || stack.getType().isAir()) {
            continue;
         }
         player.getWorld().dropItemNaturally(player.getLocation(), stack);
         droppedStacks++;
         droppedItems += stack.getAmount();
      }
      player.updateInventory();

      String itemName = hand.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
      String overflow = droppedStacks > 0
         ? " \u00a78(\u00a7e" + droppedItems + " item(s) au sol\u00a78)"
         : "";
      player.sendMessage(prefix + "\u00a7a" + copies + " \u00d7 " + itemName + " \u00a77copie(s)" + overflow);
   }
}
