package dev.portfolio.cmd;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

public final class SampleCommands {
    @Command(
            name = "hello",
            permission = "framework.hello",
            cooldown = 3,
            usage = "/hello [name]",
            description = "Sample annotation-driven command"
    )
    public void hello(CommandSender sender, String[] args) {
        String target = args.length > 0 ? args[0] : sender.getName();
        sender.sendMessage(Component.text(
                "Hello, " + target + "! This command was discovered by CommandRegistry.",
                NamedTextColor.AQUA));
        sender.sendMessage(Component.text(
                "sender=" + sender.getName() + " cooldown=3s permission=framework.hello",
                NamedTextColor.GRAY));
    }
}
