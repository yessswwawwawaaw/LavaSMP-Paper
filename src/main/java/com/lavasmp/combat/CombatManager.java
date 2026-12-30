package com.lavasmp.combat;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class CombatManager {

    private final LavaSMPPlugin plugin;
    private final Map<UUID, Long> combatTaggedUntil = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastAttacker = new ConcurrentHashMap<>();
    private final Map<UUID, Long> pearlPullerCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Long> rtpCooldown = new ConcurrentHashMap<>();
    private final Set<UUID> vanishedPlayers = ConcurrentHashMap.newKeySet();

    // Coinflips: creator UUID -> bet amount
    private final Map<UUID, Double> coinflips = new ConcurrentHashMap<>();
    // Duels: target UUID -> pending DuelRequest
    private final Map<UUID, DuelRequest> pendingDuels = new ConcurrentHashMap<>();
    // Active duels: player UUID -> opponent UUID
    private final Map<UUID, UUID> activeDuels = new ConcurrentHashMap<>();
    private final Map<UUID, Double> activeDuelBets = new ConcurrentHashMap<>();

    private static final String[] KILL_MESSAGES = {
            "&c%victim% &7was sent straight to the lava by &e%killer%&7!",
            "&c%victim% &7couldn't handle &e%killer%&7's smoke!",
            "&e%killer% &7deleted &c%victim% &7from the server!",
            "&e%killer% &7folded &c%victim% &7like a lawn chair!",
            "&c%victim% &7was outplayed by &e%killer%&7!"
    };

    public CombatManager(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    public void tag(Player victim, Player attacker) {
        long until = System.currentTimeMillis() + (plugin.getConfigManager().getCombatTagSeconds() * 1000L);
        combatTaggedUntil.put(victim.getUniqueId(), until);
        combatTaggedUntil.put(attacker.getUniqueId(), until);
        lastAttacker.put(victim.getUniqueId(), attacker.getUniqueId());
    }

    public boolean isInCombat(Player player) {
        return getRemainingCombatSeconds(player) > 0;
    }

    public int getRemainingCombatSeconds(Player player) {
        Long until = combatTaggedUntil.get(player.getUniqueId());
        if (until == null) return 0;
        long diff = until - System.currentTimeMillis();
        if (diff <= 0) {
            combatTaggedUntil.remove(player.getUniqueId());
            return 0;
        }
        return (int) Math.ceil(diff / 1000.0);
    }

    public void clearTag(UUID uuid) {
        combatTaggedUntil.remove(uuid);
        lastAttacker.remove(uuid);
    }

    public UUID getLastAttacker(UUID victim) {
        return lastAttacker.get(victim);
    }

    public String pickKillMessage(String killer, String victim) {
        String raw = KILL_MESSAGES[ThreadLocalRandom.current().nextInt(KILL_MESSAGES.length)];
        return raw.replace("%killer%", killer).replace("%victim%", victim);
    }

    public void handleKill(Player killer, Player victim) {
        DataManager.PlayerProfile kp = plugin.getDataManager().getProfile(killer.getUniqueId(), killer.getName());
        DataManager.PlayerProfile vp = plugin.getDataManager().getProfile(victim.getUniqueId(), victim.getName());

        kp.kills++;
        kp.killstreak++;
        if (kp.killstreak > kp.bestKillstreak) {
            kp.bestKillstreak = kp.killstreak;
        }
        vp.deaths++;
        vp.killstreak = 0;

        double killMoney = plugin.getConfigManager().getKillRewardMoney();
        int killShards = plugin.getConfigManager().getKillRewardShards();
        if (plugin.getDataManager().isShardBoostActive()) {
            killShards *= 2;
        }
        plugin.getEconomyManager().addBalance(killer.getUniqueId(), killer.getName(), killMoney);
        plugin.getEconomyManager().addShards(killer.getUniqueId(), killer.getName(), killShards);
        killer.sendMessage(TextUtil.prefixed("&aYou eliminated &f" + victim.getName() + "&a! +"
                + TextUtil.formatMoney(killMoney) + " &d+" + killShards + " Shards"));

        // Bounty payout (0% tax)
        double bounty = plugin.getDataManager().clearBounties(victim.getUniqueId());
        if (bounty > 0) {
            plugin.getEconomyManager().addBalance(killer.getUniqueId(), killer.getName(), bounty);
            Bukkit.broadcast(TextUtil.prefixed("&6&lBOUNTY! &e" + killer.getName() + " &7claimed &a"
                    + TextUtil.formatMoney(bounty) + " &7for eliminating &c" + victim.getName() + "&7! &8(0% tax)"));
        }

        // Killstreak rewards (3/5/10/15/20+)
        int s = kp.killstreak;
        double bonusMoney = plugin.getConfigManager().getKillstreakMoney(s);
        int bonusShards = plugin.getConfigManager().getKillstreakShards(s);
        if (s >= 20 && s % 5 == 0 && bonusMoney == 0) {
            bonusMoney = 100_000.0;
            bonusShards = 250;
        }
        if (bonusMoney > 0 || bonusShards > 0) {
            plugin.getEconomyManager().addBalance(killer.getUniqueId(), killer.getName(), bonusMoney);
            plugin.getEconomyManager().addShards(killer.getUniqueId(), killer.getName(), bonusShards);
            String msg = "&c&lKILLSTREAK! &e" + killer.getName() + " &7is on a &c" + s + " killstreak&7! "
                    + "&a(+" + TextUtil.formatMoney(bonusMoney) + " &d+" + bonusShards + " Shards&a)";
            Bukkit.broadcast(TextUtil.prefixed(msg));
            plugin.getDiscordWebhook().sendChatEmbed("Killstreak!", killer.getName()
                    + " reached a **" + s + " killstreak**! (+" + TextUtil.formatMoney(bonusMoney)
                    + ", +" + bonusShards + " Shards)", 0xFF8C00);
        }

        // Duel resolution
        UUID duelOpp = activeDuels.remove(victim.getUniqueId());
        if (duelOpp != null && duelOpp.equals(killer.getUniqueId())) {
            activeDuels.remove(killer.getUniqueId());
            Double bet = activeDuelBets.remove(killer.getUniqueId());
            activeDuelBets.remove(victim.getUniqueId());
            kp.duelWins++;
            double payout = (bet != null ? bet * 2.0 : 0.0);
            if (payout > 0) {
                plugin.getEconomyManager().addBalance(killer.getUniqueId(), killer.getName(), payout);
            }
            Bukkit.broadcast(TextUtil.prefixed("&6&lDUEL! &e" + killer.getName() + " &7defeated &c"
                    + victim.getName() + (payout > 0 ? " &7and won &a" + TextUtil.formatMoney(payout) : "") + "&7!"));
        }
    }

    public void tickCombatTimers() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = combatTaggedUntil.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            Player p = Bukkit.getPlayer(entry.getKey());
            long diff = entry.getValue() - now;
            if (diff <= 0) {
                it.remove();
                lastAttacker.remove(entry.getKey());
                if (p != null && p.isOnline()) {
                    p.sendActionBar(TextUtil.color("&a✔ You are no longer in combat."));
                }
            } else if (p != null && p.isOnline()) {
                int secs = (int) Math.ceil(diff / 1000.0);
                p.sendActionBar(TextUtil.color("&c⚔ In Combat: &f" + secs + "s &8| &7Don't log out!"));
            }
        }
    }

    // ------------------- COOLDOWNS -------------------

    public boolean canUsePearlPuller(Player p) {
        long now = System.currentTimeMillis();
        return pearlPullerCooldown.getOrDefault(p.getUniqueId(), 0L) <= now;
    }

    public void setPearlPullerCooldown(Player p, int seconds) {
        pearlPullerCooldown.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
    }

    public int getRtpCooldownRemaining(Player p) {
        long now = System.currentTimeMillis();
        long until = rtpCooldown.getOrDefault(p.getUniqueId(), 0L);
        return until <= now ? 0 : (int) Math.ceil((until - now) / 1000.0);
    }

    public void setRtpCooldown(Player p, int seconds) {
        rtpCooldown.put(p.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
    }

    // ------------------- VANISH -------------------

    public boolean isVanished(Player p) {
        return vanishedPlayers.contains(p.getUniqueId());
    }

    public boolean toggleVanish(Player staff) {
        boolean nowVanished;
        if (vanishedPlayers.contains(staff.getUniqueId())) {
            vanishedPlayers.remove(staff.getUniqueId());
            nowVanished = false;
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.showPlayer(plugin, staff);
            }
        } else {
            vanishedPlayers.add(staff.getUniqueId());
            nowVanished = true;
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!plugin.getRankManager().isStaff(other)) {
                    other.hidePlayer(plugin, staff);
                }
            }
        }
        return nowVanished;
    }

    public void applyVanishVisibilityForJoiner(Player joiner) {
        if (plugin.getRankManager().isStaff(joiner)) return;
        for (UUID vUuid : vanishedPlayers) {
            Player v = Bukkit.getPlayer(vUuid);
            if (v != null && v.isOnline()) {
                joiner.hidePlayer(plugin, v);
            }
        }
    }

    // ------------------- COINFLIPS -------------------

    public Map<UUID, Double> getCoinflips() {
        return coinflips;
    }

    // ------------------- DUELS -------------------

    public Map<UUID, DuelRequest> getPendingDuels() {
        return pendingDuels;
    }

    public void startDuel(Player a, Player b, double bet) {
        activeDuels.put(a.getUniqueId(), b.getUniqueId());
        activeDuels.put(b.getUniqueId(), a.getUniqueId());
        activeDuelBets.put(a.getUniqueId(), bet);
        activeDuelBets.put(b.getUniqueId(), bet);
    }

    public boolean isInDuel(Player p) {
        return activeDuels.containsKey(p.getUniqueId());
    }

    public record DuelRequest(UUID challenger, UUID target, double bet, long createdAtMillis) {
    }
}
