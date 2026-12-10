package dev.portfolio.cmd;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Scans registered objects for {@link Command}-annotated methods and bridges
 * them to Bukkit's command executor / tab completer API.
 */
public final class CommandRegistry implements CommandExecutor, TabCompleter {
    private final JavaPlugin plugin;
    private final Map<String, Handler> handlers = new HashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    private record Handler(Object holder, Method method, Command meta) {
    }

    public CommandRegistry(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void register(Object holder) {
        for (Method method : holder.getClass().getDeclaredMethods()) {
            Command meta = method.getAnnotation(Command.class);
            if (meta == null) {
                continue;
            }
            if (method.getParameterCount() != 2
                    || method.getParameterTypes()[0] != CommandSender.class
                    || method.getParameterTypes()[1] != String[].class) {
                plugin.getLogger().warning("Skipping @Command method with invalid signature: " + method);
                continue;
            }
            method.setAccessible(true);
            String name = meta.name().toLowerCase(Locale.ROOT);
            handlers.put(name, new Handler(holder, method, meta));

            PluginCommand command = plugin.getCommand(name);
            if (command == null) {
                plugin.getLogger().warning("Command not declared in plugin.yml: " + name);
                continue;
            }
            command.setExecutor(this);
            command.setTabCompleter(this);
        }
    }

    public int size() {
        return handlers.size();
    }

    @Override
    public boolean onCommand(CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
        Handler handler = handlers.get(command.getName().toLowerCase(Locale.ROOT));
        if (handler == null) {
            return false;
        }
        Command meta = handler.meta();

        if (!hasPermission(sender, meta.permission())) {
            sender.sendMessage(Component.text("You do not have permission: " + meta.permission(), NamedTextColor.RED));
            return true;
        }

        if (sender instanceof Player player && meta.cooldown() > 0
                && !sender.hasPermission("framework.cooldown.bypass")) {
            long remaining = remainingCooldown(player.getUniqueId(), meta.name(), meta.cooldown());
            if (remaining > 0) {
                sender.sendMessage(Component.text(
                        "Please wait " + remaining + "s before using /" + meta.name() + " again.",
                        NamedTextColor.RED));
                return true;
            }
        }

        try {
            handler.method().invoke(handler.holder(), sender, args);
        } catch (ReflectiveOperationException ex) {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            plugin.getLogger().severe("Command /" + meta.name() + " failed: " + cause);
            sender.sendMessage(Component.text("Command failed. Check the console for details.", NamedTextColor.RED));
        }
        return true;
    }

    private long remainingCooldown(UUID playerId, String command, int cooldownSeconds) {
        long now = System.currentTimeMillis();
        Map<String, Long> playerCooldowns = cooldowns.computeIfAbsent(playerId, ignored -> new HashMap<>());
        playerCooldowns.entrySet().removeIf(entry -> entry.getValue() <= now);

        Long expiry = playerCooldowns.get(command);
        if (expiry != null && expiry > now) {
            return (expiry - now + 999L) / 1000L;
        }
        playerCooldowns.put(command, now + cooldownSeconds * 1000L);
        return 0;
    }

    /** Permission check helper used by the dispatcher and available to command authors. */
    public static boolean hasPermission(CommandSender sender, String node) {
        return node == null || node.isBlank() || sender.hasPermission(node);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, org.bukkit.command.Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return plugin.getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
