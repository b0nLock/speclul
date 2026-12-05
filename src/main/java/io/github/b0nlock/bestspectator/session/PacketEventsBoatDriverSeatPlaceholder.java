package io.github.b0nlock.bestspectator.session;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class PacketEventsBoatDriverSeatPlaceholder extends PacketListenerAbstract
        implements BoatDriverSeatPlaceholder {
    private static final int ENTITY_FLAGS_INDEX = 0;
    private static final byte INVISIBLE_FLAG = 0x20;
    private static final AtomicInteger NEXT_ENTITY_ID = new AtomicInteger(Integer.MAX_VALUE);

    private final Map<UUID, PlaceholderState> placeholders = new ConcurrentHashMap<>();

    public PacketEventsBoatDriverSeatPlaceholder() {
        super(PacketListenerPriority.HIGHEST);
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    @Override
    public void synchronize(Player observer, Player target, Boat boat) {
        if (!RidingProxySynchronizer.isBoatDriver(target, boat)) {
            stop(observer);
            return;
        }

        UUID observerId = observer.getUniqueId();
        int targetEntityId = target.getEntityId();
        int boatEntityId = boat.getEntityId();
        PlaceholderState current = placeholders.get(observerId);
        if (current != null
                && current.targetEntityId() == targetEntityId
                && current.boatEntityId() == boatEntityId) {
            return;
        }

        User user = PacketEvents.getAPI().getPlayerManager().getUser(observer);
        if (user == null) {
            throw new IllegalStateException("PacketEvents has no active connection for observer " + observerId + ".");
        }

        if (current != null) {
            stop(observer);
        }

        int placeholderEntityId = NEXT_ENTITY_ID.getAndDecrement();
        PlaceholderState state = new PlaceholderState(
                targetEntityId,
                boatEntityId,
                placeholderEntityId,
                boat
        );
        placeholders.put(observerId, state);

        try {
            var boatLocation = boat.getLocation();
            user.sendPacket(new WrapperPlayServerSpawnEntity(
                    placeholderEntityId,
                    Optional.of(UUID.randomUUID()),
                    EntityTypes.ARMOR_STAND,
                    new Vector3d(boatLocation.getX(), boatLocation.getY(), boatLocation.getZ()),
                    boatLocation.getPitch(),
                    boatLocation.getYaw(),
                    boatLocation.getYaw(),
                    0,
                    Optional.empty()
            ));
            user.sendPacket(new WrapperPlayServerEntityMetadata(
                    placeholderEntityId,
                    List.of(new EntityData<>(ENTITY_FLAGS_INDEX, EntityDataTypes.BYTE, INVISIBLE_FLAG))
            ));
            sendPassengers(user, state, boat.getPassengers().stream().mapToInt(Entity::getEntityId).toArray());
        } catch (RuntimeException exception) {
            placeholders.remove(observerId, state);
            user.sendPacket(new WrapperPlayServerDestroyEntities(placeholderEntityId));
            throw exception;
        }
    }

    @Override
    public void stop(Player observer) {
        PlaceholderState state = placeholders.remove(observer.getUniqueId());
        if (state == null) {
            return;
        }

        User user = PacketEvents.getAPI().getPlayerManager().getUser(observer);
        if (user == null) {
            return;
        }

        try {
            if (state.boat().isValid()) {
                user.sendPacket(new WrapperPlayServerSetPassengers(
                        state.boatEntityId(),
                        state.boat().getPassengers().stream().mapToInt(Entity::getEntityId).toArray()
                ));
            }
        } finally {
            user.sendPacket(new WrapperPlayServerDestroyEntities(state.placeholderEntityId()));
        }
    }

    @Override
    public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        placeholders.clear();
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.SET_PASSENGERS) {
            return;
        }
        UUID observerId = event.getUser().getUUID();
        if (observerId == null) {
            return;
        }
        PlaceholderState state = placeholders.get(observerId);
        if (state == null) {
            return;
        }

        WrapperPlayServerSetPassengers packet = new WrapperPlayServerSetPassengers(event);
        if (packet.getEntityId() != state.boatEntityId()) {
            return;
        }
        packet.setPassengers(BoatPassengerIds.replaceDriver(
                packet.getPassengers(),
                state.targetEntityId(),
                state.placeholderEntityId()
        ));
        packet.write();
    }

    @Override
    public void onUserDisconnect(UserDisconnectEvent event) {
        UUID userId = event.getUser() == null ? null : event.getUser().getUUID();
        if (userId != null) {
            placeholders.remove(userId);
        }
    }

    private static void sendPassengers(User user, PlaceholderState state, int[] passengerIds) {
        user.sendPacket(new WrapperPlayServerSetPassengers(
                state.boatEntityId(),
                BoatPassengerIds.replaceDriver(
                        passengerIds,
                        state.targetEntityId(),
                        state.placeholderEntityId()
                )
        ));
    }

    private record PlaceholderState(
            int targetEntityId,
            int boatEntityId,
            int placeholderEntityId,
            Boat boat
    ) {
    }
}
