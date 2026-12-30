package com.lavasmp.commands;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;

public class CommunityCommands implements CommandExecutor {

    private final LavaSMPPlugin plugin;

    private static final double[] DAILY_MONEY = {2_500, 5_000, 8_000, 12_000, 18_000, 25_000, 50_000};
    private static final int[] DAILY_SHARDS = {10, 15, 20, 30, 40, 60, 100};

    public CommunityCommands(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(TextUtil.prefixed("&cPlayers only."));
            return true;
        }
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        return switch (cmd) {
            case "daily" -> handleDaily(p);
            case "goal" -> handleGoal(p);
            case "profile" -> handleProfile(p, args);
            case "trash" -> {
                plugin.getGuiManager().openTrash(p);
                yield true;
            }
            case "ref" -> handleRef(p, args);
            case "updates" -> {
                plugin.getGuiManager().openUpdates(p);
                yield true;
            }
            case "settings" -> {
                plugin.getGuiManager().openSettings(p);
                yield true;
            }
            case "report" -> handleReport(p, args);
            default -> false;
        };
    }

    private boolean handleDaily(Player p) {
        DataManager.PlayerProfile prof = plugin.getDataManager().getProfile(p.getUniqueId(), p.getName());
        long today = LocalDate.now().toEpochDay();
        if (prof.lastDailyEpochDay == today) {
            p.sendMessage(TextUtil.prefixed("&cYou already claimed your daily reward today! Come back tomorrow."));
            return true;
        }
        if (prof.lastDailyEpochDay == today - 1) {
            prof.dailyStreak = (prof.dailyStreak % 7) + 1;
        } else {
            prof.dailyStreak = 1;
        }
        prof.lastDailyEpochDay = today;

        int idx = Math.max(0, Math.min(6, prof.dailyStreak - 1));
        double money = DAILY_MONEY[idx];
        int shards = DAILY_SHARDS[idx];
        plugin.getEconomyManager().addBalance(p.getUniqueId(), p.getName(), money);
        plugin.getEconomyManager().addShards(p.getUniqueId(), p.getName(), shards);
        p.sendMessage(TextUtil.prefixed("&a&lDAILY REWARD (Day " + prof.dailyStreak + "/7)! &7You received &a"
                + TextUtil.formatExactMoney(money) + " &7and &d" + shards + " Shards&7!"));
        return true;
    }

    private boolean handleGoal(Player p) {
        long current = plugin.getDataManager().getGoalBlocks();
        long target = plugin.getConfigManager().getGoalTargetBlocks();
        double pct = Math.min(100.0, (current * 100.0) / Math.max(1L, target));
        boolean boost = plugin.getDataManager().isShardBoostActive();
        p.sendMessage(TextUtil.color("&8&m----------&r &d&lWeekly Mining Goal &8&m----------"));
        p.sendMessage(TextUtil.color("&7Progress: &f" + current + " &8/ &e" + target + " blocks &a(" + String.format(Locale.US, "%.1f", pct) + "%)"));
        if (boost) {
            long remSec = (plugin.getDataManager().getShardBoostUntilMillis() - System.currentTimeMillis()) / 1000L;
            p.sendMessage(TextUtil.color("&a✔ 2x Shards Boost ACTIVE! &7Time left: &e" + TextUtil.formatDuration(remSec)));
        } else {
            p.sendMessage(TextUtil.color("&7Reward: &d48h 2x Shards Boost &7for the entire server!"));
        }
        return true;
    }

    private boolean handleProfile(Player p, String[] args) {
        if (args.length == 0) {
            plugin.getGuiManager().openProfile(p, plugin.getDataManager().getProfile(p.getUniqueId(), p.getName()));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        DataManager.PlayerProfile prof = plugin.getDataManager().getExistingProfile(target.getUniqueId());
        if (prof == null) {
            p.sendMessage(TextUtil.prefixed("&cPlayer '&f" + args[0] + "&c' has not joined LavaSMP."));
            return true;
        }
        plugin.getGuiManager().openProfile(p, prof);
        return true;
    }

    private boolean handleRef(Player p, String[] args) {
        if (args.length < 1) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /ref <player>"));
            return true;
        }
        DataManager.PlayerProfile prof = plugin.getDataManager().getProfile(p.getUniqueId(), p.getName());
        if (prof.referredBy != null) {
            p.sendMessage(TextUtil.prefixed("&cYou have already set a referrer."));
            return true;
        }
        OfflinePlayer refPlayer = Bukkit.getOfflinePlayer(args[0]);
        if (refPlayer.getUniqueId().equals(p.getUniqueId())) {
            p.sendMessage(TextUtil.prefixed("&cYou cannot refer yourself."));
            return true;
        }
        DataManager.PlayerProfile refProf = plugin.getDataManager().getExistingProfile(refPlayer.getUniqueId());
        if (refProf == null) {
            p.sendMessage(TextUtil.prefixed("&cPlayer '&f" + args[0] + "&c' not found."));
            return true;
        }
        prof.referredBy = refPlayer.getUniqueId();
        int mins = plugin.getConfigManager().getReferralPlaytimeMinutes();
        p.sendMessage(TextUtil.prefixed("&aReferral recorded for &e" + refProf.name
                + "&a! Once you reach &f" + mins + "m playtime&a, you both receive &f"
                + TextUtil.formatMoney(plugin.getConfigManager().getReferralRewardMoney())
                + " + " + plugin.getConfigManager().getReferralRewardShards() + " Shards&a!"));
        return true;
    }

    private boolean handleReport(Player p, String[] args) {
        if (args.length < 2) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /report <player> <reason>"));
            return true;
        }
        String targetName = args[0];
        String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        Location loc = p.getLocation();
        Player onlineTarget = Bukkit.getPlayerExact(targetName);
        if (onlineTarget != null) {
            loc = onlineTarget.getLocation();
            targetName = onlineTarget.getName();
        }
        int id = plugin.getDataManager().createReportId();
        DataManager.ReportTicket ticket = new DataManager.ReportTicket(
                id, p.getName(), targetName, reason,
                loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(),
                System.currentTimeMillis(), false, ""
        );
        plugin.getDataManager().getReports().put(id, ticket);

        p.sendMessage(TextUtil.prefixed("&aYour report (#" + id + ") against &f" + targetName + " &ahas been submitted silently to staff."));
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (plugin.getRankManager().isStaff(staff)) {
                staff.sendMessage(TextUtil.prefixed("&c&l[REPORT #" + id + "] &f" + p.getName()
                        + " &7reported &c" + targetName + "&7: &e" + reason + " &8(/reports)"));
            }
        }
        plugin.getDiscordWebhook().sendReportTicket(id, p.getName(), targetName, reason,
                loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        return true;
    }
}
