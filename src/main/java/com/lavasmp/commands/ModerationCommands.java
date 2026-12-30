package com.lavasmp.commands;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ModerationCommands implements CommandExecutor {

    private final LavaSMPPlugin plugin;

    public ModerationCommands(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        return switch (cmd) {
            case "clear" -> handleClear(sender, args);
            case "freeze" -> handleFreeze(sender, args, true);
            case "unfreeze" -> handleFreeze(sender, args, false);
            case "mute" -> handleMute(sender, args);
            case "unmute" -> handleUnmute(sender, args);
            case "warn" -> handleWarn(sender, args);
            case "warnings" -> handleWarnings(sender, args);
            case "kick" -> handleKick(sender, args);
            case "ban" -> handleBan(sender, args);
            case "unban" -> handleUnban(sender, args);
            case "vanish" -> handleVanish(sender);
            case "invsee" -> handleInvsee(sender, args);
            case "clearchat" -> handleClearChat(sender);
            case "broadcast" -> handleBroadcast(sender, args);
            case "reports" -> handleReports(sender);
            case "rankset" -> handleRankSet(sender, args);
            default -> false;
        };
    }

    private boolean handleClear(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.staff")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        Player target;
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage(TextUtil.prefixed("&cUsage: /clear <player>"));
                return true;
            }
            target = p;
        } else {
            target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(TextUtil.prefixed("&cPlayer not found."));
                return true;
            }
        }
        // Owner protection
        if (plugin.getRankManager().isOwner(target) && !sender.equals(target)) {
            sender.sendMessage(TextUtil.prefixed("&cYou cannot clear the Owner's inventory!"));
            return true;
        }
        target.getInventory().clear();
        target.getInventory().setArmorContents(null);
        target.getInventory().setItemInOffHand(null);
        sender.sendMessage(TextUtil.prefixed("&eCleared inventory, armor, and offhand of &f" + target.getName() + "&e."));
        if (!sender.equals(target)) {
            target.sendMessage(TextUtil.prefixed("&cYour inventory was cleared by staff."));
        }
        plugin.getDiscordWebhook().sendStaffLog("Moderation: /clear",
                "**Staff:** " + sender.getName() + "\n**Target:** " + target.getName(), 0xE67E22);
        return true;
    }

    private boolean handleFreeze(CommandSender sender, String[] args, boolean freeze) {
        if (!sender.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /" + (freeze ? "freeze" : "unfreeze") + " <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(TextUtil.prefixed("&cPlayer not found."));
            return true;
        }
        if (freeze && plugin.getRankManager().isOwner(target)) {
            sender.sendMessage(TextUtil.prefixed("&cYou cannot freeze the Owner!"));
            return true;
        }
        plugin.getDataManager().setFrozen(target.getUniqueId(), freeze);
        sender.sendMessage(TextUtil.prefixed((freeze ? "&bFroze " : "&aUnfroze ") + "&f" + target.getName()));
        target.sendMessage(TextUtil.prefixed(freeze ? "&b&lYou have been frozen by staff! Do not log out." : "&aYou have been unfrozen."));
        return true;
    }

    private boolean handleMute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /mute <player> [minutes] [reason]"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(TextUtil.prefixed("&cPlayer not found."));
            return true;
        }
        if (plugin.getRankManager().isOwner(target)) {
            sender.sendMessage(TextUtil.prefixed("&cYou cannot mute the Owner!"));
            return true;
        }
        long until = 0L;
        int reasonStart = 1;
        if (args.length >= 2) {
            try {
                int mins = Integer.parseInt(args[1]);
                until = System.currentTimeMillis() + (mins * 60_000L);
                reasonStart = 2;
            } catch (NumberFormatException ignored) {
            }
        }
        String reason = args.length > reasonStart
                ? String.join(" ", Arrays.copyOfRange(args, reasonStart, args.length))
                : "Rule violation";
        plugin.getDataManager().setMute(target.getUniqueId(), until, reason, sender.getName());
        sender.sendMessage(TextUtil.prefixed("&eMuted &f" + target.getName() + " &7(" + reason + ")"));
        target.sendMessage(TextUtil.prefixed("&cYou have been muted by staff. Reason: &f" + reason));
        plugin.getDiscordWebhook().sendStaffLog("Moderation: /mute",
                "**Staff:** " + sender.getName() + "\n**Target:** " + target.getName() + "\n**Reason:** " + reason, 0xE74C3C);
        return true;
    }

    private boolean handleUnmute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /unmute <player>"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        plugin.getDataManager().removeMute(target.getUniqueId());
        sender.sendMessage(TextUtil.prefixed("&aUnmuted &f" + args[0]));
        return true;
    }

    private boolean handleWarn(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /warn <player> <reason>"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        plugin.getDataManager().getWarnings(target.getUniqueId()).add(sender.getName() + ": " + reason);
        sender.sendMessage(TextUtil.prefixed("&eWarned &f" + args[0] + " &7(" + reason + ")"));
        Player online = target.getPlayer();
        if (online != null) {
            online.sendMessage(TextUtil.prefixed("&c&lWARNING: &f" + reason + " &8(by " + sender.getName() + ")"));
        }
        plugin.getDiscordWebhook().sendStaffLog("Moderation: /warn",
                "**Staff:** " + sender.getName() + "\n**Target:** " + args[0] + "\n**Reason:** " + reason, 0xF1C40F);
        return true;
    }

    private boolean handleWarnings(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /warnings <player>"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        List<String> list = plugin.getDataManager().getWarnings(target.getUniqueId());
        sender.sendMessage(TextUtil.prefixed("&eWarnings for &f" + args[0] + " &7(" + list.size() + "):"));
        for (int i = 0; i < list.size(); i++) {
            sender.sendMessage(TextUtil.color("&7" + (i + 1) + ". &f" + list.get(i)));
        }
        return true;
    }

    private boolean handleKick(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /kick <player> [reason]"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(TextUtil.prefixed("&cPlayer not found."));
            return true;
        }
        if (plugin.getRankManager().isOwner(target)) {
            sender.sendMessage(TextUtil.prefixed("&cYou cannot kick the Owner!"));
            return true;
        }
        String reason = args.length > 1 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "Kicked by staff";
        target.kick(TextUtil.color("&cYou were kicked from LavaSMP!\n&7Reason: &f" + reason));
        sender.sendMessage(TextUtil.prefixed("&eKicked &f" + target.getName() + " &7(" + reason + ")"));
        plugin.getDiscordWebhook().sendStaffLog("Moderation: /kick",
                "**Staff:** " + sender.getName() + "\n**Target:** " + target.getName() + "\n**Reason:** " + reason, 0xE67E22);
        return true;
    }

    private boolean handleBan(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.mod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /ban <player> [reason]"));
            return true;
        }
        Player online = Bukkit.getPlayerExact(args[0]);
        if (online != null && plugin.getRankManager().isOwner(online)) {
            sender.sendMessage(TextUtil.prefixed("&cYou cannot ban the Owner!"));
            return true;
        }
        String reason = args.length > 1 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "Banned by staff";
        Bukkit.getBanList(BanList.Type.NAME).addBan(args[0], reason, null, sender.getName());
        if (online != null) {
            online.kick(TextUtil.color("&cYou are banned from LavaSMP!\n&7Reason: &f" + reason));
        }
        sender.sendMessage(TextUtil.prefixed("&cBanned &f" + args[0] + " &7(" + reason + ")"));
        plugin.getDiscordWebhook().sendStaffLog("Moderation: /ban",
                "**Staff:** " + sender.getName() + "\n**Target:** " + args[0] + "\n**Reason:** " + reason, 0xC0392B);
        return true;
    }

    private boolean handleUnban(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.mod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /unban <player>"));
            return true;
        }
        Bukkit.getBanList(BanList.Type.NAME).pardon(args[0]);
        sender.sendMessage(TextUtil.prefixed("&aUnbanned &f" + args[0]));
        plugin.getDiscordWebhook().sendStaffLog("Moderation: /unban",
                "**Staff:** " + sender.getName() + "\n**Target:** " + args[0], 0x2ECC71);
        return true;
    }

    private boolean handleVanish(CommandSender sender) {
        if (!(sender instanceof Player p) || !p.hasPermission("lavasmp.staff")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        boolean on = plugin.getCombatManager().toggleVanish(p);
        p.sendMessage(TextUtil.prefixed(on ? "&aVanish ENABLED. You are hidden from players." : "&eVanish DISABLED. You are visible."));
        return true;
    }

    private boolean handleInvsee(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p) || !p.hasPermission("lavasmp.staff")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /invsee <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            p.sendMessage(TextUtil.prefixed("&cPlayer not found."));
            return true;
        }
        p.openInventory(target.getInventory());
        return true;
    }

    private boolean handleClearChat(CommandSender sender) {
        if (!sender.hasPermission("lavasmp.staff")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.getRankManager().isStaff(p)) {
                for (int i = 0; i < 100; i++) {
                    p.sendMessage(TextUtil.color(" "));
                }
            }
        }
        Bukkit.broadcast(TextUtil.prefixed("&eChat was cleared by &f" + sender.getName() + "&e."));
        return true;
    }

    private boolean handleBroadcast(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.staff")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /broadcast <message>"));
            return true;
        }
        String msg = String.join(" ", args);
        Bukkit.broadcast(TextUtil.color("&6&l[BROADCAST] &r&f" + msg));
        return true;
    }

    private boolean handleReports(CommandSender sender) {
        if (!(sender instanceof Player p) || !p.hasPermission("lavasmp.trialmod")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        plugin.getGuiManager().openReports(p);
        return true;
    }

    private boolean handleRankSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.admin")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /rankset <player> <OWNER|CO_OWNER|HR|ADMIN|STAFF|MOD|TRIAL_MOD|LAVATESTER|MEMBER>"));
            return true;
        }
        String rank = args[1].toUpperCase(Locale.ROOT);
        if (!plugin.getRankManager().isValidRank(rank)) {
            sender.sendMessage(TextUtil.prefixed("&cInvalid rank."));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        DataManager.PlayerProfile prof = plugin.getDataManager().getProfile(target.getUniqueId(), args[0]);
        prof.rankOverride = rank;
        Player online = target.getPlayer();
        if (online != null) {
            plugin.getRankManager().updateTabList(online);
        }
        sender.sendMessage(TextUtil.prefixed("&aSet &f" + args[0] + "&a's rank to &e" + rank));
        return true;
    }
}
