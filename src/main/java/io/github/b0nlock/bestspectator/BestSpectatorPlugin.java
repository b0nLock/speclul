package io.github.b0nlock.bestspectator;

import io.github.b0nlock.bestspectator.command.ObserveCommand;
import io.github.b0nlock.bestspectator.command.SpectateCommand;
import io.github.b0nlock.bestspectator.session.BoatDriverSeatPlaceholder;
import io.github.b0nlock.bestspectator.session.ItemUseMetadataSynchronizer;
import io.github.b0nlock.bestspectator.session.NoOpBoatDriverSeatPlaceholder;
import io.github.b0nlock.bestspectator.session.NoOpItemUseMetadataSynchronizer;
import io.github.b0nlock.bestspectator.session.ObserverSessionManager;
import io.github.b0nlock.bestspectator.session.ObservationActionListener;
import io.github.b0nlock.bestspectator.session.PlayerRotationPacketSender;
import io.github.b0nlock.bestspectator.session.SessionListener;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.InvocationTargetException;

public class BestSpectatorPlugin extends JavaPlugin {
    private ObserverSessionManager sessions;
    private PlayerRotationPacketSender rotationPacketSender;
    private BoatDriverSeatPlaceholder boatDriverSeatPlaceholder;
    private ItemUseMetadataSynchronizer itemUseMetadataSynchronizer;

    @Override
    public void onEnable() {
        rotationPacketSender = createRotationPacketSender();
        boatDriverSeatPlaceholder = createBoatDriverSeatPlaceholder();
        itemUseMetadataSynchronizer = createItemUseMetadataSynchronizer();
        sessions = new ObserverSessionManager(
                this,
                rotationPacketSender,
                boatDriverSeatPlaceholder,
                itemUseMetadataSynchronizer
        );

        PluginCommand observeCommand = getCommand("observe");
        if (observeCommand == null) {
            throw new IllegalStateException("The observe command is missing from plugin.yml.");
        }
        PluginCommand spectateCommand = getCommand("spectate");
        if (spectateCommand == null) {
            throw new IllegalStateException("The spectate command is missing from plugin.yml.");
        }

        ObserveCommand observeCommandExecutor = new ObserveCommand(sessions);
        observeCommand.setExecutor(observeCommandExecutor);
        observeCommand.setTabCompleter(observeCommandExecutor);
        SpectateCommand spectateCommandExecutor = new SpectateCommand(sessions);
        spectateCommand.setExecutor(spectateCommandExecutor);
        spectateCommand.setTabCompleter(spectateCommandExecutor);
        getServer().getPluginManager().registerEvents(new SessionListener(this, sessions), this);
        getServer().getPluginManager().registerEvents(new ObservationActionListener(sessions), this);
        getLogger().info("BestSpectator enabled.");
    }

    private PlayerRotationPacketSender createRotationPacketSender() {
        Plugin packetEvents = getServer().getPluginManager().getPlugin("packetevents");
        if (packetEvents == null || !packetEvents.isEnabled()) {
            getLogger().warning(
                    "PacketEvents is not enabled; camera rotation cannot be synchronized with packets."
            );
            return (player, from, to) -> {
            };
        }

        try {
            Class<?> senderClass = Class.forName(
                    "io.github.b0nlock.bestspectator.session.PacketEventsPlayerRotationSender",
                    true,
                    getClass().getClassLoader()
            );
            return (PlayerRotationPacketSender) senderClass
                    .getDeclaredConstructor(JavaPlugin.class)
                    .newInstance(this);
        } catch (ClassNotFoundException
                 | NoSuchMethodException
                 | InstantiationException
                 | IllegalAccessException
                 | InvocationTargetException exception) {
            throw new IllegalStateException("Could not initialize PacketEvents camera rotation support.", exception);
        }
    }

    private BoatDriverSeatPlaceholder createBoatDriverSeatPlaceholder() {
        Plugin packetEvents = getServer().getPluginManager().getPlugin("packetevents");
        if (packetEvents == null || !packetEvents.isEnabled()) {
            getLogger().warning(
                    "PacketEvents is not enabled; boat driver seat placeholders cannot be shown to observers."
            );
            return new NoOpBoatDriverSeatPlaceholder();
        }

        try {
            Class<?> senderClass = Class.forName(
                    "io.github.b0nlock.bestspectator.session.PacketEventsBoatDriverSeatPlaceholder",
                    true,
                    getClass().getClassLoader()
            );
            return (BoatDriverSeatPlaceholder) senderClass.getDeclaredConstructor().newInstance();
        } catch (ClassNotFoundException
                 | NoSuchMethodException
                 | InstantiationException
                 | IllegalAccessException
                 | InvocationTargetException exception) {
            throw new IllegalStateException("Could not initialize PacketEvents boat passenger placeholder.", exception);
        }
    }

    @Override
    public void onDisable() {
        try {
            if (sessions != null) {
                sessions.stopAll();
            }
        } finally {
            if (rotationPacketSender != null) {
                rotationPacketSender.close();
            }
            if (boatDriverSeatPlaceholder != null) {
                boatDriverSeatPlaceholder.close();
            }
            if (itemUseMetadataSynchronizer != null) {
                itemUseMetadataSynchronizer.close();
            }
        }
    }

    private ItemUseMetadataSynchronizer createItemUseMetadataSynchronizer() {
        Plugin packetEvents = getServer().getPluginManager().getPlugin("packetevents");
        if (packetEvents == null || !packetEvents.isEnabled()) {
            getLogger().warning(
                    "PacketEvents is not enabled; item-use metadata animation synchronization is unavailable."
            );
            return new NoOpItemUseMetadataSynchronizer();
        }

        try {
            Class<?> synchronizerClass = Class.forName(
                    "io.github.b0nlock.bestspectator.session.PacketEventsItemUseMetadataSynchronizer",
                    true,
                    getClass().getClassLoader()
            );
            return (ItemUseMetadataSynchronizer) synchronizerClass
                    .getDeclaredConstructor(JavaPlugin.class)
                    .newInstance(this);
        } catch (ClassNotFoundException
                 | NoSuchMethodException
                 | InstantiationException
                 | IllegalAccessException
                 | InvocationTargetException exception) {
            throw new IllegalStateException(
                    "Could not initialize PacketEvents item-use metadata synchronization.",
                    exception
            );
        }
    }
}
