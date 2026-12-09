package ru.example.customtalisman;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class CustomTalisman extends JavaPlugin {

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }

        TalismanManager talismanManager = new TalismanManager(this);
        TalismanMenuListener menuListener = new TalismanMenuListener(this, talismanManager);

        Bukkit.getPluginManager().registerEvents(menuListener, this);
        Bukkit.getPluginManager().registerEvents(new TalismanEffectListener(this, talismanManager), this);

        PluginCommand cmd = getCommand("talisman");
        if (cmd != null) {
            TalismanCommand executor = new TalismanCommand(menuListener);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        getLogger().info("Плагин CustomTalisman (v" + getPluginMeta().getVersion() + ") успешно включен!");
    }
}
