package me.fulcanelly.pickmeup;

import lombok.Getter;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;

public final class PickMeUp extends JavaPlugin {
    @Getter
    private Settings settings;
    private CarryListener carryListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        carryListener = new CarryListener(this);
        getServer().getPluginManager().registerEvents(carryListener, this);

        PickMeUpCommand command = new PickMeUpCommand(this);
        getCommand("pickmeup").setExecutor(command);
        getCommand("pickmeup").setTabCompleter(command);
    }

    @Override
    public void onDisable() {
        if (carryListener != null) {
            carryListener.dropAll();
        }
    }

    /**
     * Loads config.yml ourselves instead of via getConfig(): configs written by the old plugin contain
     * "==: pickMeUpXxxSettings" serialization tags whose classes no longer exist, which makes Bukkit throw.
     * Dropping those lines leaves plain nested sections that parse fine.
     */
    public void reloadSettings() {
        YamlConfiguration config = new YamlConfiguration();
        try {
            String yaml = Files.readString(getDataFolder().toPath().resolve("config.yml"));
            config.loadFromString(yaml.replaceAll("(?m)^\\s*==:.*$", ""));
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Could not read config.yml, using defaults: " + e.getMessage());
        }
        settings = Settings.load(config, getLogger());
    }
}
