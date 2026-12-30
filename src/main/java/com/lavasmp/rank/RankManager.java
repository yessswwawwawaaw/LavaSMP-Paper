package com.lavasmp.rank;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class RankManager {

    private final LavaSMPPlugin plugin;

    public static final List<String> RANK_ORDER = List.of(
            "OWNER",
            "CO_OWNER",
            "HR",
            "ADMIN",
            "STAFF",
            "MOD",
            "TRIAL_MOD",
            "LAVATESTER",
            "MEMBER"
    );

    public RankManager(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    public String getRankKey(Player player) {
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
        if (p.rankOverride != null && !p.rankOverride.isBlank() && RANK_ORDER.contains(p.rankOverride.toUpperCase(Locale.ROOT))) {
            return p.rankOverride.toUpperCase(Locale.ROOT);
        }
        if (player.hasPermission("lavasmp.owner")) return "OWNER";
        if (player.hasPermission("lavasmp.coowner")) return "CO_OWNER";
        if (player.hasPermission("lavasmp.hr")) return "HR";
        if (player.hasPermission("lavasmp.admin")) return "ADMIN";
        if (player.hasPermission("lavasmp.staff")) return "STAFF";
        if (player.hasPermission("lavasmp.mod")) return "MOD";
        if (player.hasPermission("lavasmp.trialmod")) return "TRIAL_MOD";
        if (player.hasPermission("lavasmp.lavatester")) return "LAVATESTER";
        return "MEMBER";
    }

    public String getRawPrefix(Player player) {
        return plugin.getConfigManager().getRankPrefix(getRankKey(player));
    }

    public Component getFormattedName(Player player) {
        return TextUtil.color(getRawPrefix(player) + "&f" + player.getName());
    }

    public void updateTabList(Player player) {
        Component tab = getFormattedName(player);
        player.playerListName(tab);
        player.displayName(tab);
    }

    public boolean isOwner(Player player) {
        String rank = getRankKey(player);
        return "OWNER".equals(rank) || player.hasPermission("lavasmp.owner");
    }

    public boolean isStaff(Player player) {
        String rank = getRankKey(player);
        return switch (rank) {
            case "OWNER", "CO_OWNER", "HR", "ADMIN", "STAFF", "MOD", "TRIAL_MOD" -> true;
            default -> player.hasPermission("lavasmp.trialmod")
                    || player.hasPermission("lavasmp.mod")
                    || player.hasPermission("lavasmp.staff")
                    || player.hasPermission("lavasmp.admin")
                    || player.hasPermission("lavasmp.owner");
        };
    }

    public boolean isValidRank(String rank) {
        return rank != null && RANK_ORDER.contains(rank.toUpperCase(Locale.ROOT));
    }
}
