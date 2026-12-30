package com.lavasmp.economy;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class EconomyManager {

    private final LavaSMPPlugin plugin;
    private final Map<String, List<ShopItem>> categories = new LinkedHashMap<>();
    private final Map<Material, ShopItem> shopItemLookup = new EnumMap<>(Material.class);
    private final Set<Material> bannedMaterials = EnumSet.of(
            Material.DRAGON_EGG,
            Material.BEDROCK,
            Material.BARRIER,
            Material.COMMAND_BLOCK,
            Material.CHAIN_COMMAND_BLOCK,
            Material.REPEATING_COMMAND_BLOCK,
            Material.COMMAND_BLOCK_MINECART,
            Material.STRUCTURE_BLOCK,
            Material.STRUCTURE_VOID,
            Material.JIGSAW,
            Material.DEBUG_STICK,
            Material.LIGHT,
            Material.SPAWNER,
            Material.TRIAL_SPAWNER,
            Material.END_PORTAL_FRAME,
            Material.REINFORCED_DEEPSLATE
    );

    public EconomyManager(LavaSMPPlugin plugin) {
        this.plugin = plugin;
        initShopCatalog();
    }

    private void initShopCatalog() {
        // Hard rule: NO Dragon Egg, NO illegal/admin blocks, 0% tax everywhere
        // LavaSMP v1.4.47 pricing: NETHERITE_INGOT sell $100K / buy $375K
        List<ShopItem> ores = new ArrayList<>();
        ores.add(new ShopItem(Material.NETHERITE_INGOT, "Netherite Ingot", 375_000.0, 100_000.0, "ores"));
        ores.add(new ShopItem(Material.ANCIENT_DEBRIS, "Ancient Debris", 90_000.0, 24_000.0, "ores"));
        ores.add(new ShopItem(Material.NETHERITE_SCRAP, "Netherite Scrap", 92_000.0, 24_500.0, "ores"));
        ores.add(new ShopItem(Material.DIAMOND, "Diamond", 3_500.0, 1_000.0, "ores"));
        ores.add(new ShopItem(Material.EMERALD, "Emerald", 2_200.0, 600.0, "ores"));
        ores.add(new ShopItem(Material.GOLD_INGOT, "Gold Ingot", 800.0, 250.0, "ores"));
        ores.add(new ShopItem(Material.IRON_INGOT, "Iron Ingot", 500.0, 160.0, "ores"));
        ores.add(new ShopItem(Material.COPPER_INGOT, "Copper Ingot", 120.0, 35.0, "ores"));
        ores.add(new ShopItem(Material.COAL, "Coal", 90.0, 25.0, "ores"));
        ores.add(new ShopItem(Material.LAPIS_LAZULI, "Lapis Lazuli", 150.0, 40.0, "ores"));
        ores.add(new ShopItem(Material.REDSTONE, "Redstone", 140.0, 35.0, "ores"));
        ores.add(new ShopItem(Material.AMETHYST_SHARD, "Amethyst Shard", 600.0, 150.0, "ores"));
        ores.add(new ShopItem(Material.QUARTZ, "Nether Quartz", 200.0, 55.0, "ores"));
        registerCategory("ores", ores);

        List<ShopItem> blocks = new ArrayList<>();
        blocks.add(new ShopItem(Material.COBBLESTONE, "Cobblestone", 20.0, 4.0, "blocks"));
        blocks.add(new ShopItem(Material.DEEPSLATE, "Deepslate", 25.0, 5.0, "blocks"));
        blocks.add(new ShopItem(Material.STONE, "Stone", 30.0, 6.0, "blocks"));
        blocks.add(new ShopItem(Material.OAK_LOG, "Oak Log", 80.0, 20.0, "blocks"));
        blocks.add(new ShopItem(Material.SPRUCE_LOG, "Spruce Log", 80.0, 20.0, "blocks"));
        blocks.add(new ShopItem(Material.BIRCH_LOG, "Birch Log", 80.0, 20.0, "blocks"));
        blocks.add(new ShopItem(Material.DARK_OAK_LOG, "Dark Oak Log", 90.0, 22.0, "blocks"));
        blocks.add(new ShopItem(Material.GLASS, "Glass", 45.0, 10.0, "blocks"));
        blocks.add(new ShopItem(Material.OBSIDIAN, "Obsidian", 650.0, 180.0, "blocks"));
        blocks.add(new ShopItem(Material.CRYING_OBSIDIAN, "Crying Obsidian", 1_500.0, 400.0, "blocks"));
        blocks.add(new ShopItem(Material.QUARTZ_BLOCK, "Quartz Block", 800.0, 220.0, "blocks"));
        blocks.add(new ShopItem(Material.SAND, "Sand", 35.0, 8.0, "blocks"));
        blocks.add(new ShopItem(Material.DIRT, "Dirt", 15.0, 3.0, "blocks"));
        blocks.add(new ShopItem(Material.NETHERRACK, "Netherrack", 12.0, 2.0, "blocks"));
        blocks.add(new ShopItem(Material.END_STONE, "End Stone", 40.0, 8.0, "blocks"));
        registerCategory("blocks", blocks);

        List<ShopItem> farming = new ArrayList<>();
        farming.add(new ShopItem(Material.WHEAT, "Wheat", 60.0, 18.0, "farming"));
        farming.add(new ShopItem(Material.CARROT, "Carrot", 55.0, 16.0, "farming"));
        farming.add(new ShopItem(Material.POTATO, "Potato", 55.0, 16.0, "farming"));
        farming.add(new ShopItem(Material.SUGAR_CANE, "Sugar Cane", 70.0, 20.0, "farming"));
        farming.add(new ShopItem(Material.BAMBOO, "Bamboo", 35.0, 8.0, "farming"));
        farming.add(new ShopItem(Material.CACTUS, "Cactus", 65.0, 18.0, "farming"));
        farming.add(new ShopItem(Material.MELON_SLICE, "Melon Slice", 30.0, 8.0, "farming"));
        farming.add(new ShopItem(Material.PUMPKIN, "Pumpkin", 90.0, 25.0, "farming"));
        farming.add(new ShopItem(Material.NETHER_WART, "Nether Wart", 120.0, 35.0, "farming"));
        farming.add(new ShopItem(Material.CHORUS_FRUIT, "Chorus Fruit", 150.0, 40.0, "farming"));
        farming.add(new ShopItem(Material.COOKED_BEEF, "Steak", 120.0, 25.0, "farming"));
        farming.add(new ShopItem(Material.GOLDEN_CARROT, "Golden Carrot", 350.0, 90.0, "farming"));
        registerCategory("farming", farming);

        List<ShopItem> mobs = new ArrayList<>();
        mobs.add(new ShopItem(Material.ROTTEN_FLESH, "Rotten Flesh", 25.0, 6.0, "mobs"));
        mobs.add(new ShopItem(Material.BONE, "Bone", 45.0, 12.0, "mobs"));
        mobs.add(new ShopItem(Material.STRING, "String", 55.0, 15.0, "mobs"));
        mobs.add(new ShopItem(Material.SPIDER_EYE, "Spider Eye", 60.0, 16.0, "mobs"));
        mobs.add(new ShopItem(Material.GUNPOWDER, "Gunpowder", 140.0, 38.0, "mobs"));
        mobs.add(new ShopItem(Material.ENDER_PEARL, "Ender Pearl", 450.0, 120.0, "mobs"));
        mobs.add(new ShopItem(Material.BLAZE_ROD, "Blaze Rod", 380.0, 100.0, "mobs"));
        mobs.add(new ShopItem(Material.SLIME_BALL, "Slime Ball", 200.0, 55.0, "mobs"));
        mobs.add(new ShopItem(Material.MAGMA_CREAM, "Magma Cream", 240.0, 65.0, "mobs"));
        mobs.add(new ShopItem(Material.GHAST_TEAR, "Ghast Tear", 1_500.0, 400.0, "mobs"));
        mobs.add(new ShopItem(Material.PHANTOM_MEMBRANE, "Phantom Membrane", 750.0, 190.0, "mobs"));
        mobs.add(new ShopItem(Material.SHULKER_SHELL, "Shulker Shell", 8_500.0, 2_200.0, "mobs"));
        mobs.add(new ShopItem(Material.NETHER_STAR, "Nether Star", 180_000.0, 55_000.0, "mobs"));
        registerCategory("mobs", mobs);

        List<ShopItem> pvp = new ArrayList<>();
        pvp.add(new ShopItem(Material.TOTEM_OF_UNDYING, "Totem of Undying", 45_000.0, 10_000.0, "pvp"));
        pvp.add(new ShopItem(Material.GOLDEN_APPLE, "Golden Apple", 2_500.0, 650.0, "pvp"));
        pvp.add(new ShopItem(Material.ENCHANTED_GOLDEN_APPLE, "God Apple", 125_000.0, 30_000.0, "pvp"));
        pvp.add(new ShopItem(Material.END_CRYSTAL, "End Crystal", 8_500.0, 2_000.0, "pvp"));
        pvp.add(new ShopItem(Material.RESPAWN_ANCHOR, "Respawn Anchor", 12_000.0, 3_000.0, "pvp"));
        pvp.add(new ShopItem(Material.GLOWSTONE, "Glowstone", 260.0, 65.0, "pvp"));
        pvp.add(new ShopItem(Material.EXPERIENCE_BOTTLE, "XP Bottle", 1_200.0, 300.0, "pvp"));
        pvp.add(new ShopItem(Material.ARROW, "Arrow", 35.0, 8.0, "pvp"));
        pvp.add(new ShopItem(Material.COBWEB, "Cobweb", 850.0, 200.0, "pvp"));
        pvp.add(new ShopItem(Material.FIREWORK_ROCKET, "Firework Rocket", 250.0, 55.0, "pvp"));
        pvp.add(new ShopItem(Material.CHORUS_FRUIT, "Chorus Fruit", 150.0, 40.0, "pvp"));
        pvp.add(new ShopItem(Material.ELYTRA, "Elytra", 250_000.0, 65_000.0, "pvp"));
        registerCategory("pvp", pvp);
    }

    private void registerCategory(String key, List<ShopItem> items) {
        List<ShopItem> safe = new ArrayList<>();
        for (ShopItem item : items) {
            if (!bannedMaterials.contains(item.material)) {
                safe.add(item);
                shopItemLookup.putIfAbsent(item.material, item);
            }
        }
        categories.put(key, safe);
    }

    public boolean isBannedMaterial(Material material) {
        return material == null || bannedMaterials.contains(material);
    }

    public Map<String, List<ShopItem>> getCategories() {
        return categories;
    }

    public List<ShopItem> getCategoryItems(String category) {
        return categories.getOrDefault(category.toLowerCase(Locale.ROOT), Collections.emptyList());
    }

    public List<ShopItem> searchItems(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<ShopItem> matches = new ArrayList<>();
        Set<Material> seen = EnumSet.noneOf(Material.class);
        for (List<ShopItem> list : categories.values()) {
            for (ShopItem item : list) {
                if (seen.contains(item.material)) continue;
                String matName = item.material.name().toLowerCase(Locale.ROOT).replace('_', ' ');
                if (item.displayName.toLowerCase(Locale.ROOT).contains(q) || matName.contains(q)) {
                    matches.add(item);
                    seen.add(item.material);
                }
            }
        }
        return matches;
    }

    public double getSellPrice(Material material) {
        if (isBannedMaterial(material)) {
            return 0.0;
        }
        ShopItem item = shopItemLookup.get(material);
        return item != null ? item.sellPrice : 0.0;
    }

    // ------------------- BALANCE & SHARDS -------------------

    public double getBalance(UUID uuid, String name) {
        return plugin.getDataManager().getProfile(uuid, name).balance;
    }

    public double getBalance(OfflinePlayer player) {
        return getBalance(player.getUniqueId(), player.getName());
    }

    public void setBalance(UUID uuid, String name, double amount) {
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(uuid, name);
        p.balance = Math.max(0.0, amount);
    }

    public void addBalance(UUID uuid, String name, double amount) {
        if (amount <= 0) return;
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(uuid, name);
        p.balance += amount;
    }

    public boolean takeBalance(UUID uuid, String name, double amount) {
        if (amount <= 0) return true;
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(uuid, name);
        if (p.balance < amount) {
            return false;
        }
        p.balance -= amount;
        return true;
    }

    public int getShards(UUID uuid, String name) {
        return plugin.getDataManager().getProfile(uuid, name).shards;
    }

    public void addShards(UUID uuid, String name, int amount) {
        if (amount <= 0) return;
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(uuid, name);
        p.shards += amount;
    }

    public boolean takeShards(UUID uuid, String name, int amount) {
        if (amount <= 0) return true;
        DataManager.PlayerProfile p = plugin.getDataManager().getProfile(uuid, name);
        if (p.shards < amount) {
            return false;
        }
        p.shards -= amount;
        return true;
    }

    public List<DataManager.PlayerProfile> getBalTop(int limit) {
        List<DataManager.PlayerProfile> list = new ArrayList<>(plugin.getDataManager().getAllProfiles());
        list.sort((a, b) -> Double.compare(b.balance, a.balance));
        if (list.size() > limit) {
            return list.subList(0, limit);
        }
        return list;
    }

    public SellResult sellInventory(Player seller, Inventory inventory) {
        double totalMoney = 0.0;
        int totalItems = 0;
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack == null || stack.getType().isAir()) continue;
            if (plugin.getCustomItemManager().isCustomItem(stack)) continue;
            double unitPrice = getSellPrice(stack.getType());
            if (unitPrice <= 0.0) continue;
            totalMoney += unitPrice * stack.getAmount();
            totalItems += stack.getAmount();
            inventory.setItem(i, null);
        }
        if (totalMoney > 0.0) {
            addBalance(seller.getUniqueId(), seller.getName(), totalMoney);
        }
        return new SellResult(totalItems, totalMoney);
    }

    public record ShopItem(Material material, String displayName, double buyPrice, double sellPrice, String category) {
    }

    public record SellResult(int itemCount, double totalEarned) {
    }
}
