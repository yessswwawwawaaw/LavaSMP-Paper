package com.lavasmp.commands;

import com.lavasmp.LavaSMPPlugin;
import com.lavasmp.data.DataManager;
import com.lavasmp.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class TravelCommands implements CommandExecutor {

    private final LavaSMPPlugin plugin;

    public TravelCommands(LavaSMPPlugin plugin) {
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
            case "rtp" -> handleRtp(p, args);
            case "sethome" -> handleSetHome(p, args);
            case "home" -> handleHome(p, args);
            case "delhome" -> handleDelHome(p, args);
            case "homes" -> handleHomes(p);
            default -> false;
        };
    }

    private boolean handleRtp(Player p, String[] args) {
        if (plugin.getCombatManager().isInCombat(p)) {
            p.sendMessage(TextUtil.prefixed("&cYou cannot use /rtp while in combat!"));
            return true;
        }
        int cd = plugin.getCombatManager().getRtpCooldownRemaining(p);
        if (cd > 0 && !p.hasPermission("lavasmp.admin")) {
            p.sendMessage(TextUtil.prefixed("&c/rtp is on cooldown for &f" + cd + "s&c."));
            return true;
        }

        String key = "overworld";
        if (args.length > 0) {
            String raw = args[0].toLowerCase(Locale.ROOT);
            if (raw.startsWith("n")) key = "nether";
            else if (raw.startsWith("e")) key = "end";
        }

        World world = Bukkit.getWorld(plugin.getConfigManager().getRtpWorldName(key));
        if (world == null) {
            p.sendMessage(TextUtil.prefixed("&cDimension '&f" + key + "&c' is not loaded."));
            return true;
        }

        int minR = plugin.getConfigManager().getRtpMinRadius(key);
        int maxR = plugin.getConfigManager().getRtpMaxRadius(key);
        int maxAttempts = plugin.getConfigManager().getRtpMaxAttempts();
        p.sendMessage(TextUtil.prefixed("&eSearching for a safe location in &f" + world.getName() + "&e..."));

        attemptAsyncRtp(p, world, key, minR, maxR, maxAttempts, 1);
        return true;
    }

    private void attemptAsyncRtp(Player p, World world, String dimKey, int minR, int maxR, int maxAttempts, int attempt) {
        if (!p.isOnline()) return;
        if (attempt > maxAttempts) {
            // NO cooldown applied on failure
            p.sendMessage(TextUtil.prefixed("&cCould not find a safe location after " + maxAttempts + " attempts. Please try again! (No cooldown used)"));
            return;
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double angle = rng.nextDouble(0, Math.PI * 2.0);
        int radius = rng.nextInt(minR, Math.max(minR + 1, maxR));
        int x = (int) Math.round(Math.cos(angle) * radius);
        int z = (int) Math.round(Math.sin(angle) * radius);

        world.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline()) return;
                    Location safe = findSafeY(world, dimKey, x, z);
                    if (safe != null) {
                        plugin.getCombatManager().setRtpCooldown(p, plugin.getConfigManager().getRtpCooldownSeconds());
                        p.teleport(safe);
                        p.sendMessage(TextUtil.prefixed("&aTeleported to &f" + world.getName()
                                + " &7(&b" + safe.getBlockX() + ", " + safe.getBlockY() + ", " + safe.getBlockZ() + "&7)!"));
                    } else {
                        attemptAsyncRtp(p, world, dimKey, minR, maxR, maxAttempts, attempt + 1);
                    }
                })
        );
    }

    private Location findSafeY(World world, String dimKey, int x, int z) {
        if ("nether".equals(dimKey)) {
            // Strictly stay below Bedrock roof (y < 120)
            for (int y = 115; y >= 32; y--) {
                Block feet = world.getBlockAt(x, y, z);
                Block head = world.getBlockAt(x, y + 1, z);
                Block ground = world.getBlockAt(x, y - 1, z);
                if (isSafeGround(ground.getType()) && feet.isPassable() && head.isPassable()
                        && feet.getType() != Material.LAVA && ground.getType() != Material.BEDROCK) {
                    return new Location(world, x + 0.5, y, z + 0.5);
                }
            }
            return null;
        }
        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight() + 1) return null;
        Block ground = world.getBlockAt(x, y, z);
        if (!isSafeGround(ground.getType())) return null;
        return new Location(world, x + 0.5, y + 1.0, z + 0.5);
    }

    private boolean isSafeGround(Material mat) {
        if (mat.isAir() || !mat.isSolid()) return false;
        return switch (mat) {
            case LAVA, WATER, MAGMA_BLOCK, CACTUS, FIRE, SOUL_FIRE, CAMPFIRE, SOUL_CAMPFIRE, BEDROCK -> false;
            default -> true;
        };
    }

    private boolean handleSetHome(Player p, String[] args) {
        String name = (args.length > 0 ? args[0] : "1").toLowerCase(Locale.ROOT);
        Map<String, DataManager.HomeEntry> map = plugin.getDataManager().getHomes(p.getUniqueId());
        int max = plugin.getConfigManager().getMaxHomes();
        if (!map.containsKey(name) && map.size() >= max) {
            p.sendMessage(TextUtil.prefixed("&cYou can only have up to &f" + max + " &chomes! Delete one with /delhome <name>."));
            return true;
        }
        Location l = p.getLocation();
        map.put(name, new DataManager.HomeEntry(name, l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        p.sendMessage(TextUtil.prefixed("&aSaved home '&f" + name + "&a' (" + map.size() + "/" + max + ")."));
        return true;
    }

    private boolean handleHome(Player p, String[] args) {
        if (plugin.getCombatManager().isInCombat(p)) {
            p.sendMessage(TextUtil.prefixed("&cYou cannot teleport home while in combat!"));
            return true;
        }
        Map<String, DataManager.HomeEntry> map = plugin.getDataManager().getHomes(p.getUniqueId());
        String name = (args.length > 0 ? args[0] : "1").toLowerCase(Locale.ROOT);
        DataManager.HomeEntry entry = map.get(name);
        if (entry == null && args.length == 0 && !map.isEmpty()) {
            entry = map.values().iterator().next();
        }
        if (entry == null) {
            p.sendMessage(TextUtil.prefixed("&cHome '&f" + name + "&c' not found. Use /homes to list."));
            return true;
        }
        Location loc = entry.toLocation();
        if (loc == null) {
            p.sendMessage(TextUtil.prefixed("&cThat home's world is not loaded."));
            return true;
        }
        p.teleport(loc);
        p.sendMessage(TextUtil.prefixed("&aTeleported instantly to home '&f" + entry.name + "&a'!"));
        return true;
    }

    private boolean handleDelHome(Player p, String[] args) {
        if (args.length < 1) {
            p.sendMessage(TextUtil.prefixed("&cUsage: /delhome <name>"));
            return true;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        if (plugin.getDataManager().getHomes(p.getUniqueId()).remove(name) != null) {
            p.sendMessage(TextUtil.prefixed("&eDeleted home '&f" + name + "&e'."));
        } else {
            p.sendMessage(TextUtil.prefixed("&cHome '&f" + name + "&c' not found."));
        }
        return true;
    }

    private boolean handleHomes(Player p) {
        Map<String, DataManager.HomeEntry> map = plugin.getDataManager().getHomes(p.getUniqueId());
        if (map.isEmpty()) {
            p.sendMessage(TextUtil.prefixed("&7You have no homes set. Use &e/sethome <name>"));
            return true;
        }
        p.sendMessage(TextUtil.prefixed("&7Your homes (" + map.size() + "/" + plugin.getConfigManager().getMaxHomes()
                + "): &e" + String.join("&7, &e", map.keySet())));
        return true;
    }
}
