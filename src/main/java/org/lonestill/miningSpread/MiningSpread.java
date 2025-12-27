package org.lonestill.miningSpread;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class MiningSpread extends JavaPlugin {

    public static NamespacedKey MINING_SPREAD_KEY;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        MINING_SPREAD_KEY = new NamespacedKey(this, "mining_spread");
        MiningSpreadListener listener = new MiningSpreadListener(this);
        getServer().getPluginManager().registerEvents(listener, this);
        
        MiningSpreadCommand command = new MiningSpreadCommand(this, listener);
        getCommand("miningspread").setExecutor(command);
        getCommand("miningspread").setTabCompleter(command);
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
    }
}
