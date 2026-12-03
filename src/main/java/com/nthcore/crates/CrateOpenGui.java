package com.nthcore.crates;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

/**
 * Animation d'ouverture : un curseur tourne sur les recompenses possibles.
 * La recompense a deja ete tiree et la cle consommee : fermer l'interface
 * n'annule rien, la recompense est donnee a la fin de l'animation.
 */
public final class CrateOpenGui extends Gui {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16};
    private static final int STEPS = 15;

    private final CrateService service;
    private final Crate crate;
    private final CrateReward reward;
    private final ItemStack[] previews = new ItemStack[SLOTS.length];

    private BukkitTask task;
    private int pointer = -1;
    private int steps;
    private boolean done;

    public CrateOpenGui(NTHCore plugin, CrateService service, Player player, Crate crate,
                        CrateReward reward) {
        super(plugin, player);
        this.service = service;
        this.crate = crate;
        this.reward = reward;
    }

    public void start() {
        open();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::step, 1L, 2L);
    }

    @Override
    public String title() {
        return "&8» " + crate.name();
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        for (int slot = 0; slot < 27; slot++) {
            if (slot < 9 || slot >= 18 || slot % 9 == 0 || slot % 9 == 8) {
                set(slot, Items.filler(Material.BLACK_STAINED_GLASS_PANE));
            }
        }
        set(4, Items.of(crate.icon(), crate.name(),
                List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬▬", "&7Ouverture en cours...", "&8▬▬▬▬▬▬▬▬▬▬▬▬▬"), 1, true));

        List<CrateReward> rewards = crate.rewards();
        if (rewards.isEmpty()) {
            return;
        }
        for (int i = 0; i < SLOTS.length; i++) {
            CrateReward preview = rewards.get(i % rewards.size());
            String name = preview.name() == null || preview.name().isBlank()
                    ? Text.niceMaterial(preview.material().name())
                    : preview.name();
            previews[i] = Items.of(preview.material(), name,
                    List.of("&7Récompense possible", "&8Poids : &7" + preview.weight()), 1, false);
            set(SLOTS[i], previews[i]);
        }
        set(22, Items.of(Material.PAPER, "&e&lBonne chance !",
                List.of("&7Le tirage est déjà effectué.", "&7La récompense arrive à la fin."), 1, false));
    }

    private void step() {
        if (done) {
            return;
        }
        steps++;
        if (pointer >= 0 && pointer < SLOTS.length && previews[pointer] != null) {
            set(SLOTS[pointer], previews[pointer]);
        }
        pointer = (pointer + 1) % SLOTS.length;
        set(SLOTS[pointer], Items.of(Material.GOLD_INGOT, "&6&l▶",
                List.of("&7Le curseur tourne..."), 1, true));
        if (steps >= STEPS) {
            finishNow();
        }
    }

    /** Termine l'animation immédiatement et donne la récompense. */
    public void finishNow() {
        if (done) {
            return;
        }
        done = true;
        if (task != null) {
            task.cancel();
            task = null;
        }
        service.complete(player, crate, reward, this);
        if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == this) {
            player.closeInventory();
        }
    }

    @Override
    public void handleClose(org.bukkit.event.inventory.InventoryCloseEvent event) {
        // L'animation continue volontairement : la récompense ne doit pas être perdue.
        super.handleClose(event);
    }
}
