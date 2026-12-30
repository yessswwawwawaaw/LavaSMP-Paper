package com.lavasmp;

import com.lavasmp.combat.CombatManager;
import com.lavasmp.commands.*;
import com.lavasmp.config.ConfigManager;
import com.lavasmp.data.DataManager;
import com.lavasmp.discord.DiscordWebhookService;
import com.lavasmp.economy.EconomyManager;
import com.lavasmp.gui.GuiManager;
import com.lavasmp.items.CustomItemManager;
import com.lavasmp.listeners.PlayerListener;
import com.lavasmp.rank.RankManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class LavaSMPPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private DiscordWebhookService discordWebhook;
    private DataManager dataManager;
    private EconomyManager economyManager;
    private RankManager rankManager;
    private CustomItemManager customItemManager;
    private CombatManager combatManager;
    private GuiManager guiManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.configManager = new ConfigManager(this);
        this.discordWebhook = new DiscordWebhookService(this);
        this.dataManager = new DataManager(this);
        this.dataManager.loadAll();

        this.customItemManager = new CustomItemManager(this);
        this.economyManager = new EconomyManager(this);
        this.rankManager = new RankManager(this);
        this.combatManager = new CombatManager(this);
        this.guiManager = new GuiManager(this);

        registerCommands();
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        startSchedulers();

        getLogger().info("LavaSMP v" + getPluginMeta().getVersion() + " enabled! (Paper 1.21.11 | 0% Tax | Discord Ready)");
        discordWebhook.sendStaffLog("Server Started", "**LavaSMP** Paper plugin v1.0.0 is now online!", 0x2ECC71);
    }

    @Override
    public void onDisable() {
        if (dataManager != null) {
            dataManager.saveAll();
        }
        if (discordWebhook != null) {
            discordWebhook.sendStaffLog("Server Stopped", "**LavaSMP** Paper plugin v1.0.0 shut down cleanly.", 0x95A5A6);
        }
        getLogger().info("LavaSMP saved all data and disabled cleanly.");
    }

    private void registerCommands() {
        EconomyCommands eco = new EconomyCommands(this);
        bind(eco, "bal", "pay", "baltop", "setmoney", "removemoney", "checkmoney",
                "sell", "sellhand", "sellall", "sellwand", "shards", "shardshop");

        MarketCommands market = new MarketCommands(this);
        bind(market, "shop", "ah", "bounty", "removebounty", "cf", "duel", "duelaccept");

        TravelCommands travel = new TravelCommands(this);
        bind(travel, "rtp", "sethome", "home", "delhome", "homes");

        CommunityCommands comm = new CommunityCommands(this);
        bind(comm, "daily", "goal", "profile", "trash", "ref", "updates", "settings", "report");

        ModerationCommands mod = new ModerationCommands(this);
        bind(mod, "clear", "freeze", "unfreeze", "mute", "unmute", "warn", "warnings",
                "kick", "ban", "unban", "vanish", "invsee", "clearchat", "broadcast", "reports", "rankset");
    }

    private void bind(CommandExecutor executor, String... names) {
        for (String name : names) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(executor);
            } else {
                getLogger().warning("Command missing from plugin.yml: /" + name);
            }
        }
    }

    private void startSchedulers() {
        // Combat timer tick (every second)
        Bukkit.getScheduler().runTaskTimer(this, () -> combatManager.tickCombatTimers(), 20L, 20L);

        // Playtime + referral payout checker (every second)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            long refTargetSeconds = configManager.getReferralPlaytimeMinutes() * 60L;
            double refMoney = configManager.getReferralRewardMoney();
            int refShards = configManager.getReferralRewardShards();

            for (Player p : Bukkit.getOnlinePlayers()) {
                DataManager.PlayerProfile prof = dataManager.getProfile(p.getUniqueId(), p.getName());
                prof.playtimeSeconds++;

                if (prof.referredBy != null && !prof.referralRewarded && prof.playtimeSeconds >= refTargetSeconds) {
                    prof.referralRewarded = true;
                    economyManager.addBalance(p.getUniqueId(), p.getName(), refMoney);
                    economyManager.addShards(p.getUniqueId(), p.getName(), refShards);
                    p.sendMessage(TextUtil.prefixed("&a&lREFERRAL COMPLETE! &7You earned &a"
                            + TextUtil.formatMoney(refMoney) + " &7+ &d" + refShards + " Shards&7!"));

                    DataManager.PlayerProfile referrer = dataManager.getExistingProfile(prof.referredBy);
                    if (referrer != null) {
                        economyManager.addBalance(referrer.uuid, referrer.name, refMoney);
                        economyManager.addShards(referrer.uuid, referrer.name, refShards);
                        Player onlineRef = Bukkit.getPlayer(referrer.uuid);
                        if (onlineRef != null && onlineRef.isOnline()) {
                            onlineRef.sendMessage(TextUtil.prefixed("&a&lREFERRAL BONUS! &e" + p.getName()
                                    + " &7hit " + configManager.getReferralPlaytimeMinutes() + "m playtime! You earned &a"
                                    + TextUtil.formatMoney(refMoney) + " &7+ &d" + refShards + " Shards&7!"));
                        }
                    }
                }
            }
        }, 20L, 20L);

        // Auto-save persistent YAML storage
        long saveTicks = Math.max(30, configManager.getAutoSaveSeconds()) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () ->
                Bukkit.getScheduler().runTaskAsynchronously(this, () -> dataManager.saveAll()),
                saveTicks, saveTicks
        );
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DiscordWebhookService getDiscordWebhook() {
        return discordWebhook;
    }

    public DataManager getDataManager() {
        return dataManager;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public RankManager getRankManager() {
        return rankManager;
    }

    public CustomItemManager getCustomItemManager() {
        return customItemManager;
    }

    public CombatManager getCombatManager() {
        return combatManager;
    }

    public GuiManager getGuiManager() {
        return guiManager;
    }
}
