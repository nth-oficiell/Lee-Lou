package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Selection du titre affiche devant le pseudo. */
public final class TagsGui extends PaginatedGui<ProfileModule.Tag> {

    public TagsGui(NTHCore plugin, Player player) {
        super(plugin, player);
        setEntries(plugin.modules().get("profile", ProfileModule.class).tags());
    }

    @Override
    public String title() {
        return plugin.msg().text("profile.tags.title");
    }

    @Override
    protected ItemStack entryItem(ProfileModule.Tag tag) {
        Account account = plugin.accounts().get(player.getUniqueId());
        boolean owned = tag.permission() == null || tag.permission().isBlank()
                || player.hasPermission(tag.permission());
        boolean current = account.tag != null && account.tag.equalsIgnoreCase(tag.id());
        List<String> lore = new ArrayList<>();
        if (current) {
            lore.add("&aSelectionne");
        } else if (!owned) {
            lore.add("&cVerrouille");
            lore.add("&8" + tag.permission());
        }
        return Items.of(current ? Material.NAME_TAG : Material.PAPER,
                tag.display(), lore, 1, current);
    }

    @Override
    protected void onEntryClick(ProfileModule.Tag tag) {
        boolean owned = tag.permission() == null || tag.permission().isBlank()
                || player.hasPermission(tag.permission());
        if (!owned) {
            Fx.error(player);
            plugin.msg().send(player, "profile.tags.locked");
            return;
        }
        Account account = plugin.accounts().get(player.getUniqueId());
        account.tag = tag.id();
        plugin.accounts().markDirty(account);
        ProfileModule module = plugin.modules().get("profile", ProfileModule.class);
        if (module != null) {
            module.applyDisplay(player);
        }
        Fx.success(player);
        plugin.msg().send(player, "profile.tags.selected", "tag", Text.color(tag.display()));
        refresh();
    }

    @Override
    protected void renderFooter() {
        backButton(37, () -> new ProfileGui(plugin, player, player.getUniqueId()));
    }
}
