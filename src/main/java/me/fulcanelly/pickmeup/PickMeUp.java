package me.fulcanelly.pickmeup;

import lombok.Getter;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;

public final class PickMeUp extends JavaPlugin {
    @Getter
    private volatile Settings settings; // replaced on reload, read from every Folia region thread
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
            warnObsoleteSections(config);
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Could not read config.yml, using defaults: " + e.getMessage());
        }
        settings = Settings.load(config, getLogger());
    }

    /** Sections left over from the old plugin's config that this version no longer uses. */
    private void warnObsoleteSections(YamlConfiguration config) {
        if (config.isSet("generalSettings")) {
            getLogger().warning("config.yml: 'generalSettings' is no longer used and can be removed.");
        }
        if (config.isSet("carrySettings.throwForce")) {
            getLogger().warning("config.yml: 'carrySettings.throwForce' is no longer used and can be removed.");
        }
    }
}
