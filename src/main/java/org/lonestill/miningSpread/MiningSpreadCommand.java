package org.lonestill.miningSpread;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class MiningSpreadCommand implements CommandExecutor, TabCompleter {

    private final MiningSpread plugin;
    private final MiningSpreadListener listener;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public MiningSpreadCommand(MiningSpread plugin, MiningSpreadListener listener) {
        this.plugin = plugin;
        this.listener = listener;
    }

    private void sendMessage(CommandSender sender, String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Missing message: " + key);
        sender.sendMessage(miniMessage.deserialize(prefix + message));
    }

    private void sendMessage(CommandSender sender, String key, String... placeholders) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String message = plugin.getConfig().getString("messages." + key, "Missing message: " + key);
        
        for (int i = 0; i < placeholders.length; i += 2) {
            message = message.replace(placeholders[i], placeholders[i + 1]);
        }
        
        sender.sendMessage(miniMessage.deserialize(prefix + message));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("miningspread.admin")) {
            sendMessage(sender, "no-permission");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "give":
                handleGive(sender, args);
                break;
            case "set":
                handleSet(sender, args);
                break;
            case "reload":
                handleReload(sender);
                break;
            default:
                sendHelp(sender);
                break;
        }

        return true;
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendHelp(sender);
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sendMessage(sender, "player-not-found");
            return;
        }

        int level;
        try {
            level = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            sendMessage(sender, "invalid-level");
            return;
        }

        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        listener.applyMiningSpread(book, level);
        target.getInventory().addItem(book);
        
        sendMessage(sender, "give-success", "<level>", String.valueOf(level), "<player>", target.getName());
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sendMessage(sender, "player-only");
            return;
        }

        if (args.length < 2) {
            sendHelp(sender);
            return;
        }

        int level;
        try {
            level = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sendMessage(sender, "invalid-level");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType() == Material.AIR) {
            sendMessage(sender, "hold-item");
            return;
        }

        listener.applyMiningSpread(item, level);
        sendMessage(sender, "set-success", "<level>", String.valueOf(level));
    }

    private void handleReload(CommandSender sender) {
        plugin.reloadConfig();
        sendMessage(sender, "reload");
    }

    private void sendHelp(CommandSender sender) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        sender.sendMessage(miniMessage.deserialize(prefix + plugin.getConfig().getString("messages.help-header")));
        sender.sendMessage(miniMessage.deserialize(prefix + plugin.getConfig().getString("messages.help-give")));
        sender.sendMessage(miniMessage.deserialize(prefix + plugin.getConfig().getString("messages.help-set")));
        sender.sendMessage(miniMessage.deserialize(prefix + plugin.getConfig().getString("messages.help-reload")));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("miningspread.admin")) return null;

        if (args.length == 1) {
            return Arrays.asList("give", "set", "reload").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("give")) {
                return null;
            }
            if (args[0].equalsIgnoreCase("set")) {
                return Arrays.asList("1", "2", "3", "4", "5");
            }
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return Arrays.asList("1", "2", "3", "4", "5");
        }

        return new ArrayList<>();
    }
}
