package com.lavasmp.gui;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.economy.EconomyManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GuiManager {

    private final LavaSMPPlugin plugin;
    private final Set<UUID> awaitingShopSearch = ConcurrentHashMap.newKeySet();
    private final Set<UUID> awaitingBioInput = ConcurrentHashMap.newKeySet();

    public GuiManager(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isAwaitingShopSearch(UUID uuid) {
        return awaitingShopSearch.contains(uuid);
    }

    public void setAwaitingShopSearch(UUID uuid, boolean flag) {
        if (flag) awaitingShopSearch.add(uuid);
        else awaitingShopSearch.remove(uuid);
    }

    public boolean isAwaitingBioInput(UUID uuid) {
        return awaitingBioInput.contains(uuid);
    }

    public void setAwaitingBioInput(UUID uuid, boolean flag) {
        if (flag) awaitingBioInput.add(uuid);
        else awaitingBioInput.remove(uuid);
    }

    private ItemStack makeItem(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.guiText(name));
            if (lore.length > 0) {
                meta.lore(TextUtil.guiLore(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private void fillBorder(Inventory inv, Material fillerMat) {
        ItemStack filler = makeItem(fillerMat, " ");
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) {
                if (inv.getItem(i) == null) {
                    inv.setItem(i, filler);
                }
            }
        }
    }

    // ------------------- SHOP GUI -------------------

    public void openShopCategories(Player player) {
        if (plugin.getCombatManager().isInCombat(player)) {
            player.sendMessage(TextUtil.prefixed("&cYou cannot open /shop while in combat! ("
                    + plugin.getCombatManager().getRemainingCombatSeconds(player) + "s left)"));
            return;
        }
        ShopCategoryHolder holder = new ShopCategoryHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, TextUtil.guiText("&6&lLavaSMP Shop &a(0% Tax)"));
        fillBorder(inv, Material.GRAY_STAINED_GLASS_PANE);

        inv.setItem(10, makeItem(Material.NETHERITE_INGOT, "&b&lOres & Minerals",
                "&7Netherite, Diamonds, Debris & more",
                "&aNetherite Ingot: &7Buy $375K | Sell $100K",
                "", "&eClick to browse!"));
        inv.setItem(11, makeItem(Material.OAK_LOG, "&a&lBuilding Blocks",
                "&7Wood, Stone, Obsidian, Glass & more",
                "", "&eClick to browse!"));
        inv.setItem(12, makeItem(Material.WHEAT, "&e&lFarming & Food",
                "&7Crops, Nether Wart, Steak & more",
                "", "&eClick to browse!"));
        inv.setItem(13, makeItem(Material.ENDER_PEARL, "&5&lMob Drops",
                "&7Pearls, Blaze Rods, Shulker Shells & more",
                "", "&eClick to browse!"));
        inv.setItem(14, makeItem(Material.TOTEM_OF_UNDYING, "&c&lPvP & Combat",
                "&7Totems, Gapples, Crystals, Elytra & more",
                "", "&eClick to browse!"));
        inv.setItem(16, makeItem(Material.COMPASS, "&d&lSearch Shop",
                "&7Find any item by typing its name in chat",
                "", "&eClick to search!"));

        inv.setItem(22, makeItem(Material.EMERALD, "&a&lYour Balance",
                "&f" + TextUtil.formatExactMoney(plugin.getEconomyManager().getBalance(player)),
                "&80% Tax Everywhere • No Dragon Egg"));
        player.openInventory(inv);
    }

    public void openShopCategory(Player player, String category) {
        if (plugin.getCombatManager().isInCombat(player)) {
            player.sendMessage(TextUtil.prefixed("&cYou cannot use /shop while in combat!"));
            return;
        }
        List<EconomyManager.ShopItem> items = plugin.getEconomyManager().getCategoryItems(category);
        openShopItemList(player, "&6&lShop: &e" + category.toUpperCase(Locale.ROOT), items);
    }

    public void openShopSearchResults(Player player, String query) {
        List<EconomyManager.ShopItem> items = plugin.getEconomyManager().searchItems(query);
        openShopItemList(player, "&d&lSearch: &f" + query, items);
    }

    private void openShopItemList(Player player, String title, List<EconomyManager.ShopItem> items) {
        ShopItemsHolder holder = new ShopItemsHolder(items);
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.guiText(title));
        fillBorder(inv, Material.BLACK_STAINED_GLASS_PANE);

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };
        for (int i = 0; i < items.size() && i < slots.length; i++) {
            EconomyManager.ShopItem s = items.get(i);
            inv.setItem(slots[i], makeItem(
                    s.material(),
                    "&f" + s.displayName(),
                    "&7Buy 1x: &a" + TextUtil.formatExactMoney(s.buyPrice()),
                    "&7Buy 16x (Shift+Left): &a" + TextUtil.formatExactMoney(s.buyPrice() * 16),
                    "&7Sell 1x (Right): &e" + TextUtil.formatExactMoney(s.sellPrice()),
                    "&7Sell All (Shift+Right): &eSell matching",
                    "&80% Tax"
            ));
            holder.slotMap.put(slots[i], s);
        }
        inv.setItem(49, makeItem(Material.ARROW, "&c« Back to Categories"));
        player.openInventory(inv);
    }

    // ------------------- SHARD SHOP GUI -------------------

    public void openShardShop(Player player) {
        int shards = plugin.getEconomyManager().getShards(player.getUniqueId(), player.getName());
        ShardShopHolder holder = new ShardShopHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, TextUtil.guiText("&d&lShard Shop &7(" + shards + " Shards)"));
        fillBorder(inv, Material.PURPLE_STAINED_GLASS_PANE);

        inv.setItem(10, makeItem(Material.FISHING_ROD, "&d&lPearl Puller",
                "&7Pull enemies closer in PvP!",
                "&8Cooldown: 6s",
                "&dCost: &f150 Shards", "", "&eClick to purchase!"));
        inv.setItem(11, makeItem(Material.NETHERITE_PICKAXE, "&5&l3x3 Amethyst Pickaxe",
                "&7Mines a 3×3 area permanently!",
                "&aNo self-destruct timer",
                "&dCost: &f250 Shards", "", "&eClick to purchase!"));
        inv.setItem(12, makeItem(Material.NETHERITE_SHOVEL, "&5&l3x3 Amethyst Shovel",
                "&7Digs a 3×3 area permanently!",
                "&aNo self-destruct timer",
                "&dCost: &f200 Shards", "", "&eClick to purchase!"));
        inv.setItem(14, makeItem(Material.BLAZE_ROD, "&6&lSell Wand &a(0% Tax)",
                "&7Right-click containers to sell all items!",
                "&dCost: &f120 Shards", "", "&eClick to purchase!"));
        inv.setItem(16, makeItem(Material.GOLD_BLOCK, "&a&l$50,000 Cash Bundle",
                "&7Instant cash exchange (0% tax)",
                "&dCost: &f75 Shards", "", "&eClick to purchase!"));

        inv.setItem(22, makeItem(Material.AMETHYST_SHARD, "&d&lYour Shards",
                "&f" + shards + " Shards",
                plugin.getDataManager().isShardBoostActive() ? "&a2x Shard Boost ACTIVE!" : "&7Complete /goal for 2x Shards!"));
        player.openInventory(inv);
    }

    // ------------------- AUCTION HOUSE GUI -------------------

    public void openAuctionHouse(Player player) {
        AuctionHolder holder = new AuctionHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.guiText("&6&lAuction House &a(0% Tax)"));
        fillBorder(inv, Material.GRAY_STAINED_GLASS_PANE);

        long now = System.currentTimeMillis();
        List<DataManager.AuctionListing> active = new ArrayList<>();
        for (DataManager.AuctionListing l : plugin.getDataManager().getAuctions().values()) {
            if (l.expiresAt > now) {
                active.add(l);
            }
        }
        active.sort(Comparator.comparingLong(a -> a.listedAt));

        int slot = 10;
        for (DataManager.AuctionListing l : active) {
            while (slot < 44 && (slot % 9 == 0 || slot % 9 == 8)) {
                slot++;
            }
            if (slot >= 44) break;
            ItemStack display = l.item.clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<net.kyori.adventure.text.Component> lore = meta.hasLore() && meta.lore() != null
                        ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(TextUtil.guiText("&8--------------------"));
                lore.add(TextUtil.guiText("&7Seller: &f" + l.sellerName));
                lore.add(TextUtil.guiText("&7Price: &a" + TextUtil.formatExactMoney(l.price) + " &8(0% tax)"));
                lore.add(TextUtil.guiText("&7ID: &e#" + l.id));
                lore.add(TextUtil.guiText(l.sellerUuid.equals(player.getUniqueId())
                        ? "&cClick to cancel & reclaim"
                        : "&eClick to buy!"));
                meta.lore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(slot, display);
            holder.slotToListingId.put(slot, l.id);
            slot++;
        }

        inv.setItem(49, makeItem(Material.PAPER, "&e&lHow to Sell",
                "&7Hold an item and run:",
                "&f/ah sell <price>",
                "&a0% listing & sales tax!"));
        player.openInventory(inv);
    }

    // ------------------- PROFILE GUI -------------------

    public void openProfile(Player viewer, DataManager.PlayerProfile target) {
        ProfileHolder holder = new ProfileHolder(target.uuid);
        Inventory inv = Bukkit.createInventory(holder, 27, TextUtil.guiText("&6&lProfile: &f" + target.name));
        fillBorder(inv, Material.GRAY_STAINED_GLASS_PANE);

        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) skull.getItemMeta();
        if (sm != null) {
            sm.setOwningPlayer(Bukkit.getOfflinePlayer(target.uuid));
            sm.displayName(TextUtil.guiText("&6&l" + target.name));
            sm.lore(TextUtil.guiLore(
                    "&7Balance: &a" + TextUtil.formatExactMoney(target.balance),
                    "&7Shards: &d" + target.shards,
                    "&7Daily Streak: &e" + target.dailyStreak + " days"
            ));
            skull.setItemMeta(sm);
        }
        inv.setItem(10, skull);

        inv.setItem(12, makeItem(Material.DIAMOND_SWORD, "&c&lPvP Stats",
                "&7Kills: &f" + target.kills,
                "&7Deaths: &f" + target.deaths,
                "&7K/D Ratio: &e" + String.format(Locale.US, "%.2f", target.getKdRatio()),
                "&7Current Streak: &c" + target.killstreak,
                "&7Best Streak: &6" + target.bestKillstreak,
                "&7Duel Wins: &b" + target.duelWins));

        inv.setItem(14, makeItem(Material.NETHERITE_PICKAXE, "&b&lProgression",
                "&7Blocks Mined: &f" + target.blocksMined,
                "&7Playtime: &f" + TextUtil.formatDuration(target.playtimeSeconds)));

        boolean isSelf = viewer.getUniqueId().equals(target.uuid);
        inv.setItem(16, makeItem(Material.WRITABLE_BOOK, "&e&lBio",
                "&f" + target.bio,
                "",
                isSelf ? "&aClick to edit your bio!" : "&8Player bio"));
        player.openInventory(inv);
    }

    // ------------------- UPDATES / CHANGELOG GUI -------------------

    public void openUpdates(Player player) {
        UpdatesHolder holder = new UpdatesHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, TextUtil.guiText("&6&lLavaSMP Updates"));
        fillBorder(inv, Material.ORANGE_STAINED_GLASS_PANE);

        inv.setItem(11, makeItem(Material.LAVA_BUCKET, "&6&lPaper v1.0.0 &7(Matches v1.4.47)",
                "&a+ Built-in live Discord webhooks",
                "&a+ GeyserMC + Floodgate crossplay ready",
                "&a+ 0% tax economy, AH, bounty & coinflip",
                "&a+ Netherite Ingot: Buy $375K / Sell $100K"));
        inv.setItem(13, makeItem(Material.AMETHYST_CLUSTER, "&d&lCustom Gear",
                "&a+ Pearl Puller (6s cooldown)",
                "&a+ 3x3 Amethyst Pickaxe & Shovel",
                "&a+ No self-destruct timer!",
                "&a+ Sell Wand (0% tax container sell)"));
        inv.setItem(15, makeItem(Material.EMERALD, "&a&lCommunity & QoL",
                "&a+ /daily 7-day escalating streak",
                "&a+ /goal 50,000-block weekly mining goal",
                "&a+ /profile with editable bio",
                "&a+ /ref (30m -> $25K + 50 Shards to both)"));
        player.openInventory(inv);
    }

    // ------------------- SETTINGS GUI -------------------

    public void openSettings(Player player) {
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
        SettingsHolder holder = new SettingsHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, TextUtil.guiText("&b&lLavaSMP Settings"));
        fillBorder(inv, Material.GRAY_STAINED_GLASS_PANE);

        inv.setItem(10, toggleItem(Material.NOTE_BLOCK, "chat_sounds", "Chat & Alert Sounds", p));
        inv.setItem(11, toggleItem(Material.IRON_SWORD, "kill_messages", "Custom Kill Messages", p));
        inv.setItem(13, toggleItem(Material.COMPASS, "death_coords", "Show Death Coords", p));
        inv.setItem(15, toggleItem(Material.GOLDEN_SWORD, "duel_requests", "Allow Duel Requests", p));
        inv.setItem(16, toggleItem(Material.EMERALD, "pay_notifications", "Payment Notifications", p));
        player.openInventory(inv);
    }

    private ItemStack toggleItem(Material mat, String key, String label, DataManager.PlayerProfile p) {
        boolean on = p.isSettingEnabled(key);
        return makeItem(mat, (on ? "&a" : "&c") + label,
                "&7Status: " + (on ? "&aENABLED" : "&cDISABLED"),
                "", "&eClick to toggle!");
    }

    // ------------------- TRASH GUI -------------------

    public void openTrash(Player player) {
        Inventory inv = Bukkit.createInventory(new TrashHolder(), 36, TextUtil.guiText("&c&lTrash Bin &7(Items Deleted!)"));
        player.openInventory(inv);
    }

    // ------------------- REPORTS QUEUE GUI -------------------

    public void openReports(Player staff) {
        ReportsHolder holder = new ReportsHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, TextUtil.guiText("&c&lStaff Report Queue"));
        fillBorder(inv, Material.RED_STAINED_GLASS_PANE);

        List<DataManager.ReportTicket> list = new ArrayList<>(plugin.getDataManager().getReports().values());
        list.sort((a, b) -> {
            if (a.resolved != b.resolved) return a.resolved ? 1 : -1;
            return Long.compare(b.timestamp, a.timestamp);
        });

        int slot = 10;
        for (DataManager.ReportTicket r : list) {
            while (slot < 44 && (slot % 9 == 0 || slot % 9 == 8)) {
                slot++;
            }
            if (slot >= 44) break;
            Material icon = r.resolved ? Material.LIME_WOOL : Material.PAPER;
            inv.setItem(slot, makeItem(icon,
                    (r.resolved ? "&a[RESOLVED] " : "&c[OPEN] ") + "&f#" + r.id + " &7(" + r.target + ")",
                    "&7Reporter: &f" + r.reporter,
                    "&7Target: &c" + r.target,
                    "&7Reason: &e" + r.reason,
                    "&7Coords: &b" + r.world + " (" + r.x + ", " + r.y + ", " + r.z + ")",
                    r.resolved ? "&8Resolved by: " + r.resolvedBy : "&eLeft-Click: TP | Right-Click: Resolve"));
            holder.slotToTicketId.put(slot, r.id);
            slot++;
        }
        player.openInventory(inv);
    }

    // ------------------- HOLDERS -------------------

    public static class ShopCategoryHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static class ShopItemsHolder implements InventoryHolder {
        public final List<EconomyManager.ShopItem> items;
        public final Map<Integer, EconomyManager.ShopItem> slotMap = new HashMap<>();
        public ShopItemsHolder(List<EconomyManager.ShopItem> items) { this.items = items; }
        @Override public Inventory getInventory() { return null; }
    }

    public static class ShardShopHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static class AuctionHolder implements InventoryHolder {
        public final Map<Integer, Integer> slotToListingId = new HashMap<>();
        @Override public Inventory getInventory() { return null; }
    }

    public static class ProfileHolder implements InventoryHolder {
        public final UUID targetUuid;
        public ProfileHolder(UUID targetUuid) { this.targetUuid = targetUuid; }
        @Override public Inventory getInventory() { return null; }
    }

    public static class UpdatesHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static class SettingsHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static class TrashHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public static class ReportsHolder implements InventoryHolder {
        public final Map<Integer, Integer> slotToTicketId = new HashMap<>();
        @Override public Inventory getInventory() { return null; }
    }
}
