package com.lavasmp.items;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public class CustomItemManager {

    private final NamespacedKey itemKey;

    public static final String PEARL_PULLER = "pearl_puller";
    public static final String AMETHYST_PICKAXE_3X3 = "amethyst_pickaxe_3x3";
    public static final String AMETHYST_SHOVEL_3X3 = "amethyst_shovel_3x3";
    public static final String SELL_WAND = "sell_wand";

    public CustomItemManager(LavaSMPPlugin plugin) {
        this.itemKey = new NamespacedKey(plugin, "lavasmp_custom_item");
    }

    public String getCustomType(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        return pdc.get(itemKey, PersistentDataType.STRING);
    }

    public boolean isCustomItem(ItemStack item) {
        return getCustomType(item) != null;
    }

    public ItemStack createPearlPuller() {
        ItemStack item = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.guiText("&d&lPearl Puller"));
        meta.lore(TextUtil.guiLore(
                "&7Hook a player or mob to yank them",
                "&7towards you in combat!",
                "&8Cooldown: &e6s",
                "",
                "&dLavaSMP Custom Gear"
        ));
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_UNBREAKABLE);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, PEARL_PULLER);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createAmethystPickaxe3x3() {
        ItemStack item = new ItemStack(Material.NETHERITE_PICKAXE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.guiText("&5&l3x3 Amethyst Pickaxe"));
        meta.lore(TextUtil.guiLore(
                "&7Mines a &d3×3 area &7on every break!",
                "&aNo self-destruct timer • Permanent",
                "&8Skips unbreakable blocks & containers",
                "",
                "&dLavaSMP Custom Gear"
        ));
        meta.addEnchant(Enchantment.EFFICIENCY, 5, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.addEnchant(Enchantment.FORTUNE, 3, true);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, AMETHYST_PICKAXE_3X3);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createAmethystShovel3x3() {
        ItemStack item = new ItemStack(Material.NETHERITE_SHOVEL);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.guiText("&5&l3x3 Amethyst Shovel"));
        meta.lore(TextUtil.guiLore(
                "&7Excavates a &d3×3 area &7of soft blocks!",
                "&aNo self-destruct timer • Permanent",
                "&8Skips unbreakable blocks & containers",
                "",
                "&dLavaSMP Custom Gear"
        ));
        meta.addEnchant(Enchantment.EFFICIENCY, 5, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, AMETHYST_SHOVEL_3X3);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createSellWand() {
        ItemStack item = new ItemStack(Material.BLAZE_ROD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.guiText("&6&lSell Wand &a(0% Tax)"));
        meta.lore(TextUtil.guiLore(
                "&7Right-click any Chest, Barrel, or",
                "&7Shulker Box to instantly sell all",
                "&7sellable items inside at &a0% tax&7!",
                "",
                "&eLavaSMP Utility"
        ));
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, SELL_WAND);
        item.setItemMeta(meta);
        return item;
    }
}
