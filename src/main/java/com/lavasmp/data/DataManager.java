package com.lavasmp.data;

import com.lavasmp.LavaSMPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DataManager {

    private final LavaSMPPlugin plugin;

    private final File playersFile;
    private final File homesFile;
    private final File auctionsFile;
    private final File bountiesFile;
    private final File reportsFile;
    private final File punishmentsFile;
    private final File serverDataFile;

    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, HomeEntry>> homes = new ConcurrentHashMap<>();
    private final Map<Integer, AuctionListing> auctions = new ConcurrentHashMap<>();
    private final Map<UUID, Map<UUID, Double>> bounties = new ConcurrentHashMap<>();
    private final Map<Integer, ReportTicket> reports = new ConcurrentHashMap<>();
    private final Map<UUID, MuteRecord> mutes = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> warnings = new ConcurrentHashMap<>();
    private final Set<UUID> frozenPlayers = ConcurrentHashMap.newKeySet();

    private int nextAuctionId = 1;
    private int nextReportId = 1;

    private long goalBlocks = 0L;
    private long goalWeekStartEpochDay = 0L;
    private long shardBoostUntilMillis = 0L;

    public DataManager(LavaSMPPlugin plugin) {
        this.plugin = plugin;
        File dataDir = new File(plugin.getDataFolder(), "data");
        if (!dataDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dataDir.mkdirs();
        }
        this.playersFile = new File(dataDir, "players.yml");
        this.homesFile = new File(dataDir, "homes.yml");
        this.auctionsFile = new File(dataDir, "auctions.yml");
        this.bountiesFile = new File(dataDir, "bounties.yml");
        this.reportsFile = new File(dataDir, "reports.yml");
        this.punishmentsFile = new File(dataDir, "punishments.yml");
        this.serverDataFile = new File(dataDir, "server_data.yml");
    }

    public void loadAll() {
        loadPlayers();
        loadHomes();
        loadAuctions();
        loadBounties();
        loadReports();
        loadPunishments();
        loadServerData();
    }

    public synchronized void saveAll() {
        savePlayers();
        saveHomes();
        saveAuctions();
        saveBounties();
        saveReports();
        savePunishments();
        saveServerData();
    }

    public PlayerProfile getProfile(UUID uuid, String lastName) {
        return profiles.computeIfAbsent(uuid, id -> {
            PlayerProfile p = new PlayerProfile(id);
            p.name = lastName != null ? lastName : "Unknown";
            p.balance = plugin.getConfigManager().getStartingBalance();
            p.shards = plugin.getConfigManager().getStartingShards();
            p.firstJoinMillis = System.currentTimeMillis();
            return p;
        });
    }

    public PlayerProfile getExistingProfile(UUID uuid) {
        return profiles.get(uuid);
    }

    public Collection<PlayerProfile> getAllProfiles() {
        return profiles.values();
    }

    public Map<String, HomeEntry> getHomes(UUID uuid) {
        return homes.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
    }

    public Map<Integer, AuctionListing> getAuctions() {
        return auctions;
    }

    public int createAuctionId() {
        return nextAuctionId++;
    }

    public Map<UUID, Double> getBountiesFor(UUID target) {
        return bounties.computeIfAbsent(target, k -> new ConcurrentHashMap<>());
    }

    public Map<UUID, Map<UUID, Double>> getAllBounties() {
        return bounties;
    }

    public double getTotalBounty(UUID target) {
        Map<UUID, Double> map = bounties.get(target);
        if (map == null || map.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (double val : map.values()) {
            sum += val;
        }
        return sum;
    }

    public double clearBounties(UUID target) {
        Map<UUID, Double> removed = bounties.remove(target);
        if (removed == null) {
            return 0.0;
        }
        double sum = 0.0;
        for (double val : removed.values()) {
            sum += val;
        }
        return sum;
    }

    public Map<Integer, ReportTicket> getReports() {
        return reports;
    }

    public int createReportId() {
        return nextReportId++;
    }

    public MuteRecord getMute(UUID uuid) {
        MuteRecord rec = mutes.get(uuid);
        if (rec == null) {
            return null;
        }
        if (rec.untilMillis > 0 && System.currentTimeMillis() >= rec.untilMillis) {
            mutes.remove(uuid);
            return null;
        }
        return rec;
    }

    public void setMute(UUID uuid, long untilMillis, String reason, String staffName) {
        mutes.put(uuid, new MuteRecord(untilMillis, reason, staffName));
    }

    public void removeMute(UUID uuid) {
        mutes.remove(uuid);
    }

    public List<String> getWarnings(UUID uuid) {
        return warnings.computeIfAbsent(uuid, k -> new ArrayList<>());
    }

    public boolean isFrozen(UUID uuid) {
        return frozenPlayers.contains(uuid);
    }

    public void setFrozen(UUID uuid, boolean frozen) {
        if (frozen) {
            frozenPlayers.add(uuid);
        } else {
            frozenPlayers.remove(uuid);
        }
    }

    public long getGoalBlocks() {
        checkGoalReset();
        return goalBlocks;
    }

    public void incrementGoalBlocks(long amount) {
        checkGoalReset();
        goalBlocks += amount;
    }

    public long getShardBoostUntilMillis() {
        return shardBoostUntilMillis;
    }

    public void setShardBoostUntilMillis(long untilMillis) {
        this.shardBoostUntilMillis = untilMillis;
    }

    public boolean isShardBoostActive() {
        return System.currentTimeMillis() < shardBoostUntilMillis;
    }

    public void checkGoalReset() {
        long monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay();
        if (goalWeekStartEpochDay != monday) {
            goalWeekStartEpochDay = monday;
            goalBlocks = 0L;
        }
    }

    // ------------------- LOAD / SAVE -------------------

    private void loadPlayers() {
        if (!playersFile.exists()) {
            return;
        }
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(playersFile);
        for (String key : yml.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection sec = yml.getConfigurationSection(key);
                if (sec == null) continue;
                PlayerProfile p = new PlayerProfile(uuid);
                p.name = sec.getString("name", "Unknown");
                p.balance = sec.getDouble("balance", plugin.getConfigManager().getStartingBalance());
                p.shards = sec.getInt("shards", plugin.getConfigManager().getStartingShards());
                p.kills = sec.getInt("kills", 0);
                p.deaths = sec.getInt("deaths", 0);
                p.killstreak = sec.getInt("killstreak", 0);
                p.bestKillstreak = sec.getInt("best-killstreak", 0);
                p.blocksMined = sec.getLong("blocks-mined", 0L);
                p.duelWins = sec.getInt("duel-wins", 0);
                p.playtimeSeconds = sec.getLong("playtime-seconds", 0L);
                p.dailyStreak = sec.getInt("daily-streak", 0);
                p.lastDailyEpochDay = sec.getLong("last-daily-epoch-day", -1L);
                String refStr = sec.getString("referred-by", "");
                if (!refStr.isBlank()) {
                    p.referredBy = UUID.fromString(refStr);
                }
                p.referralRewarded = sec.getBoolean("referral-rewarded", false);
                p.bio = sec.getString("bio", "No bio set yet.");
                p.firstJoinMillis = sec.getLong("first-join-millis", System.currentTimeMillis());
                p.welcomeBonusClaimed = sec.getBoolean("welcome-bonus-claimed", false);
                p.rankOverride = sec.getString("rank", "");
                ConfigurationSection tog = sec.getConfigurationSection("settings");
                if (tog != null) {
                    for (String tKey : tog.getKeys(false)) {
                        p.settings.put(tKey, tog.getBoolean(tKey, true));
                    }
                }
                profiles.put(uuid, p);
            } catch (Exception ignored) {
            }
        }
    }

    private void savePlayers() {
        YamlConfiguration yml = new YamlConfiguration();
        for (PlayerProfile p : profiles.values()) {
            String path = p.uuid.toString();
            yml.set(path + ".name", p.name);
            yml.set(path + ".balance", p.balance);
            yml.set(path + ".shards", p.shards);
            yml.set(path + ".kills", p.kills);
            yml.set(path + ".deaths", p.deaths);
            yml.set(path + ".killstreak", p.killstreak);
            yml.set(path + ".best-killstreak", p.bestKillstreak);
            yml.set(path + ".blocks-mined", p.blocksMined);
            yml.set(path + ".duel-wins", p.duelWins);
            yml.set(path + ".playtime-seconds", p.playtimeSeconds);
            yml.set(path + ".daily-streak", p.dailyStreak);
            yml.set(path + ".last-daily-epoch-day", p.lastDailyEpochDay);
            yml.set(path + ".referred-by", p.referredBy != null ? p.referredBy.toString() : "");
            yml.set(path + ".referral-rewarded", p.referralRewarded);
            yml.set(path + ".bio", p.bio);
            yml.set(path + ".first-join-millis", p.firstJoinMillis);
            yml.set(path + ".welcome-bonus-claimed", p.welcomeBonusClaimed);
            yml.set(path + ".rank", p.rankOverride != null ? p.rankOverride : "");
            for (Map.Entry<String, Boolean> entry : p.settings.entrySet()) {
                yml.set(path + ".settings." + entry.getKey(), entry.getValue());
            }
        }
        saveYaml(yml, playersFile);
    }

    private void loadHomes() {
        if (!homesFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(homesFile);
        for (String uuidStr : yml.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ConfigurationSection sec = yml.getConfigurationSection(uuidStr);
                if (sec == null) continue;
                Map<String, HomeEntry> map = new ConcurrentHashMap<>();
                for (String homeName : sec.getKeys(false)) {
                    ConfigurationSection h = sec.getConfigurationSection(homeName);
                    if (h == null) continue;
                    map.put(homeName.toLowerCase(Locale.ROOT), new HomeEntry(
                            homeName,
                            h.getString("world", "world"),
                            h.getDouble("x"),
                            h.getDouble("y"),
                            h.getDouble("z"),
                            (float) h.getDouble("yaw"),
                            (float) h.getDouble("pitch")
                    ));
                }
                homes.put(uuid, map);
            } catch (Exception ignored) {
            }
        }
    }

    private void saveHomes() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, HomeEntry>> e : homes.entrySet()) {
            for (HomeEntry h : e.getValue().values()) {
                String path = e.getKey() + "." + h.name.toLowerCase(Locale.ROOT);
                yml.set(path + ".world", h.world);
                yml.set(path + ".x", h.x);
                yml.set(path + ".y", h.y);
                yml.set(path + ".z", h.z);
                yml.set(path + ".yaw", h.yaw);
                yml.set(path + ".pitch", h.pitch);
            }
        }
        saveYaml(yml, homesFile);
    }

    private void loadAuctions() {
        if (!auctionsFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(auctionsFile);
        nextAuctionId = yml.getInt("next-id", 1);
        ConfigurationSection sec = yml.getConfigurationSection("listings");
        if (sec == null) return;
        for (String idStr : sec.getKeys(false)) {
            try {
                int id = Integer.parseInt(idStr);
                ConfigurationSection l = sec.getConfigurationSection(idStr);
                if (l == null) continue;
                ItemStack item = l.getItemStack("item");
                if (item == null) continue;
                AuctionListing listing = new AuctionListing(
                        id,
                        UUID.fromString(l.getString("seller-uuid")),
                        l.getString("seller-name", "Unknown"),
                        item,
                        l.getDouble("price"),
                        l.getLong("listed-at"),
                        l.getLong("expires-at")
                );
                auctions.put(id, listing);
            } catch (Exception ignored) {
            }
        }
    }

    private void saveAuctions() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("next-id", nextAuctionId);
        for (AuctionListing l : auctions.values()) {
            String path = "listings." + l.id;
            yml.set(path + ".seller-uuid", l.sellerUuid.toString());
            yml.set(path + ".seller-name", l.sellerName);
            yml.set(path + ".item", l.item);
            yml.set(path + ".price", l.price);
            yml.set(path + ".listed-at", l.listedAt);
            yml.set(path + ".expires-at", l.expiresAt);
        }
        saveYaml(yml, auctionsFile);
    }

    private void loadBounties() {
        if (!bountiesFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(bountiesFile);
        for (String targetStr : yml.getKeys(false)) {
            try {
                UUID target = UUID.fromString(targetStr);
                ConfigurationSection sec = yml.getConfigurationSection(targetStr);
                if (sec == null) continue;
                Map<UUID, Double> map = new ConcurrentHashMap<>();
                for (String placerStr : sec.getKeys(false)) {
                    map.put(UUID.fromString(placerStr), sec.getDouble(placerStr));
                }
                if (!map.isEmpty()) {
                    bounties.put(target, map);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void saveBounties() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Map.Entry<UUID, Map<UUID, Double>> e : bounties.entrySet()) {
            for (Map.Entry<UUID, Double> p : e.getValue().entrySet()) {
                yml.set(e.getKey() + "." + p.getKey(), p.getValue());
            }
        }
        saveYaml(yml, bountiesFile);
    }

    private void loadReports() {
        if (!reportsFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(reportsFile);
        nextReportId = yml.getInt("next-id", 1);
        ConfigurationSection sec = yml.getConfigurationSection("tickets");
        if (sec == null) return;
        for (String idStr : sec.getKeys(false)) {
            try {
                int id = Integer.parseInt(idStr);
                ConfigurationSection r = sec.getConfigurationSection(idStr);
                if (r == null) continue;
                reports.put(id, new ReportTicket(
                        id,
                        r.getString("reporter", "Unknown"),
                        r.getString("target", "Unknown"),
                        r.getString("reason", ""),
                        r.getString("world", "world"),
                        r.getInt("x"),
                        r.getInt("y"),
                        r.getInt("z"),
                        r.getLong("timestamp"),
                        r.getBoolean("resolved", false),
                        r.getString("resolved-by", "")
                ));
            } catch (Exception ignored) {
            }
        }
    }

    private void saveReports() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("next-id", nextReportId);
        for (ReportTicket r : reports.values()) {
            String path = "tickets." + r.id;
            yml.set(path + ".reporter", r.reporter);
            yml.set(path + ".target", r.target);
            yml.set(path + ".reason", r.reason);
            yml.set(path + ".world", r.world);
            yml.set(path + ".x", r.x);
            yml.set(path + ".y", r.y);
            yml.set(path + ".z", r.z);
            yml.set(path + ".timestamp", r.timestamp);
            yml.set(path + ".resolved", r.resolved);
            yml.set(path + ".resolved-by", r.resolvedBy);
        }
        saveYaml(yml, reportsFile);
    }

    private void loadPunishments() {
        if (!punishmentsFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(punishmentsFile);
        ConfigurationSection muteSec = yml.getConfigurationSection("mutes");
        if (muteSec != null) {
            for (String key : muteSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    long until = muteSec.getLong(key + ".until", 0L);
                    String reason = muteSec.getString(key + ".reason", "No reason");
                    String staff = muteSec.getString(key + ".staff", "Staff");
                    if (until == 0L || until > System.currentTimeMillis()) {
                        mutes.put(uuid, new MuteRecord(until, reason, staff));
                    }
                } catch (Exception ignored) {
                }
            }
        }
        ConfigurationSection warnSec = yml.getConfigurationSection("warnings");
        if (warnSec != null) {
            for (String key : warnSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    warnings.put(uuid, new ArrayList<>(warnSec.getStringList(key)));
                } catch (Exception ignored) {
                }
            }
        }
        for (String key : yml.getStringList("frozen")) {
            try {
                frozenPlayers.add(UUID.fromString(key));
            } catch (Exception ignored) {
            }
        }
    }

    private void savePunishments() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Map.Entry<UUID, MuteRecord> e : mutes.entrySet()) {
            yml.set("mutes." + e.getKey() + ".until", e.getValue().untilMillis);
            yml.set("mutes." + e.getKey() + ".reason", e.getValue().reason);
            yml.set("mutes." + e.getKey() + ".staff", e.getValue().staffName);
        }
        for (Map.Entry<UUID, List<String>> e : warnings.entrySet()) {
            yml.set("warnings." + e.getKey(), e.getValue());
        }
        List<String> frozenList = new ArrayList<>();
        for (UUID u : frozenPlayers) {
            frozenList.add(u.toString());
        }
        yml.set("frozen", frozenList);
        saveYaml(yml, punishmentsFile);
    }

    private void loadServerData() {
        if (!serverDataFile.exists()) {
            checkGoalReset();
            return;
        }
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(serverDataFile);
        goalBlocks = yml.getLong("goal-blocks", 0L);
        goalWeekStartEpochDay = yml.getLong("goal-week-start", 0L);
        shardBoostUntilMillis = yml.getLong("shard-boost-until", 0L);
        checkGoalReset();
    }

    private void saveServerData() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("goal-blocks", goalBlocks);
        yml.set("goal-week-start", goalWeekStartEpochDay);
        yml.set("shard-boost-until", shardBoostUntilMillis);
        saveYaml(yml, serverDataFile);
    }

    private void saveYaml(YamlConfiguration yml, File file) {
        try {
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save " + file.getName() + ": " + ex.getMessage());
        }
    }

    // ------------------- DATA MODELS -------------------

    public static class PlayerProfile {
        public final UUID uuid;
        public String name;
        public double balance;
        public int shards;
        public int kills;
        public int deaths;
        public int killstreak;
        public int bestKillstreak;
        public long blocksMined;
        public int duelWins;
        public long playtimeSeconds;
        public int dailyStreak;
        public long lastDailyEpochDay = -1L;
        public UUID referredBy;
        public boolean referralRewarded;
        public String bio = "No bio set yet.";
        public long firstJoinMillis;
        public boolean welcomeBonusClaimed;
        public String rankOverride = "";
        public final Map<String, Boolean> settings = new ConcurrentHashMap<>();

        public PlayerProfile(UUID uuid) {
            this.uuid = uuid;
            settings.put("chat_sounds", true);
            settings.put("kill_messages", true);
            settings.put("death_coords", true);
            settings.put("duel_requests", true);
            settings.put("pay_notifications", true);
        }

        public boolean isSettingEnabled(String key) {
            return settings.getOrDefault(key, true);
        }

        public void toggleSetting(String key) {
            settings.put(key, !isSettingEnabled(key));
        }

        public double getKdRatio() {
            return deaths == 0 ? kills : (double) kills / deaths;
        }
    }

    public static class HomeEntry {
        public final String name;
        public final String world;
        public final double x, y, z;
        public final float yaw, pitch;

        public HomeEntry(String name, String world, double x, double y, double z, float yaw, float pitch) {
            this.name = name;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }

        public Location toLocation() {
            World w = Bukkit.getWorld(world);
            if (w == null) {
                return null;
            }
            return new Location(w, x, y, z, yaw, pitch);
        }
    }

    public static class AuctionListing {
        public final int id;
        public final UUID sellerUuid;
        public final String sellerName;
        public final ItemStack item;
        public final double price;
        public final long listedAt;
        public final long expiresAt;

        public AuctionListing(int id, UUID sellerUuid, String sellerName, ItemStack item,
                              double price, long listedAt, long expiresAt) {
            this.id = id;
            this.sellerUuid = sellerUuid;
            this.sellerName = sellerName;
            this.item = item;
            this.price = price;
            this.listedAt = listedAt;
            this.expiresAt = expiresAt;
        }
    }

    public static class ReportTicket {
        public final int id;
        public final String reporter;
        public final String target;
        public final String reason;
        public final String world;
        public final int x, y, z;
        public final long timestamp;
        public boolean resolved;
        public String resolvedBy;

        public ReportTicket(int id, String reporter, String target, String reason,
                            String world, int x, int y, int z, long timestamp,
                            boolean resolved, String resolvedBy) {
            this.id = id;
            this.reporter = reporter;
            this.target = target;
            this.reason = reason;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.timestamp = timestamp;
            this.resolved = resolved;
            this.resolvedBy = resolvedBy;
        }
    }

    public static class MuteRecord {
        public final long untilMillis;
        public final String reason;
        public final String staffName;

        public MuteRecord(long untilMillis, String reason, String staffName) {
            this.untilMillis = untilMillis;
            this.reason = reason;
            this.staffName = staffName;
        }
    }
}
