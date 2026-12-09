package ru.example.customtalisman;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;

public class TalismanCommand implements CommandExecutor, TabCompleter {

    private final TalismanMenuListener menuListener;

    public TalismanCommand(TalismanMenuListener menuListener) {
        this.menuListener = menuListener;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String... rawArgs) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Команда доступна только игрокам!", NamedTextColor.RED));
            return true;
        }

        List<String> args = Arrays.asList(rawArgs);
        if (args.size() < 2 || !args.get(0).equalsIgnoreCase("new")) {
            player.sendMessage(Component.text("Использование: /talisman new [Название с &цветами]", NamedTextColor.RED));
            return true;
        }

        String fullName = String.join(" ", args.subList(1, args.size()));
        menuListener.startNewSession(player, fullName);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String... rawArgs) {
        List<String> args = Arrays.asList(rawArgs);
        if (args.size() == 1) return List.of("new");
        if (args.size() == 2 && args.get(0).equalsIgnoreCase("new")) return List.of("&6&lТалисман_Зевса");
        return List.of();
    }
}
