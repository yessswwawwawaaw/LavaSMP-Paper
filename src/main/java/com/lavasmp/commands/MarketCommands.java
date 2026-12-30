package com.lavasmp.commands;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.combat.CombatManager;
import com.lavasmp.data.DataManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class MarketCommands implements CommandExecutor {

    private final LavaSMPPlugin plugin;

    public MarketCommands(LavaSMPPlugin plugin) {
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
            case "shop" -> {
                if (args.length >= 1) {
                    plugin.getGuiManager().openShopCategory(p, args[0]);
                } else {
                    plugin.getGuiManager().openShopCategories(p);
                }
                yield true;
            }
            case "ah" -> handleAh(p, args);
            case "bounty" -> handleBounty(p, args);
            case "removebounty" -> handleRemoveBounty(p, args);
            case "cf" -> handleCoinflip(p, args);
            case "duel" -> handleDuel(p, args);
            case "duelaccept" -> handleDuelAccept(p, args);
            default -> false;
        };
    }

    private boolean handleAh(Player p, String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("sell")) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                p.sendMessage(TextUtil.prefixed("&cHold an item to list on the Auction House."));
                return true;
            }
            if (plugin.getEconomyManager().isBannedMaterial(hand.getType())) {
                p.sendMessage(TextUtil.prefixed("&cThat item cannot be listed on the Auction House."));
                return true;
            }
            Double price = TextUtil.parseMoney(args[1]);
            if (price == null || price <= 0) {
                p.sendMessage(TextUtil.prefixed("&cInvalid price."));
                return true;
            }
            long ownedCount = plugin.getDataManager().getAuctions().values().stream()
                    .filter(l -> l.sellerUuid.equals(p.getUniqueId())).count();
            int max = plugin.getConfigManager().getAuctionMaxListings();
            if (ownedCount >= max) {
                p.sendMessage(TextUtil.prefixed("&cYou already have the maximum of &f" + max + " &cAH listings."));
                return true;
            }
            int id = plugin.getDataManager().createAuctionId();
            long now = System.currentTimeMillis();
            long expires = now + plugin.getConfigManager().getAuctionDurationHours() * 3_600_000L;
            DataManager.AuctionListing listing = new DataManager.AuctionListing(
                    id, p.getUniqueId(), p.getName(), hand.clone(), price, now, expires);
            plugin.getDataManager().getAuctions().put(id, listing);
            p.getInventory().setItemInMainHand(null);
            p.sendMessage(TextUtil.prefixed("&aListed item on AH &e#" + id + " &afor &f"
                    + TextUtil.formatExactMoney(price) + " &8(0% tax)!"));
            return true;
        }
        plugin.getGuiManager().openAuctionHouse(p);
        return true;
    }

    private boolean handleBounty(Player p, String[] args) {
        if (args.length == 0) {
            Map<UUID, Map<UUID, Double>> all = plugin.getDataManager().getAllBounties();
            if (all.isEmpty()) {
                p.sendMessage(TextUtil.prefixed("&7No active bounties. Use &e/bounty <player> <amount>"));
                return true;
            }
            p.sendMessage(TextUtil.color("&8&m----------&r &6&lActive Bounties &8&m----------"));
            for (UUID targetUuid : all.keySet()) {
                double total = plugin.getDataManager().getTotalBounty(targetUuid);
                if (total <= 0) continue;
                String name = Bukkit.getOfflinePlayer(targetUuid).getName();
                p.sendMessage(TextUtil.color("&c• &f" + (name != null ? name : targetUuid)
                        + " &8- &a" + TextUtil.formatExactMoney(total)));
            }
            return true;
        }
        if (args.length < 2) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /bounty <player> <amount>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            p.sendMessage(TextUtil.prefixed("&cPlayer must be online to place a bounty."));
            return true;
        }
        if (target.equals(p)) {
            p.sendMessage(TextUtil.prefixed("&cYou cannot bounty yourself."));
            return true;
        }
        Double amount = TextUtil.parseMoney(args[1]);
        if (amount == null || amount < 100) {
            p.sendMessage(TextUtil.prefixed("&cMinimum bounty is &f$100&c."));
            return true;
        }
        if (!plugin.getEconomyManager().takeBalance(p.getUniqueId(), p.getName(), amount)) {
            p.sendMessage(TextUtil.prefixed("&cInsufficient funds."));
            return true;
        }
        Map<UUID, Double> map = plugin.getDataManager().getBountiesFor(target.getUniqueId());
        map.merge(p.getUniqueId(), amount, Double::sum);
        Bukkit.broadcast(TextUtil.prefixed("&6&lBOUNTY! &e" + p.getName() + " &7placed &a"
                + TextUtil.formatExactMoney(amount) + " &7on &c" + target.getName() + "&7! &8(0% tax)"));
        return true;
    }

    private boolean handleRemoveBounty(Player p, String[] args) {
        if (args.length < 1) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /removebounty <player>"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        Map<UUID, Double> map = plugin.getDataManager().getAllBounties().get(target.getUniqueId());
        if (map == null || !map.containsKey(p.getUniqueId())) {
            p.sendMessage(TextUtil.prefixed("&cYou do not have a bounty on &f" + args[0] + "&c."));
            return true;
        }
        double refund = map.remove(p.getUniqueId());
        if (map.isEmpty()) {
            plugin.getDataManager().getAllBounties().remove(target.getUniqueId());
        }
        plugin.getEconomyManager().addBalance(p.getUniqueId(), p.getName(), refund);
        p.sendMessage(TextUtil.prefixed("&aRemoved your bounty on &f" + args[0]
                + " &aand refunded &f" + TextUtil.formatExactMoney(refund) + " &8(100% refund)!"));
        return true;
    }

    private boolean handleCoinflip(Player p, String[] args) {
        Map<UUID, Double> flips = plugin.getCombatManager().getCoinflips();
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            if (flips.isEmpty()) {
                p.sendMessage(TextUtil.prefixed("&7No active coinflips. Start one with &e/cf <amount> &8(0% tax)"));
                return true;
            }
            p.sendMessage(TextUtil.color("&8&m----------&r &6&lCoinflips (0% Tax) &8&m----------"));
            for (Map.Entry<UUID, Double> e : flips.entrySet()) {
                String name = Bukkit.getOfflinePlayer(e.getKey()).getName();
                p.sendMessage(TextUtil.color("&e• &f" + name + " &8- &a" + TextUtil.formatExactMoney(e.getValue())
                        + " &7(/cf " + name + ")"));
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("cancel")) {
            Double refund = flips.remove(p.getUniqueId());
            if (refund == null) {
                p.sendMessage(TextUtil.prefixed("&cYou don't have an active coinflip."));
                return true;
            }
            plugin.getEconomyManager().addBalance(p.getUniqueId(), p.getName(), refund);
            p.sendMessage(TextUtil.prefixed("&eCancelled your coinflip and refunded &a" + TextUtil.formatExactMoney(refund)));
            return true;
        }

        // Check if matching an online player's coinflip
        Player host = Bukkit.getPlayerExact(args[0]);
        if (host != null && flips.containsKey(host.getUniqueId())) {
            if (host.equals(p)) {
                p.sendMessage(TextUtil.prefixed("&cYou cannot accept your own coinflip."));
                return true;
            }
            double bet = flips.get(host.getUniqueId());
            if (!plugin.getEconomyManager().takeBalance(p.getUniqueId(), p.getName(), bet)) {
                p.sendMessage(TextUtil.prefixed("&cYou need &f" + TextUtil.formatExactMoney(bet) + " &cto accept!"));
                return true;
            }
            flips.remove(host.getUniqueId());
            Player winner = ThreadLocalRandom.current().nextBoolean() ? p : host;
            Player loser = winner.equals(p) ? host : p;
            double pot = bet * 2.0;
            plugin.getEconomyManager().addBalance(winner.getUniqueId(), winner.getName(), pot);
            Bukkit.broadcast(TextUtil.prefixed("&6&lCOINFLIP! &a" + winner.getName() + " &7beat &c" + loser.getName()
                    + " &7for &a" + TextUtil.formatExactMoney(pot) + " &8(0% tax)!"));
            return true;
        }

        Double amount = TextUtil.parseMoney(args[0]);
        if (amount == null || amount < 100) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /cf <amount|player|cancel|list> &7(Min $100)"));
            return true;
        }
        if (flips.containsKey(p.getUniqueId())) {
            p.sendMessage(TextUtil.prefixed("&cYou already have a coinflip active. Use /cf cancel first."));
            return true;
        }
        if (!plugin.getEconomyManager().takeBalance(p.getUniqueId(), p.getName(), amount)) {
            p.sendMessage(TextUtil.prefixed("&cInsufficient funds."));
            return true;
        }
        flips.put(p.getUniqueId(), amount);
        Bukkit.broadcast(TextUtil.prefixed("&e&lCOINFLIP! &f" + p.getName() + " &7started a &a"
                + TextUtil.formatExactMoney(amount) + " &7coinflip! Accept with &e/cf " + p.getName() + " &8(0% tax)"));
        return true;
    }

    private boolean handleDuel(Player p, String[] args) {
        if (args.length < 1) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /duel <player> [bet]"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null || target.equals(p)) {
            p.sendMessage(TextUtil.prefixed("&cInvalid online target player."));
            return true;
        }
        DataManager.PlayerProfile tp = plugin.getDataManager().getProfile(target.getUniqueId(), target.getName());
        if (!tp.isSettingEnabled("duel_requests")) {
            p.sendMessage(TextUtil.prefixed("&c" + target.getName() + " has duel requests disabled."));
            return true;
        }
        double bet = 0.0;
        if (args.length >= 2) {
            Double parsed = TextUtil.parseMoney(args[1]);
            if (parsed == null || parsed < 0) {
                p.sendMessage(TextUtil.prefixed("&cInvalid bet amount."));
                return true;
            }
            bet = parsed;
            if (plugin.getEconomyManager().getBalance(p) < bet) {
                p.sendMessage(TextUtil.prefixed("&cYou don't have enough money for that bet."));
                return true;
            }
        }
        plugin.getCombatManager().getPendingDuels().put(target.getUniqueId(),
                new CombatManager.DuelRequest(p.getUniqueId(), target.getUniqueId(), bet, System.currentTimeMillis()));
        p.sendMessage(TextUtil.prefixed("&aSent duel challenge to &e" + target.getName()
                + (bet > 0 ? " &7for &a" + TextUtil.formatExactMoney(bet) : "") + "&a!"));
        target.sendMessage(TextUtil.prefixed("&6&lDUEL! &e" + p.getName() + " &7challenged you"
                + (bet > 0 ? " for &a" + TextUtil.formatExactMoney(bet) : "")
                + "&7! Type &a/duelaccept " + p.getName()));
        return true;
    }

    private boolean handleDuelAccept(Player p, String[] args) {
        CombatManager.DuelRequest req = plugin.getCombatManager().getPendingDuels().remove(p.getUniqueId());
        if (req == null || System.currentTimeMillis() - req.createdAtMillis() > 60_000L) {
            p.sendMessage(TextUtil.prefixed("&cYou have no active duel request."));
            return true;
        }
        Player challenger = Bukkit.getPlayer(req.challenger());
        if (challenger == null || !challenger.isOnline()) {
            p.sendMessage(TextUtil.prefixed("&cThe challenger is no longer online."));
            return true;
        }
        double bet = req.bet();
        if (bet > 0) {
            if (!plugin.getEconomyManager().takeBalance(p.getUniqueId(), p.getName(), bet)) {
                p.sendMessage(TextUtil.prefixed("&cYou don't have enough money to match the bet."));
                return true;
            }
            if (!plugin.getEconomyManager().takeBalance(challenger.getUniqueId(), challenger.getName(), bet)) {
                plugin.getEconomyManager().addBalance(p.getUniqueId(), p.getName(), bet);
                p.sendMessage(TextUtil.prefixed("&cChallenger no longer has enough money."));
                return true;
            }
        }
        plugin.getCombatManager().startDuel(challenger, p, bet);
        p.teleport(challenger.getLocation());
        Bukkit.broadcast(TextUtil.prefixed("&6&lDUEL STARTED! &e" + challenger.getName() + " &7vs &e" + p.getName()
                + (bet > 0 ? " &7for &a" + TextUtil.formatExactMoney(bet * 2) + " &8(0% tax)" : "") + "&7!"));
        return true;
    }
}
