package dev.portfolio.cmd;

import org.bukkit.plugin.java.JavaPlugin;

public final class FrameworkPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        CommandRegistry registry = new CommandRegistry(this);
        registry.register(new SampleCommands());
        getLogger().info("Registered " + registry.size() + " annotated command(s).");
    }
}
