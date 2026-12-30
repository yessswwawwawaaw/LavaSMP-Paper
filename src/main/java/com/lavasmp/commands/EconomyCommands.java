package com.lavasmp.commands;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.economy.EconomyManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EconomyCommands implements CommandExecutor {

    private final LavaSMPPlugin plugin;

    public EconomyCommands(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        return switch (cmd) {
            case "bal" -> handleBal(sender, args);
            case "pay" -> handlePay(sender, args);
            case "baltop" -> handleBalTop(sender);
            case "setmoney" -> handleSetMoney(sender, args);
            case "removemoney" -> handleRemoveMoney(sender, args);
            case "checkmoney" -> handleCheckMoney(sender, args);
            case "sell" -> handleSell(sender, args);
            case "sellhand" -> handleSellHand(sender);
            case "sellall" -> handleSellAll(sender);
            case "sellwand" -> handleSellWand(sender, args);
            case "shards" -> handleShards(sender, args);
            case "shardshop" -> handleShardShop(sender);
            default -> false;
        };
    }

    private boolean handleBal(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage(TextUtil.prefixed("&cUsage: /bal <player>"));
                return true;
            }
            double bal = plugin.getEconomyManager().getBalance(p);
            int shards = plugin.getEconomyManager().getShards(p.getUniqueId(), p.getName());
            p.sendMessage(TextUtil.prefixed("&7Balance: &a" + TextUtil.formatExactMoney(bal) + " &8| &7Shards: &d" + shards));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        DataManager.PlayerProfile prof = plugin.getDataManager().getExistingProfile(target.getUniqueId());
        if (prof == null) {
            sender.sendMessage(TextUtil.prefixed("&cPlayer &f" + args[0] + " &cnot found."));
            return true;
        }
        sender.sendMessage(TextUtil.prefixed("&e" + prof.name + "&7's Balance: &a" + TextUtil.formatExactMoney(prof.balance)
                + " &8| &7Shards: &d" + prof.shards));
        return true;
    }

    private boolean handlePay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(TextUtil.prefixed("&cPlayers only."));
            return true;
        }
        if (args.length < 2) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /pay <player> <amount>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            p.sendMessage(TextUtil.prefixed("&cPlayer &f" + args[0] + " &cis not online."));
            return true;
        }
        if (target.equals(p)) {
            p.sendMessage(TextUtil.prefixed("&cYou cannot pay yourself."));
            return true;
        }
        Double amount = TextUtil.parseMoney(args[1]);
        if (amount == null || amount <= 0) {
            p.sendMessage(TextUtil.prefixed("&cInvalid amount."));
            return true;
        }
        if (!plugin.getEconomyManager().takeBalance(p.getUniqueId(), p.getName(), amount)) {
            p.sendMessage(TextUtil.prefixed("&cInsufficient funds."));
            return true;
        }
        plugin.getEconomyManager().addBalance(target.getUniqueId(), target.getName(), amount);
        p.sendMessage(TextUtil.prefixed("&aSent &f" + TextUtil.formatExactMoney(amount) + " &ato &e" + target.getName() + " &8(0% tax)"));
        DataManager.PlayerProfile tp = plugin.getDataManager().getProfile(target.getUniqueId(), target.getName());
        if (tp.isSettingEnabled("pay_notifications")) {
            target.sendMessage(TextUtil.prefixed("&aReceived &f" + TextUtil.formatExactMoney(amount) + " &afrom &e" + p.getName() + " &8(0% tax)"));
        }
        return true;
    }

    private boolean handleBalTop(CommandSender sender) {
        List<DataManager.PlayerProfile> top = plugin.getEconomyManager().getBalTop(10);
        sender.sendMessage(TextUtil.color("&8&m----------&r &6&lBalTop (Top 10) &8&m----------"));
        int rank = 1;
        for (DataManager.PlayerProfile p : top) {
            sender.sendMessage(TextUtil.color("&e#" + rank + " &f" + p.name + " &8- &a" + TextUtil.formatExactMoney(p.balance)));
            rank++;
        }
        return true;
    }

    private boolean handleSetMoney(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.admin")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /setmoney <player> <amount>"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        Double amount = TextUtil.parseMoney(args[1]);
        if (amount == null || amount < 0) {
            sender.sendMessage(TextUtil.prefixed("&cInvalid amount."));
            return true;
        }
        String name = target.getName() != null ? target.getName() : args[0];
        plugin.getEconomyManager().setBalance(target.getUniqueId(), name, amount);
        sender.sendMessage(TextUtil.prefixed("&aSet &e" + name + "&a's balance to &f" + TextUtil.formatExactMoney(amount)));
        plugin.getDiscordWebhook().sendStaffLog("Economy: /setmoney",
                "**Staff:** " + sender.getName() + "\n**Target:** " + name
                        + "\n**New Balance:** " + TextUtil.formatExactMoney(amount), 0xF1C40F);
        return true;
    }

    private boolean handleRemoveMoney(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.admin")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /removemoney <player> <amount>"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        Double amount = TextUtil.parseMoney(args[1]);
        if (amount == null || amount <= 0) {
            sender.sendMessage(TextUtil.prefixed("&cInvalid amount."));
            return true;
        }
        String name = target.getName() != null ? target.getName() : args[0];
        double current = plugin.getEconomyManager().getBalance(target.getUniqueId(), name);
        double updated = Math.max(0.0, current - amount);
        plugin.getEconomyManager().setBalance(target.getUniqueId(), name, updated);
        sender.sendMessage(TextUtil.prefixed("&eRemoved &f" + TextUtil.formatExactMoney(amount)
                + " &efrom &f" + name + "&e. New balance: &a" + TextUtil.formatExactMoney(updated)));
        plugin.getDiscordWebhook().sendStaffLog("Economy: /removemoney",
                "**Staff:** " + sender.getName() + "\n**Target:** " + name
                        + "\n**Removed:** " + TextUtil.formatExactMoney(amount)
                        + "\n**New Balance:** " + TextUtil.formatExactMoney(updated), 0xE67E22);
        return true;
    }

    private boolean handleCheckMoney(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.staff")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /checkmoney <player>"));
            return true;
        }
        return handleBal(sender, args);
    }

    private boolean handleSell(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(TextUtil.prefixed("&cPlayers only."));
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("all")) {
            return handleSellAll(p);
        }
        return handleSellHand(p);
    }

    private boolean handleSellHand(CommandSender sender) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(TextUtil.prefixed("&cPlayers only."));
            return true;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            p.sendMessage(TextUtil.prefixed("&cHold an item in your main hand to sell."));
            return true;
        }
        if (plugin.getCustomItemManager().isCustomItem(hand)) {
            p.sendMessage(TextUtil.prefixed("&cCustom LavaSMP gear cannot be sold via /sellhand."));
            return true;
        }
        double unit = plugin.getEconomyManager().getSellPrice(hand.getType());
        if (unit <= 0.0) {
            p.sendMessage(TextUtil.prefixed("&cThat item cannot be sold."));
            return true;
        }
        int amt = hand.getAmount();
        double earn = unit * amt;
        p.getInventory().setItemInMainHand(null);
        plugin.getEconomyManager().addBalance(p.getUniqueId(), p.getName(), earn);
        p.sendMessage(TextUtil.prefixed("&aSold &f" + amt + "x " + hand.getType().name()
                + " &afor &f" + TextUtil.formatExactMoney(earn) + " &8(0% tax)"));
        return true;
    }

    private boolean handleSellAll(CommandSender sender) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(TextUtil.prefixed("&cPlayers only."));
            return true;
        }
        EconomyManager.SellResult res = plugin.getEconomyManager().sellInventory(p, p.getInventory());
        if (res.itemCount() <= 0) {
            p.sendMessage(TextUtil.prefixed("&eNo sellable items found in your inventory."));
            return true;
        }
        p.sendMessage(TextUtil.prefixed("&aSold &f" + res.itemCount() + " items &afor &f"
                + TextUtil.formatExactMoney(res.totalEarned()) + " &8(0% tax)"));
        return true;
    }

    private boolean handleSellWand(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lavasmp.admin")) {
            sender.sendMessage(TextUtil.prefixed("&cNo permission."));
            return true;
        }
        Player target;
        if (args.length > 0) {
            target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(TextUtil.prefixed("&cPlayer not found."));
                return true;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            sender.sendMessage(TextUtil.prefixed("&cUsage: /sellwand <player>"));
            return true;
        }
        Map<Integer, ItemStack> left = target.getInventory().addItem(plugin.getCustomItemManager().createSellWand());
        for (ItemStack rem : left.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rem);
        }
        sender.sendMessage(TextUtil.prefixed("&aGave a &6Sell Wand &ato &f" + target.getName() + "&a."));
        return true;
    }

    private boolean handleShards(CommandSender sender, String[] args) {
        if (args.length == 0 && sender instanceof Player p) {
            p.sendMessage(TextUtil.prefixed("&7Shards: &d" + plugin.getEconomyManager().getShards(p.getUniqueId(), p.getName())));
            return true;
        }
        if (args.length >= 1) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
            DataManager.PlayerProfile prof = plugin.getDataManager().getExistingProfile(target.getUniqueId());
            if (prof == null) {
                sender.sendMessage(TextUtil.prefixed("&cPlayer not found."));
                return true;
            }
            sender.sendMessage(TextUtil.prefixed("&e" + prof.name + "&7's Shards: &d" + prof.shards));
            return true;
        }
        sender.sendMessage(TextUtil.prefixed("&cUsage: /shards [player]"));
        return true;
    }

    private boolean handleShardShop(CommandSender sender) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(TextUtil.prefixed("&cPlayers only."));
            return true;
        }
        plugin.getGuiManager().openShardShop(p);
        return true;
    }
}
