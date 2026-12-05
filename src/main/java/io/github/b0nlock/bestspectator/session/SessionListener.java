package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class SessionListener implements Listener {
    private final JavaPlugin plugin;
    private final ObserverSessionManager sessions;

    public SessionListener(JavaPlugin plugin, ObserverSessionManager sessions) {
        this.plugin = plugin;
        this.sessions = sessions;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        sessions.stop(player.getUniqueId());
        sessions.stopWatchingTarget(player.getUniqueId());
        sessions.refreshVisibility();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        sessions.stop(player.getUniqueId());
        sessions.stopWatchingTarget(player.getUniqueId());
    }

    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        sessions.onPlayerJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetTeleport(PlayerTeleportEvent event) {
        scheduleFollow(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        scheduleFollow(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Player target = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> sessions.syncTargetGameMode(target));
    }

    private void scheduleFollow(Player target) {
        plugin.getServer().getScheduler().runTask(plugin, () -> sessions.followTarget(target));
    }
}
