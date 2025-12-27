package org.lonestill.miningSpread;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class MiningSpreadListener implements Listener {

    private final MiningSpread plugin;
    private final Random random = new Random();
    private static final String ENCHANT_NAME = "Mining Spread";

    private boolean isBreaking = false;

    public MiningSpreadListener(MiningSpread plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isBreaking) return;

        Player player = event.getPlayer();
        
        boolean requireNoSneak = plugin.getConfig().getBoolean("require-no-sneak", true);
        if (requireNoSneak && player.isSneaking()) return;
        
        if (player.getGameMode() == GameMode.CREATIVE) return;

        int totalEnchantLevel = getTotalSpreadLevel(player);
        if (totalEnchantLevel <= 0) return;

        Block centralBlock = event.getBlock();
        Material targetType = centralBlock.getType();

        if (!isMinableResource(targetType)) return;

        ItemStack tool = player.getInventory().getItemInMainHand();

        int blocksToBreak = totalEnchantLevel + random.nextInt(totalEnchantLevel + 1);

        int limit = plugin.getConfig().getInt("max-blocks-limit", 15);
        blocksToBreak = Math.min(limit, blocksToBreak);

        List<Block> candidates = new ArrayList<>();
        int radius = 1;

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;

                    Block rel = centralBlock.getRelative(x, y, z);
                    if (rel.getType() == targetType) {
                        candidates.add(rel);
                    }
                }
            }
        }

        Collections.shuffle(candidates);

        isBreaking = true;
        try {
            int brokenCount = 0;

            Damageable itemMeta = (Damageable) tool.getItemMeta();
            boolean hasDurability = itemMeta != null && !itemMeta.isUnbreakable();
            int unbreakingLvl = tool.getEnchantmentLevel(Enchantment.DURABILITY);
            boolean shouldConsumeDurability = plugin.getConfig().getBoolean("consume-durability", true);

            for (Block block : candidates) {
                if (brokenCount >= blocksToBreak) break;

                BlockBreakEvent checkEvent = new BlockBreakEvent(block, player);
                Bukkit.getPluginManager().callEvent(checkEvent);
                if (checkEvent.isCancelled()) continue;

                block.breakNaturally(tool);

                player.getWorld().playSound(block.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 1.5f + (random.nextFloat() * 0.5f));
                player.getWorld().spawnParticle(Particle.BLOCK_CRACK, block.getLocation().add(0.5, 0.5, 0.5), 10, 0.2, 0.2, 0.2, block.getBlockData());

                if (hasDurability && shouldConsumeDurability) {
                    if (random.nextInt(unbreakingLvl + 1) == 0) {
                        itemMeta.setDamage(itemMeta.getDamage() + 1);
                    }

                    if (itemMeta.getDamage() >= tool.getType().getMaxDurability()) {
                        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);
                        tool.setAmount(0);
                        break;
                    }
                }

                brokenCount++;
            }

            if (tool.getAmount() > 0 && hasDurability && shouldConsumeDurability) {
                tool.setItemMeta(itemMeta);
            }

        } finally {
            isBreaking = false;
        }
    }

    private int getTotalSpreadLevel(Player player) {
        int level = 0;
        level += getStoredLevel(player.getInventory().getItemInMainHand());

        for (ItemStack armor : player.getInventory().getArmorContents()) {
            level += getStoredLevel(armor);
        }
        return level;
    }

    private int getStoredLevel(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) return 0;
        Integer level = item.getItemMeta().getPersistentDataContainer().get(MiningSpread.MINING_SPREAD_KEY, PersistentDataType.INTEGER);
        return level != null ? level : 0;
    }

    private boolean isMinableResource(Material mat) {
        String name = mat.name();
        List<String> resources = plugin.getConfig().getStringList("minable-resources");
        
        if (!resources.isEmpty()) {
            for (String res : resources) {
                if (name.contains(res)) return true;
                if (mat.name().equalsIgnoreCase(res)) return true;
            }
            return false;
        }

        return name.contains("ORE") ||
                name.contains("LOG") ||
                name.contains("WOOD") && !name.contains("PLANKS") ||
                name.contains("STONE") ||
                name.contains("DEEPSLATE") ||
                mat == Material.NETHERRACK ||
                mat == Material.END_STONE ||
                mat == Material.CLAY ||
                mat == Material.GRAVEL ||
                mat == Material.OBSIDIAN;
    }

    @EventHandler
    public void onEnchant(EnchantItemEvent event) {
        ItemStack item = event.getItem();
        if (isApplicable(item)) {
            double chance = plugin.getConfig().getDouble("enchant-chance", 0.5);
            int minLevel = plugin.getConfig().getInt("min-enchant-level", 20);

            if (event.getExpLevelCost() >= minLevel && random.nextDouble() <= chance) {
                int level = random.nextInt(2) + 1;
                applyMiningSpread(item, level);
            }
        }
    }

    @EventHandler
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack first = event.getInventory().getItem(0);
        ItemStack second = event.getInventory().getItem(1);

        if (first == null || second == null) return;
        
        int level1 = getStoredLevel(first);
        int level2 = getStoredLevel(second);

        if (level1 > 0 || level2 > 0) {
            if (!isApplicable(first)) return;

            ItemStack result = first.clone();
            int newLevel;

            if (level1 == level2) {
                newLevel = Math.min(5, level1 + 1);
            } else {
                newLevel = Math.max(level1, level2);
            }

            if (newLevel > 0) {
                applyMiningSpread(result, newLevel);

                ItemMeta meta = result.getItemMeta();
                if (meta instanceof org.bukkit.inventory.meta.Repairable repairable) {
                    repairable.setRepairCost(repairable.getRepairCost() + 2);
                    result.setItemMeta(meta);
                }

                event.setResult(result);
            }
        }
    }

    public void applyMiningSpread(ItemStack item, int level) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        
        meta.getPersistentDataContainer().set(MiningSpread.MINING_SPREAD_KEY, PersistentDataType.INTEGER, level);

        List<Component> lore = meta.hasLore() ? meta.lore() : new ArrayList<>();
        if (lore == null) lore = new ArrayList<>();

        lore.removeIf(line -> PlainTextComponentSerializer.plainText().serialize(line).contains(ENCHANT_NAME));

        lore.add(0, Component.text(ENCHANT_NAME + " " + toRoman(level))
                .color(NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));

        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }

    private boolean isApplicable(ItemStack item) {
        Material type = item.getType();
        String name = type.name();
        return name.contains("PICKAXE") || name.contains("AXE") || name.contains("SHOVEL") || name.contains("HOE") ||
                name.contains("HELMET") || name.contains("CHESTPLATE") ||
                name.contains("LEGGINGS") || name.contains("BOOTS") ||
                type == Material.ENCHANTED_BOOK;
    }
}