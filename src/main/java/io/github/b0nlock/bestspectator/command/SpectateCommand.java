package io.github.b0nlock.bestspectator.command;

import io.github.b0nlock.bestspectator.session.ObserverSessionManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SpectateCommand implements CommandExecutor, TabCompleter {
    private final ObserverSessionManager sessions;

    public SpectateCommand(ObserverSessionManager sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player observer)) {
                sender.sendMessage("Эту команду может использовать только игрок.");
                return true;
            }
            if (sessions.stop(observer.getUniqueId())) {
                sender.sendMessage("Режим наблюдения завершён.");
            } else {
                sender.sendMessage("Вы сейчас ни за кем не наблюдаете.");
            }
            return true;
        }
        if (args.length == 2) {
            if (!sender.hasPermission("bestspectator.observe.assign")) {
                sender.sendMessage("У вас нет права назначать наблюдение другому игроку.");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[0]);
            Player observer = Bukkit.getPlayerExact(args[1]);
            if (target == null || observer == null) {
                sender.sendMessage("Игрок не найден или не в сети.");
                return true;
            }
            startWatching(sender, observer, target, true);
            return true;
        }
        if (args.length != 1) {
            sender.sendMessage("Использование: /spectate [игрок] [наблюдатель]");
            return true;
        }
        if (!(sender instanceof Player observer)) {
            sender.sendMessage("Эту команду может использовать только игрок.");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage("Игрок не найден или не в сети.");
            return true;
        }
        if (!observer.getUniqueId().equals(target.getUniqueId())
                && !sender.hasPermission("bestspectator.observe.others")) {
            sender.sendMessage("У вас нет права наблюдать за другими игроками.");
            return true;
        }

        startWatching(sender, observer, target, false);
        return true;
    }

    private void startWatching(CommandSender sender, Player observer, Player target, boolean assigned) {
        try {
            sessions.start(observer, target);
            if (assigned) {
                sender.sendMessage(observer.getName() + " теперь наблюдает за игроком " + target.getName() + ".");
                if (!sender.equals(observer)) {
                    observer.sendMessage("Вы начали наблюдать за игроком " + target.getName() + ".");
                }
            } else {
                sender.sendMessage("Вы наблюдаете за игроком " + target.getName() + ".");
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            sender.sendMessage(exception.getMessage());
        } catch (RuntimeException exception) {
            Bukkit.getLogger().severe("Could not start BestSpectator session: " + exception.getMessage());
            sender.sendMessage("Не удалось начать наблюдение. Подробности записаны в лог сервера.");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 2) {
            if (!sender.hasPermission("bestspectator.observe.assign")) {
                return List.of();
            }
            return onlinePlayerNames(args[1]);
        }
        if (!(sender instanceof Player player) || args.length != 1) {
            return List.of();
        }

        return Bukkit.getOnlinePlayers().stream()
                .filter(target -> !target.getUniqueId().equals(player.getUniqueId()))
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
    }

    private List<String> onlinePlayerNames(String argument) {
        String prefix = argument.toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();
        Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .forEach(suggestions::add);
        return suggestions;
    }
}
