package io.github.b0nlock.bestspectator.command;

import io.github.b0nlock.bestspectator.session.ObserverSessionManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public final class ObserveCommand implements CommandExecutor, TabCompleter {
    private final ObserverSessionManager sessions;

    public ObserveCommand(ObserverSessionManager sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player observer)) {
            sender.sendMessage("Эту команду может использовать только игрок.");
            return true;
        }
        if (args.length > 1) {
            sender.sendMessage("Использование: /observe [on|off]");
            return true;
        }

        if (!sessions.isObserving(observer.getUniqueId())) {
            observer.sendMessage("Сначала начните наблюдение за игроком.");
            return true;
        }

        boolean enabled;
        if (args.length == 0) {
            enabled = !sessions.isInventorySyncEnabled(observer.getUniqueId());
        } else if (args[0].equalsIgnoreCase("on")) {
            enabled = true;
        } else if (args[0].equalsIgnoreCase("off")) {
            enabled = false;
        } else {
            observer.sendMessage("Использование: /observe [on|off]");
            return true;
        }

        sessions.setInventorySyncEnabled(observer.getUniqueId(), enabled);
        observer.sendMessage("Синхронизация открытия инвентарей "
                + (enabled ? "включена." : "выключена."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player)) {
            return List.of();
        }
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return List.of("on", "off").stream()
                .filter(option -> option.startsWith(prefix))
                .toList();
    }
}
