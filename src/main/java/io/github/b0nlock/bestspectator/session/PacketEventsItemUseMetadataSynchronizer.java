package io.github.b0nlock.bestspectator.session;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class PacketEventsItemUseMetadataSynchronizer extends PacketListenerAbstract
        implements ItemUseMetadataSynchronizer {
    // In 1.21.11, LivingEntity flags follow the eight base Entity metadata fields.
    private static final int LIVING_ENTITY_FLAGS_INDEX = 8;

    private final JavaPlugin plugin;
    private final Map<UUID, MetadataState> states = new ConcurrentHashMap<>();
    private final Set<UUID> loggedFailures = ConcurrentHashMap.newKeySet();

    public PacketEventsItemUseMetadataSynchronizer(JavaPlugin plugin) {
        super(PacketListenerPriority.HIGHEST);
        this.plugin = plugin;
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    @Override
    public void start(Player observer, byte flags) {
        UUID observerId = observer.getUniqueId();
        MetadataState state = new MetadataState(observer.getEntityId(), flags);
        MetadataState previous = states.put(observerId, state);
        cancelPending(previous);
        if (!sendFlags(observer, state, flags)) {
            states.remove(observerId, state);
            throw new IllegalStateException(
                    "Could not initialize item-use metadata for observer " + observerId + "."
            );
        }
        logState(observerId, "session-start", state);
    }

    @Override
    public void update(Player observer, byte flags) {
        UUID observerId = observer.getUniqueId();
        MetadataState state = states.get(observerId);
        if (state == null || state.entityId != observer.getEntityId()) {
            return;
        }
        state.desiredFlags = flags;
        if (state.pendingRestart != null) {
            return;
        }
        if (state.dirty || state.appliedFlags != flags) {
            if (sendFlags(observer, state, flags)) {
                logState(observerId, "target-update", state);
            }
        }
    }

    @Override
    public void restartAfterMenuClose(Player observer, byte flags) {
        UUID observerId = observer.getUniqueId();
        MetadataState state = states.get(observerId);
        if (state == null || state.entityId != observer.getEntityId()) {
            return;
        }
        state.desiredFlags = flags;
        cancelPending(state);
        if ((flags & ItemUseMetadataFlags.USING_ITEM) == 0) {
            if (state.dirty || state.appliedFlags != flags) {
                sendFlags(observer, state, flags);
            }
            logState(observerId, "menu-close-no-active-use", state);
            return;
        }

        long generation = ++state.restartGeneration;
        byte resetFlags = ItemUseMetadataFlags.withoutItemUse(flags);
        if (sendFlags(observer, state, resetFlags)) {
            logState(observerId, "menu-close-reset", state);
        }
        state.pendingRestart = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (states.get(observerId) != state || state.restartGeneration != generation) {
                return;
            }
            state.pendingRestart = null;
            if (sendFlags(observer, state, state.desiredFlags)) {
                logState(observerId, "menu-close-restore", state);
            }
        }, 1L);
    }

    @Override
    public void stop(Player observer, byte restoredFlags) {
        UUID observerId = observer.getUniqueId();
        MetadataState state = states.remove(observerId);
        cancelPending(state);
        if (state == null) {
            return;
        }
        try {
            sendPacket(observer, state.entityId, ItemUseMetadataFlags.merge(
                    state.unmanagedFlags,
                    restoredFlags
            ));
            loggedFailures.remove(observerId);
            plugin.getLogger().fine("[ItemUseMetadata] event=session-stop,observer="
                    + observerId + ",flags=" + hex(restoredFlags));
        } catch (RuntimeException exception) {
            logFailure(observerId, "Could not restore item-use metadata", exception);
        }
    }

    @Override
    public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        states.values().forEach(PacketEventsItemUseMetadataSynchronizer::cancelPending);
        states.clear();
        loggedFailures.clear();
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.ENTITY_METADATA) {
            return;
        }
        UUID observerId = event.getUser().getUUID();
        if (observerId == null) {
            return;
        }
        MetadataState state = states.get(observerId);
        if (state == null) {
            return;
        }

        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(event);
        if (packet.getEntityId() != state.entityId) {
            return;
        }

        List<EntityData<?>> metadata = new ArrayList<>(packet.getEntityMetadata());
        int flagsIndex = -1;
        for (int index = 0; index < metadata.size(); index++) {
            if (metadata.get(index).getIndex() == LIVING_ENTITY_FLAGS_INDEX) {
                flagsIndex = index;
                break;
            }
        }
        if (flagsIndex != -1 && metadata.get(flagsIndex).getValue() instanceof Byte originalFlags) {
            state.unmanagedFlags = (byte) (
                    Byte.toUnsignedInt(originalFlags) & ~ItemUseMetadataFlags.MANAGED_MASK
            );
        }
        EntityData<Byte> flags = new EntityData<>(
                LIVING_ENTITY_FLAGS_INDEX,
                EntityDataTypes.BYTE,
                state.flagsForOutboundPacket()
        );
        if (flagsIndex == -1) {
            metadata.add(flags);
        } else {
            metadata.set(flagsIndex, flags);
        }
        packet.setEntityMetadata(metadata);
        packet.write();
    }

    @Override
    public void onUserDisconnect(UserDisconnectEvent event) {
        User user = event.getUser();
        UUID observerId = user == null ? null : user.getUUID();
        if (observerId != null) {
            states.remove(observerId);
            loggedFailures.remove(observerId);
        }
    }

    private boolean sendFlags(Player observer, MetadataState state, byte flags) {
        state.appliedFlags = flags;
        state.dirty = false;
        try {
            sendPacket(
                    observer,
                    state.entityId,
                    ItemUseMetadataFlags.merge(state.unmanagedFlags, flags)
            );
            loggedFailures.remove(observer.getUniqueId());
            return true;
        } catch (RuntimeException exception) {
            state.dirty = true;
            logFailure(observer.getUniqueId(), "Could not send item-use metadata", exception);
            return false;
        }
    }

    private void sendPacket(Player observer, int entityId, byte flags) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(observer);
        if (user == null) {
            throw new IllegalStateException(
                    "PacketEvents has no active connection for observer " + observer.getUniqueId() + "."
            );
        }
        user.sendPacket(new WrapperPlayServerEntityMetadata(
                entityId,
                List.of(new EntityData<>(
                        LIVING_ENTITY_FLAGS_INDEX,
                        EntityDataTypes.BYTE,
                        flags
                ))
        ));
    }

    private void logFailure(UUID observerId, String message, RuntimeException exception) {
        if (loggedFailures.add(observerId)) {
            plugin.getLogger().log(Level.SEVERE, message + " for observer " + observerId + ".", exception);
        }
    }

    private void logState(UUID observerId, String event, MetadataState state) {
        plugin.getLogger().fine("[ItemUseMetadata] event=" + event
                + ",observer=" + observerId
                + ",entityId=" + state.entityId
                + ",desired=" + hex(state.desiredFlags)
                + ",applied=" + hex(state.appliedFlags));
    }

    private static String hex(byte flags) {
        return String.format("0x%02X", Byte.toUnsignedInt(flags));
    }

    private static void cancelPending(MetadataState state) {
        if (state != null && state.pendingRestart != null) {
            state.pendingRestart.cancel();
            state.pendingRestart = null;
        }
    }

    private static final class MetadataState {
        private final int entityId;
        private volatile byte desiredFlags;
        private volatile byte appliedFlags;
        private volatile byte unmanagedFlags;
        private volatile boolean dirty;
        private volatile BukkitTask pendingRestart;
        private long restartGeneration;

        private MetadataState(int entityId, byte flags) {
            this.entityId = entityId;
            desiredFlags = flags;
            appliedFlags = flags;
        }

        private byte flagsForOutboundPacket() {
            return ItemUseMetadataFlags.merge(
                    unmanagedFlags,
                    dirty ? desiredFlags : appliedFlags
            );
        }
    }
}
