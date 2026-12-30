package com.lavasmp.listeners;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.economy.EconomyManager;
import com.lavasmp.gui.GuiManager;
import com.lavasmp.items.CustomItemManager;
import com.lavasmp.util.TextUtil;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class PlayerListener implements Listener {

    private final LavaSMPPlugin plugin;
    private final Set<UUID> mining3x3Guard = Collections.synchronizedSet(new HashSet<>());
    private final Map<UUID, BlockFace> lastHitFace = new HashMap<>();

    public PlayerListener(LavaSMPPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------- JOIN / QUIT -------------------

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        DataManager.PlayerProfile profile = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
        profile.name = player.getName();

        plugin.getRankManager().updateTabList(player);
        plugin.getCombatManager().applyVanishVisibilityForJoiner(player);

        if (!player.hasPlayedBefore()) {
            player.sendMessage(TextUtil.color("&8&m----------------------------------------"));
            player.sendMessage(TextUtil.color("  &6&lWELCOME TO LAVASMP! &e(Paper 1.21.11)"));
            player.sendMessage(TextUtil.color("  &7• &a0% Tax Everywhere &7(/shop, /ah, /pay, /cf)"));
            player.sendMessage(TextUtil.color("  &7• &e/rtp &7for safe wilderness • &e/sethome &7(up to 5)"));
            player.sendMessage(TextUtil.color("  &7• &d/daily &7& &d/goal &7for cash + Shards rewards"));
            player.sendMessage(TextUtil.color("  &7• &b/updates &7& &b/settings &7• &c/report <player> <reason>"));
            player.sendMessage(TextUtil.color("&8&m----------------------------------------"));
        }

        // 15-second newcomer welcome bonus
        if (!profile.welcomeBonusClaimed) {
            int delaySec = plugin.getConfigManager().getNewcomerBonusDelaySeconds();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                DataManager.PlayerProfile p = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
                if (p.welcomeBonusClaimed) return;
                p.welcomeBonusClaimed = true;
                double bonusMoney = plugin.getConfigManager().getNewcomerBonusMoney();
                int bonusShards = plugin.getConfigManager().getNewcomerBonusShards();
                plugin.getEconomyManager().addBalance(player.getUniqueId(), player.getName(), bonusMoney);
                plugin.getEconomyManager().addShards(player.getUniqueId(), player.getName(), bonusShards);
                player.sendMessage(TextUtil.prefixed("&a&lWELCOME BONUS! &7You received &a"
                        + TextUtil.formatMoney(bonusMoney) + " &7and &d" + bonusShards + " Shards&7!"));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            }, delaySec * 20L);
        }

        event.joinMessage(TextUtil.color("&8[&a+&8] " + plugin.getRankManager().getRawPrefix(player) + "&f" + player.getName()));
        plugin.getDiscordWebhook().sendChatEmbed("Player Joined", "**" + player.getName() + "** joined LavaSMP.", 0x2ECC71);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (plugin.getCombatManager().isInCombat(player)) {
            UUID attackerUuid = plugin.getCombatManager().getLastAttacker(player.getUniqueId());
            player.setHealth(0.0);
            Bukkit.broadcast(TextUtil.prefixed("&c&lCOMBAT LOG! &e" + player.getName() + " &7logged out during combat and was eliminated!"));
            plugin.getDiscordWebhook().sendChatEmbed("Combat Log", "**" + player.getName() + "** combat logged and died!", 0xE74C3C);
            if (attackerUuid != null) {
                Player attacker = Bukkit.getPlayer(attackerUuid);
                if (attacker != null && attacker.isOnline()) {
                    plugin.getCombatManager().handleKill(attacker, player);
                }
            }
            plugin.getCombatManager().clearTag(player.getUniqueId());
        }
        event.quitMessage(TextUtil.color("&8[&c-&8] " + plugin.getRankManager().getRawPrefix(player) + "&f" + player.getName()));
        plugin.getDiscordWebhook().sendChatEmbed("Player Left", "**" + player.getName() + "** left LavaSMP.", 0x95A5A6);
    }

    // ------------------- CHAT / DISCORD BRIDGE -------------------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String plainMsg = TextUtil.plain(event.message()).trim();

        // Shop search prompt interception
        if (plugin.getGuiManager().isAwaitingShopSearch(player.getUniqueId())) {
            event.setCancelled(true);
            plugin.getGuiManager().setAwaitingShopSearch(player.getUniqueId(), false);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (plainMsg.equalsIgnoreCase("cancel")) {
                    plugin.getGuiManager().openShopCategories(player);
                } else {
                    plugin.getGuiManager().openShopSearchResults(player, plainMsg);
                }
            });
            return;
        }

        // Profile bio prompt interception
        if (plugin.getGuiManager().isAwaitingBioInput(player.getUniqueId())) {
            event.setCancelled(true);
            plugin.getGuiManager().setAwaitingBioInput(player.getUniqueId(), false);
            if (!plainMsg.equalsIgnoreCase("cancel")) {
                String trimmed = plainMsg.length() > 64 ? plainMsg.substring(0, 64) : plainMsg;
                DataManager.PlayerProfile p = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
                p.bio = trimmed;
                player.sendMessage(TextUtil.prefixed("&aYour bio has been updated to: &f" + trimmed));
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                DataManager.PlayerProfile p = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
                plugin.getGuiManager().openProfile(player, p);
            });
            return;
        }

        // Mute check
        DataManager.MuteRecord mute = plugin.getDataManager().getMute(player.getUniqueId());
        if (mute != null) {
            event.setCancelled(true);
            player.sendMessage(TextUtil.prefixed("&cYou are muted! Reason: &f" + mute.reason));
            return;
        }

        // Custom rank-prefixed chat format + live Discord webhook
        String rankPrefix = plugin.getRankManager().getRawPrefix(player);
        event.setCancelled(true);
        Bukkit.broadcast(TextUtil.color(rankPrefix + "&f" + player.getName() + " &8» &f" + plainMsg));

        String discordName = TextUtil.stripColor(rankPrefix) + player.getName();
        plugin.getDiscordWebhook().sendChatMessage(discordName, plainMsg);
    }

    // ------------------- COMBAT / DEATH -------------------

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && event.getDamager() instanceof Player attacker) {
            if (victim.equals(attacker)) return;
            if (plugin.getCombatManager().isVanished(attacker)) {
                event.setCancelled(true);
                return;
            }
            if (plugin.getDataManager().isFrozen(victim.getUniqueId()) || plugin.getDataManager().isFrozen(attacker.getUniqueId())) {
                event.setCancelled(true);
                return;
            }
            plugin.getCombatManager().tag(victim, attacker);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        plugin.getCombatManager().clearTag(victim.getUniqueId());

        DataManager.PlayerProfile vp = plugin.getDataManager().getProfile(victim.getUniqueId(), victim.getName());
        if (vp.isSettingEnabled("death_coords")) {
            Location loc = victim.getLocation();
            victim.sendMessage(TextUtil.prefixed("&7Death coords: &b" + loc.getWorld().getName()
                    + " &f(" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")"));
        }

        if (killer != null && !killer.equals(victim)) {
            plugin.getCombatManager().handleKill(killer, victim);
            String customMsg = plugin.getCombatManager().pickKillMessage(killer.getName(), victim.getName());
            event.deathMessage(TextUtil.color(customMsg));
            plugin.getDiscordWebhook().sendChatEmbed("PvP Elimination",
                    TextUtil.stripColor(customMsg), 0xE74C3C);
        } else {
            String plainDeath = TextUtil.plain(event.deathMessage());
            vp.deaths++;
            vp.killstreak = 0;
            if (!plainDeath.isBlank()) {
                plugin.getDiscordWebhook().sendChatEmbed("Player Died", plainDeath, 0x7F8C8D);
            }
        }
    }

    // ------------------- FREEZE & COMBAT COMMAND BLOCK -------------------

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!plugin.getDataManager().isFrozen(event.getPlayer().getUniqueId())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            event.setTo(from);
            event.getPlayer().sendActionBar(TextUtil.color("&b&l❄ You are frozen by staff!"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String lower = event.getMessage().toLowerCase(Locale.ROOT).trim();
        String root = lower.split(" ")[0];

        if (plugin.getCombatManager().isInCombat(player)) {
            if (Set.of("/shop", "/rtp", "/wild", "/home", "/sethome", "/ah", "/auction", "/cf", "/duel", "/duelaccept").contains(root)) {
                event.setCancelled(true);
                player.sendMessage(TextUtil.prefixed("&cYou cannot use " + root + " while in combat! ("
                        + plugin.getCombatManager().getRemainingCombatSeconds(player) + "s)"));
                return;
            }
        }

        // Staff command webhook logging
        if (plugin.getRankManager().isStaff(player)) {
            Set<String> logged = Set.of(
                    "/setmoney", "/removemoney", "/clear", "/ci", "/freeze", "/unfreeze",
                    "/mute", "/unmute", "/warn", "/kick", "/ban", "/unban", "/vanish",
                    "/invsee", "/clearchat", "/broadcast", "/rankset", "/sellwand"
            );
            if (logged.contains(root)) {
                plugin.getDiscordWebhook().sendStaffLog(
                        "Staff Command",
                        "**Staff:** " + player.getName() + "\n**Command:** `" + event.getMessage() + "`",
                        0x3498DB
                );
            }
        }
    }

    // ------------------- PEARL PULLER & SELL WAND -------------------

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && event.getBlockFace() != null) {
            lastHitFace.put(event.getPlayer().getUniqueId(), event.getBlockFace());
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null) return;

        ItemStack item = event.getItem();
        if (item == null) return;
        String type = plugin.getCustomItemManager().getCustomType(item);
        if (!CustomItemManager.SELL_WAND.equals(type)) return;

        if (block.getState() instanceof Container container) {
            event.setCancelled(true);
            EconomyManager.SellResult res = plugin.getEconomyManager().sellInventory(event.getPlayer(), container.getInventory());
            if (res.itemCount() <= 0) {
                event.getPlayer().sendMessage(TextUtil.prefixed("&eNo sellable items found in that container."));
            } else {
                event.getPlayer().sendMessage(TextUtil.prefixed("&aSold &f" + res.itemCount()
                        + " items &afor &f" + TextUtil.formatExactMoney(res.totalEarned()) + " &8(0% tax)!"));
                event.getPlayer().playSound(event.getPlayer().getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            }
        }
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        boolean isPuller = CustomItemManager.PEARL_PULLER.equals(plugin.getCustomItemManager().getCustomType(main))
                || CustomItemManager.PEARL_PULLER.equals(plugin.getCustomItemManager().getCustomType(off));
        if (!isPuller) return;

        if (event.getState() == PlayerFishEvent.State.CAUGHT_ENTITY) {
            Entity caught = event.getCaught();
            if (caught == null) return;
            if (!plugin.getCombatManager().canUsePearlPuller(player)) {
                player.sendMessage(TextUtil.prefixed("&cPearl Puller is on cooldown!"));
                return;
            }
            plugin.getCombatManager().setPearlPullerCooldown(player, 6);
            Vector pull = player.getLocation().toVector().subtract(caught.getLocation().toVector()).normalize().multiply(1.45);
            pull.setY(Math.max(0.4, Math.min(0.8, pull.getY() + 0.35)));
            caught.setVelocity(pull);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_PEARL_THROW, 1f, 0.9f);
            if (caught instanceof Player target) {
                plugin.getCombatManager().tag(target, player);
                target.sendMessage(TextUtil.prefixed("&d" + player.getName() + " &7yanked you with a &dPearl Puller&7!"));
            }
        }
    }

    // ------------------- BLOCK BREAK: 3x3 AMETHYST & WEEKLY GOAL -------------------

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        DataManager.PlayerProfile profile = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
        profile.blocksMined++;

        // Weekly 50,000-block shared mining goal
        long before = plugin.getDataManager().getGoalBlocks();
        plugin.getDataManager().incrementGoalBlocks(1);
        long after = plugin.getDataManager().getGoalBlocks();
        long target = plugin.getConfigManager().getGoalTargetBlocks();
        if (before < target && after >= target) {
            long boostMs = plugin.getConfigManager().getGoalBoostHours() * 3_600_000L;
            plugin.getDataManager().setShardBoostUntilMillis(System.currentTimeMillis() + boostMs);
            Bukkit.broadcast(TextUtil.prefixed("&d&lWEEKLY GOAL REACHED! &f" + target
                    + " blocks mined! &a2x Shards Boost &7is now active for &e"
                    + plugin.getConfigManager().getGoalBoostHours() + " hours&7!"));
            plugin.getDiscordWebhook().sendChatEmbed("Weekly Goal Reached!",
                    "LavaSMP hit **" + target + " blocks mined**! 2x Shards boost is live for 48 hours!", 0x9B59B6);
        }

        // Random shard drop while mining
        double chance = plugin.getConfigManager().getShardDropChance();
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            int drop = plugin.getDataManager().isShardBoostActive() ? 2 : 1;
            plugin.getEconomyManager().addShards(player.getUniqueId(), player.getName(), drop);
            player.sendActionBar(TextUtil.color("&d+" + drop + " Shard" + (drop > 1 ? "s" : "")
                    + (plugin.getDataManager().isShardBoostActive() ? " &a(2x Boost!)" : "")));
        }

        // 3x3 Amethyst Pickaxe / Shovel
        if (mining3x3Guard.contains(player.getUniqueId())) return;
        ItemStack tool = player.getInventory().getItemInMainHand();
        String customType = plugin.getCustomItemManager().getCustomType(tool);
        if (!CustomItemManager.AMETHYST_PICKAXE_3X3.equals(customType)
                && !CustomItemManager.AMETHYST_SHOVEL_3X3.equals(customType)) {
            return;
        }

        Block center = event.getBlock();
        BlockFace face = lastHitFace.getOrDefault(player.getUniqueId(), BlockFace.UP);
        boolean verticalAxis = (face == BlockFace.UP || face == BlockFace.DOWN);
        boolean eastWest = (face == BlockFace.EAST || face == BlockFace.WEST);

        mining3x3Guard.add(player.getUniqueId());
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    Block rel;
                    if (verticalAxis) {
                        rel = center.getRelative(a, 0, b);
                    } else if (eastWest) {
                        rel = center.getRelative(0, a, b);
                    } else {
                        rel = center.getRelative(a, b, 0);
                    }
                    if (rel.getType().isAir()) continue;
                    if (rel.getType().getHardness() < 0) continue;
                    if (rel.getState() instanceof Container) continue;
                    if (plugin.getEconomyManager().isBannedMaterial(rel.getType())) continue;
                    if (CustomItemManager.AMETHYST_SHOVEL_3X3.equals(customType) && !isShovelable(rel.getType())) continue;
                    rel.breakNaturally(tool);
                }
            }
        } finally {
            mining3x3Guard.remove(player.getUniqueId());
        }
    }

    private boolean isShovelable(Material mat) {
        String n = mat.name();
        return n.contains("DIRT") || n.contains("GRASS") || n.contains("SAND") || n.contains("GRAVEL")
                || n.contains("CLAY") || n.contains("SOUL") || n.contains("SNOW") || n.contains("MUD")
                || n.contains("MYCELIUM") || n.contains("PODZOL");
    }

    // ------------------- GUI CLICK ROUTING -------------------

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder == null) return;

        // Trash allows moving items freely so players can discard them
        if (holder instanceof GuiManager.TrashHolder) {
            return;
        }

        boolean isOurGui = holder instanceof GuiManager.ShopCategoryHolder
                || holder instanceof GuiManager.ShopItemsHolder
                || holder instanceof GuiManager.ShardShopHolder
                || holder instanceof GuiManager.AuctionHolder
                || holder instanceof GuiManager.ProfileHolder
                || holder instanceof GuiManager.UpdatesHolder
                || holder instanceof GuiManager.SettingsHolder
                || holder instanceof GuiManager.ReportsHolder;

        if (!isOurGui) return;
        event.setCancelled(true);
        if (event.getRawSlot() >= event.getInventory().getSize()) return;

        int slot = event.getRawSlot();

        if (holder instanceof GuiManager.ShopCategoryHolder) {
            switch (slot) {
                case 10 -> plugin.getGuiManager().openShopCategory(player, "ores");
                case 11 -> plugin.getGuiManager().openShopCategory(player, "blocks");
                case 12 -> plugin.getGuiManager().openShopCategory(player, "farming");
                case 13 -> plugin.getGuiManager().openShopCategory(player, "mobs");
                case 14 -> plugin.getGuiManager().openShopCategory(player, "pvp");
                case 16 -> {
                    player.closeInventory();
                    plugin.getGuiManager().setAwaitingShopSearch(player.getUniqueId(), true);
                    player.sendMessage(TextUtil.prefixed("&dType an item name in chat to search the shop (or &fcancel&d):"));
                }
            }
            return;
        }

        if (holder instanceof GuiManager.ShopItemsHolder shopHolder) {
            if (slot == 49) {
                plugin.getGuiManager().openShopCategories(player);
                return;
            }
            EconomyManager.ShopItem item = shopHolder.slotMap.get(slot);
            if (item == null) return;

            ClickType click = event.getClick();
            if (click.isLeftClick()) {
                int amount = click.isShiftClick() ? 16 : 1;
                double cost = item.buyPrice() * amount;
                if (!plugin.getEconomyManager().takeBalance(player.getUniqueId(), player.getName(), cost)) {
                    player.sendMessage(TextUtil.prefixed("&cNot enough money! Need &f" + TextUtil.formatExactMoney(cost)));
                    return;
                }
                Map<Integer, ItemStack> left = player.getInventory().addItem(new ItemStack(item.material(), amount));
                for (ItemStack rem : left.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), rem);
                }
                player.sendMessage(TextUtil.prefixed("&aBought &f" + amount + "x " + item.displayName()
                        + " &afor &f" + TextUtil.formatExactMoney(cost) + " &8(0% tax)"));
            } else if (click.isRightClick()) {
                if (click.isShiftClick()) {
                    int sold = 0;
                    for (int i = 0; i < player.getInventory().getSize(); i++) {
                        ItemStack s = player.getInventory().getItem(i);
                        if (s != null && s.getType() == item.material() && !plugin.getCustomItemManager().isCustomItem(s)) {
                            sold += s.getAmount();
                            player.getInventory().setItem(i, null);
                        }
                    }
                    if (sold <= 0) {
                        player.sendMessage(TextUtil.prefixed("&cYou don't have any " + item.displayName() + " to sell."));
                        return;
                    }
                    double earn = sold * item.sellPrice();
                    plugin.getEconomyManager().addBalance(player.getUniqueId(), player.getName(), earn);
                    player.sendMessage(TextUtil.prefixed("&aSold &f" + sold + "x " + item.displayName()
                            + " &afor &f" + TextUtil.formatExactMoney(earn) + " &8(0% tax)"));
                } else {
                    if (!removeOne(player, item.material())) {
                        player.sendMessage(TextUtil.prefixed("&cYou don't have a " + item.displayName() + " to sell."));
                        return;
                    }
                    plugin.getEconomyManager().addBalance(player.getUniqueId(), player.getName(), item.sellPrice());
                    player.sendMessage(TextUtil.prefixed("&aSold &f1x " + item.displayName()
                            + " &afor &f" + TextUtil.formatExactMoney(item.sellPrice()) + " &8(0% tax)"));
                }
            }
            return;
        }

        if (holder instanceof GuiManager.ShardShopHolder) {
            switch (slot) {
                case 10 -> buyShardItem(player, 150, plugin.getCustomItemManager().createPearlPuller(), "Pearl Puller");
                case 11 -> buyShardItem(player, 250, plugin.getCustomItemManager().createAmethystPickaxe3x3(), "3x3 Amethyst Pickaxe");
                case 12 -> buyShardItem(player, 200, plugin.getCustomItemManager().createAmethystShovel3x3(), "3x3 Amethyst Shovel");
                case 14 -> buyShardItem(player, 120, plugin.getCustomItemManager().createSellWand(), "Sell Wand");
                case 16 -> {
                    if (!plugin.getEconomyManager().takeShards(player.getUniqueId(), player.getName(), 75)) {
                        player.sendMessage(TextUtil.prefixed("&cYou need &d75 Shards&c!"));
                        return;
                    }
                    plugin.getEconomyManager().addBalance(player.getUniqueId(), player.getName(), 50_000.0);
                    player.sendMessage(TextUtil.prefixed("&aExchanged &d75 Shards &afor &f$50,000&a!"));
                    plugin.getGuiManager().openShardShop(player);
                }
            }
            return;
        }

        if (holder instanceof GuiManager.AuctionHolder ahHolder) {
            Integer id = ahHolder.slotToListingId.get(slot);
            if (id == null) return;
            DataManager.AuctionListing listing = plugin.getDataManager().getAuctions().get(id);
            if (listing == null) {
                player.sendMessage(TextUtil.prefixed("&cThat listing is no longer available."));
                plugin.getGuiManager().openAuctionHouse(player);
                return;
            }
            if (listing.sellerUuid.equals(player.getUniqueId())) {
                plugin.getDataManager().getAuctions().remove(id);
                Map<Integer, ItemStack> left = player.getInventory().addItem(listing.item);
                for (ItemStack rem : left.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), rem);
                }
                player.sendMessage(TextUtil.prefixed("&eCancelled AH listing #" + id + " and reclaimed your item."));
                plugin.getGuiManager().openAuctionHouse(player);
                return;
            }
            if (!plugin.getEconomyManager().takeBalance(player.getUniqueId(), player.getName(), listing.price)) {
                player.sendMessage(TextUtil.prefixed("&cYou need &f" + TextUtil.formatExactMoney(listing.price) + " &cto buy this!"));
                return;
            }
            plugin.getDataManager().getAuctions().remove(id);
            plugin.getEconomyManager().addBalance(listing.sellerUuid, listing.sellerName, listing.price);
            Map<Integer, ItemStack> left = player.getInventory().addItem(listing.item);
            for (ItemStack rem : left.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rem);
            }
            player.sendMessage(TextUtil.prefixed("&aPurchased AH listing #" + id + " for &f"
                    + TextUtil.formatExactMoney(listing.price) + " &8(0% tax)!"));
            Player seller = Bukkit.getPlayer(listing.sellerUuid);
            if (seller != null && seller.isOnline()) {
                seller.sendMessage(TextUtil.prefixed("&a" + player.getName() + " bought your AH listing #" + id
                        + " for &f" + TextUtil.formatExactMoney(listing.price) + " &8(0% tax)!"));
            }
            plugin.getGuiManager().openAuctionHouse(player);
            return;
        }

        if (holder instanceof GuiManager.ProfileHolder profileHolder) {
            if (slot == 16 && profileHolder.targetUuid.equals(player.getUniqueId())) {
                player.closeInventory();
                plugin.getGuiManager().setAwaitingBioInput(player.getUniqueId(), true);
                player.sendMessage(TextUtil.prefixed("&eType your new bio in chat (max 64 chars, or &fcancel&e):"));
            }
            return;
        }

        if (holder instanceof GuiManager.SettingsHolder) {
            DataManager.PlayerProfile p = plugin.getDataManager().getProfile(player.getUniqueId(), player.getName());
            String key = switch (slot) {
                case 10 -> "chat_sounds";
                case 11 -> "kill_messages";
                case 13 -> "death_coords";
                case 15 -> "duel_requests";
                case 16 -> "pay_notifications";
                default -> null;
            };
            if (key != null) {
                p.toggleSetting(key);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.1f);
                plugin.getGuiManager().openSettings(player);
            }
            return;
        }

        if (holder instanceof GuiManager.ReportsHolder reportsHolder) {
            Integer ticketId = reportsHolder.slotToTicketId.get(slot);
            if (ticketId == null) return;
            DataManager.ReportTicket ticket = plugin.getDataManager().getReports().get(ticketId);
            if (ticket == null) return;
            if (event.getClick().isRightClick()) {
                ticket.resolved = true;
                ticket.resolvedBy = player.getName();
                player.sendMessage(TextUtil.prefixed("&aMarked report #" + ticketId + " as resolved."));
                plugin.getGuiManager().openReports(player);
            } else {
                World w = Bukkit.getWorld(ticket.world);
                if (w != null) {
                    player.teleport(new Location(w, ticket.x + 0.5, ticket.y, ticket.z + 0.5));
                    player.sendMessage(TextUtil.prefixed("&aTeleported to report #" + ticketId + " coords."));
                }
            }
        }
    }

    private void buyShardItem(Player player, int cost, ItemStack item, String name) {
        if (!plugin.getEconomyManager().takeShards(player.getUniqueId(), player.getName(), cost)) {
            player.sendMessage(TextUtil.prefixed("&cYou need &d" + cost + " Shards&c!"));
            return;
        }
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        for (ItemStack rem : left.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rem);
        }
        player.sendMessage(TextUtil.prefixed("&aPurchased &d" + name + " &afor &d" + cost + " Shards&a!"));
        plugin.getGuiManager().openShardShop(player);
    }

    private boolean removeOne(Player player, Material mat) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s != null && s.getType() == mat && !plugin.getCustomItemManager().isCustomItem(s)) {
                if (s.getAmount() == 1) {
                    player.getInventory().setItem(i, null);
                } else {
                    s.setAmount(s.getAmount() - 1);
                }
                return true;
            }
        }
        return false;
    }
}
