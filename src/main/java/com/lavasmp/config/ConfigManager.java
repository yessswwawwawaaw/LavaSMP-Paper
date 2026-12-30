package com.lavasmp.config;

import com.lavasmp.LavaSMPPlugin;
import org.bukkit.configuration.file.FileConfiguration;

public class ConfigManager {

    private final LavaSMPPlugin plugin;

    public ConfigManager(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        plugin.reloadConfig();
    }

    public FileConfiguration getConfig() {
        return plugin.getConfig();
    }

    public String getChatWebhookUrl() {
        return getConfig().getString("discord.chat-webhook-url", "").trim();
    }

    public String getStaffWebhookUrl() {
        return getConfig().getString("discord.staff-webhook-url", "").trim();
    }

    public String getServerName() {
        return getConfig().getString("discord.server-name", "LavaSMP");
    }

    public double getStartingBalance() {
        return getConfig().getDouble("economy.starting-balance", 5000.0);
    }

    public int getStartingShards() {
        return getConfig().getInt("economy.starting-shards", 25);
    }

    public double getNewcomerBonusMoney() {
        return getConfig().getDouble("economy.newcomer-bonus-money", 2500.0);
    }

    public int getNewcomerBonusShards() {
        return getConfig().getInt("economy.newcomer-bonus-shards", 15);
    }

    public int getNewcomerBonusDelaySeconds() {
        return getConfig().getInt("economy.newcomer-bonus-delay-seconds", 15);
    }

    public int getReferralPlaytimeMinutes() {
        return getConfig().getInt("economy.referral-playtime-minutes", 30);
    }

    public double getReferralRewardMoney() {
        return getConfig().getDouble("economy.referral-reward-money", 25000.0);
    }

    public int getReferralRewardShards() {
        return getConfig().getInt("economy.referral-reward-shards", 50);
    }

    public int getMaxHomes() {
        return getConfig().getInt("economy.max-homes", 5);
    }

    public int getAuctionMaxListings() {
        return getConfig().getInt("economy.auction-max-listings-per-player", 10);
    }

    public int getAuctionDurationHours() {
        return getConfig().getInt("economy.auction-duration-hours", 48);
    }

    public int getCombatTagSeconds() {
        return getConfig().getInt("combat.tag-seconds", 15);
    }

    public double getKillRewardMoney() {
        return getConfig().getDouble("combat.kill-reward-money", 1500.0);
    }

    public int getKillRewardShards() {
        return getConfig().getInt("combat.kill-reward-shards", 10);
    }

    public double getKillstreakMoney(int streak) {
        return getConfig().getDouble("combat.killstreak-rewards." + streak + ".money", 0.0);
    }

    public int getKillstreakShards(int streak) {
        return getConfig().getInt("combat.killstreak-rewards." + streak + ".shards", 0);
    }

    public long getGoalTargetBlocks() {
        return getConfig().getLong("weekly-goal.target-blocks", 50000L);
    }

    public int getGoalBoostHours() {
        return getConfig().getInt("weekly-goal.boost-hours", 48);
    }

    public double getShardDropChance() {
        return getConfig().getDouble("weekly-goal.shard-drop-chance", 0.015);
    }

    public int getRtpCooldownSeconds() {
        return getConfig().getInt("rtp.cooldown-seconds", 60);
    }

    public int getRtpMaxAttempts() {
        return getConfig().getInt("rtp.max-attempts", 15);
    }

    public String getRtpWorldName(String key) {
        return getConfig().getString("rtp." + key + ".world", switch (key) {
            case "nether" -> "world_nether";
            case "end" -> "world_the_end";
            default -> "world";
        });
    }

    public int getRtpMinRadius(String key) {
        return getConfig().getInt("rtp." + key + ".min-radius", 300);
    }

    public int getRtpMaxRadius(String key) {
        return getConfig().getInt("rtp." + key + ".max-radius", 5000);
    }

    public String getRankPrefix(String rankKey) {
        return getConfig().getString("ranks." + rankKey, "&7");
    }

    public int getAutoSaveSeconds() {
        return getConfig().getInt("storage.auto-save-seconds", 120);
    }
}
