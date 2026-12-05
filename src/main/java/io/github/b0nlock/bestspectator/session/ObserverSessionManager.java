package io.github.b0nlock.bestspectator.session;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public final class ObserverSessionManager {
    private final JavaPlugin plugin;
    private final PlayerRotationPacketSender rotationPacketSender;
    private final BoatDriverSeatPlaceholder boatDriverSeatPlaceholder;
    private final ItemUseMetadataSynchronizer itemUseMetadataSynchronizer;
    private final Map<UUID, ObserverSession> sessions = new HashMap<>();
    private final Set<UUID> boatPlaceholderFailures = new HashSet<>();
    private final Map<UUID, Long> pendingInventoryOpens = new HashMap<>();
    private long inventoryOpenSequence;

    public ObserverSessionManager(JavaPlugin plugin) {
        this(
                plugin,
                (player, from, to) -> {
                },
                new NoOpBoatDriverSeatPlaceholder(),
                new NoOpItemUseMetadataSynchronizer()
        );
    }

    public ObserverSessionManager(JavaPlugin plugin, PlayerRotationPacketSender rotationPacketSender) {
        this(
                plugin,
                rotationPacketSender,
                new NoOpBoatDriverSeatPlaceholder(),
                new NoOpItemUseMetadataSynchronizer()
        );
    }

    public ObserverSessionManager(
            JavaPlugin plugin,
            PlayerRotationPacketSender rotationPacketSender,
            BoatDriverSeatPlaceholder boatDriverSeatPlaceholder
    ) {
        this(plugin, rotationPacketSender, boatDriverSeatPlaceholder, new NoOpItemUseMetadataSynchronizer());
    }

    public ObserverSessionManager(
            JavaPlugin plugin,
            PlayerRotationPacketSender rotationPacketSender,
            BoatDriverSeatPlaceholder boatDriverSeatPlaceholder,
            ItemUseMetadataSynchronizer itemUseMetadataSynchronizer
    ) {
        this.plugin = plugin;
        this.rotationPacketSender = rotationPacketSender;
        this.boatDriverSeatPlaceholder = boatDriverSeatPlaceholder;
        this.itemUseMetadataSynchronizer = itemUseMetadataSynchronizer;
    }

    private void synchronizeBoatDriverSeatPlaceholder(Player observer, Player target, Entity targetVehicle) {
        try {
            if (targetVehicle instanceof Boat boat && RidingProxySynchronizer.isBoatDriver(target, boat)) {
                boatDriverSeatPlaceholder.synchronize(observer, target, boat);
            } else {
                boatDriverSeatPlaceholder.stop(observer);
            }
            boatPlaceholderFailures.remove(observer.getUniqueId());
        } catch (RuntimeException exception) {
            logBoatPlaceholderFailure(observer, exception);
        }
    }

    private void logBoatPlaceholderFailure(Player observer, RuntimeException exception) {
        if (boatPlaceholderFailures.add(observer.getUniqueId())) {
            plugin.getLogger().log(
                    Level.SEVERE,
                    "Could not synchronize hidden boat driver seat for observer "
                            + observer.getUniqueId() + ".",
                    exception
            );
        }
    }

    public void start(Player observer, Player target) {
        if (observer.getUniqueId().equals(target.getUniqueId())) {
            throw new IllegalArgumentException("Нельзя наблюдать за собой.");
        }
        if (sessions.containsKey(target.getUniqueId())) {
            throw new IllegalStateException("Нельзя наблюдать за игроком, который сам уже наблюдает.");
        }
        ObserverSession currentSession = sessions.get(observer.getUniqueId());
        if (currentSession != null) {
            if (currentSession.target().getUniqueId().equals(target.getUniqueId())) {
                return;
            }
            stop(observer.getUniqueId());
        }
        if (observer.isInsideVehicle()) {
            throw new IllegalStateException("Нельзя начать наблюдение, находясь в транспорте.");
        }

        GameMode originalGameMode = observer.getGameMode();
        Location originalLocation = observer.getLocation().clone();
        boolean originalAllowFlight = observer.getAllowFlight();
        boolean originalFlying = observer.isFlying();
        boolean originalInvisible = observer.isInvisible();
        boolean originalInvulnerable = observer.isInvulnerable();
        boolean originalCollidable = observer.isCollidable();
        boolean originalSprinting = observer.isSprinting();
        boolean originalSneaking = observer.isSneaking();
        ObserverStateSnapshot originalState = ObserverStateSnapshot.capture(observer);
        boolean committed = false;

        if (!observer.teleport(target.getLocation(), PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            throw new IllegalStateException("Не удалось переместить наблюдателя к цели.");
        }

        try {
            if (observer.hasActiveItem()) {
                observer.clearActiveItem();
            }
            observer.hidePlayer(plugin, target);
            observer.setInvisible(false);
            observer.setInvulnerable(true);
            observer.setCollidable(false);
            observer.setGameMode(target.getGameMode());
            if (observer.getGameMode() != target.getGameMode()) {
                throw new IllegalStateException("Не удалось установить гейммод цели для наблюдателя.");
            }
            maintainFlightPermission(observer, target.getGameMode());

            originalState.mirrorFrom(target, observer);
            removeEntityTargets(observer);
            hideObserverFromOnlinePlayers(observer);
            ObserverSession session = new ObserverSession(
                    observer,
                    target,
                    originalGameMode,
                    originalLocation,
                    originalAllowFlight,
                    originalFlying,
                    originalInvisible,
                    originalInvulnerable,
                    originalCollidable,
                    originalSprinting,
                    originalSneaking,
                    originalState
            );
            BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(
                    plugin,
                    () -> tick(observer.getUniqueId()),
                    1L,
                    1L
            );
            session.setTask(task);
            sessions.put(observer.getUniqueId(), session);
            committed = true;
            BossBar bossBar = BossBar.bossBar(
                    Component.text("Наблюдаете за ", NamedTextColor.LIGHT_PURPLE)
                            .append(Component.text(target.getName(), NamedTextColor.WHITE)),
                    1.0f,
                    Color.PURPLE,
                    Overlay.PROGRESS
            );
            session.setBossBar(bossBar);
            observer.showBossBar(bossBar);
            itemUseMetadataSynchronizer.start(observer, ItemUseMetadataFlags.from(target));
            stopWatchingTarget(observer.getUniqueId());
            refreshVisibility();
        } catch (RuntimeException exception) {
            if (committed) {
                stop(observer.getUniqueId());
                throw exception;
            }
            observer.showPlayer(plugin, target);
            restoreObserver(
                    observer,
                    originalGameMode,
                    originalLocation,
                    originalAllowFlight,
                    originalFlying,
                    originalInvisible,
                    originalInvulnerable,
                    originalCollidable,
                    originalSprinting,
                    originalSneaking,
                    originalState
            );
            refreshVisibility();
            throw exception;
        }
    }

    public boolean stop(UUID observerId) {
        ObserverSession session = sessions.remove(observerId);
        if (session == null) {
            return false;
        }

        session.cancelTask();
        rotationPacketSender.stop(session.observer());
        session.removeBossBar();
        Player observer = session.observer();
        if (observer.isOnline()) {
            try {
                boatDriverSeatPlaceholder.stop(observer);
            } catch (RuntimeException exception) {
                logBoatPlaceholderFailure(observer, exception);
            }
            boatPlaceholderFailures.remove(observerId);
            removeRidingProxy(session);
            closeMirroredInventory(session);
            restoreObserver(
                    observer,
                    session.originalGameMode(),
                    session.originalLocation(),
                    session.originalAllowFlight(),
                    session.originalFlying(),
                    session.originalInvisible(),
                    session.originalInvulnerable(),
                    session.originalCollidable(),
                    session.originalSprinting(),
                    session.originalSneaking(),
                    session.originalState()
            );
            itemUseMetadataSynchronizer.stop(observer, ItemUseMetadataFlags.from(observer));
        }
        refreshVisibility();
        return true;
    }

    public void stopWatchingTarget(UUID targetId) {
        new ArrayList<>(sessions.values()).stream()
                .filter(session -> session.target().getUniqueId().equals(targetId))
                .map(session -> session.observer().getUniqueId())
                .forEach(this::stop);
    }

    public void stopAll() {
        new ArrayList<>(sessions.keySet()).forEach(this::stop);
    }

    public boolean isObserving(UUID observerId) {
        return sessions.containsKey(observerId);
    }

    public boolean shouldPreventObserverDismount(UUID observerId, Entity dismounted) {
        ObserverSession session = sessions.get(observerId);
        return session != null
                && session.ridingProxy() == dismounted
                && session.target().getVehicle() == session.targetVehicle();
    }

    public void refreshVisibility() {
        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            for (Player hidden : plugin.getServer().getOnlinePlayers()) {
                if (viewer.equals(hidden)) {
                    continue;
                }
                boolean shouldHide = sessions.values().stream().anyMatch(session ->
                        session.observer().equals(hidden)
                                || (session.observer().equals(viewer) && session.target().equals(hidden))
                );
                if (shouldHide) {
                    viewer.hidePlayer(plugin, hidden);
                } else {
                    viewer.showPlayer(plugin, hidden);
                }
            }
        }
    }

    public boolean isTarget(UUID targetId) {
        return sessions.values().stream()
                .anyMatch(session -> session.target().getUniqueId().equals(targetId));
    }

    public boolean setInventorySyncEnabled(UUID observerId, boolean enabled) {
        ObserverSession session = sessions.get(observerId);
        if (session == null) {
            return false;
        }
        session.setInventorySyncEnabled(enabled);
        if (enabled) {
            Inventory targetInventory = session.targetOpenInventory();
            if (targetInventory != null
                    && session.target().isOnline()
                    && session.observer().isOnline()
                    && sameInventory(session.target().getOpenInventory().getTopInventory(), targetInventory)) {
                openMirroredInventory(
                        session,
                        targetInventory,
                        session.target().getOpenInventory().getTitle()
                );
            }
        } else {
            closeMirroredInventory(session);
        }
        return true;
    }

    public boolean isInventorySyncEnabled(UUID observerId) {
        ObserverSession session = sessions.get(observerId);
        return session != null && session.inventorySyncEnabled();
    }

    public void syncTargetInventoryOpen(Player target, Inventory inventory, String title) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (!session.target().getUniqueId().equals(target.getUniqueId())) {
                continue;
            }
            closeMirroredInventory(session);
            session.setTargetOpenInventory(inventory);
            if (session.inventorySyncEnabled() && session.observer().isOnline()) {
                openMirroredInventory(session, inventory, title);
            }
        }
    }

    public void scheduleTargetInventoryOpen(Player target, Inventory inventory, String title) {
        long sequence = ++inventoryOpenSequence;
        UUID targetId = target.getUniqueId();
        pendingInventoryOpens.put(targetId, sequence);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (pendingInventoryOpens.get(targetId) == null
                    || pendingInventoryOpens.get(targetId) != sequence) {
                return;
            }
            pendingInventoryOpens.remove(targetId);
            if (target.isOnline() && sameInventory(target.getOpenInventory().getTopInventory(), inventory)) {
                syncTargetInventoryOpen(target, inventory, title);
            }
        }, 1L);
    }

    public void syncTargetInventoryClose(Player target, Inventory inventory) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (!session.target().getUniqueId().equals(target.getUniqueId())
                    || !sameInventory(session.targetOpenInventory(), inventory)) {
                continue;
            }
            session.setTargetOpenInventory(null);
            closeMirroredInventory(session);
        }
    }

    public void syncTargetState(Player target) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId())
                    && session.observer().isOnline()) {
                session.originalState().mirrorFrom(target, session.observer());
            }
        }
    }

    public void followTarget(Player target) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (!session.target().getUniqueId().equals(target.getUniqueId()) || !session.observer().isOnline()) {
                continue;
            }
            if (!synchronizeRidingState(session, target)) {
                snapObserverToTarget(session, target);
            }
        }
    }

    public void syncTargetGameMode(Player target) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                session.observer().setGameMode(target.getGameMode());
                maintainFlightPermission(session.observer(), target.getGameMode());
            }
        }
    }

    public void syncTargetDamage(Player target) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                DamageSynchronizer.playHurtAnimation(target, session.observer());
            }
        }
    }

    public void syncTargetItemUse(Player target) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                session.originalState().mirrorFrom(target, session.observer());
                itemUseMetadataSynchronizer.update(
                        session.observer(),
                        ItemUseMetadataFlags.from(target)
                );
            }
        }
    }

    public void scheduleTargetItemUseSync(Player target) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (target.isOnline() && isTarget(target.getUniqueId())) {
                syncTargetItemUse(target);
            }
        });
    }

    public void syncTargetExperiencePickup(Player target) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                TargetActionSynchronizer.playExperiencePickup(session.observer());
            }
        }
    }

    public void syncTargetAttack(Player target, Entity victim, boolean critical, boolean sprinting) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                TargetActionSynchronizer.playAttack(session.observer(), victim, critical, sprinting);
            }
        }
    }

    public void syncTargetBlockBreak(Player target, Block block) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                synchronizeObserverPositionForBlockAction(session, target);
                TargetActionSynchronizer.playBlockBreak(session.observer(), block);
            }
        }
    }

    public void syncTargetBlockPlace(Player target, Location location, Material material) {
        for (ObserverSession session : new ArrayList<>(sessions.values())) {
            if (session.target().getUniqueId().equals(target.getUniqueId()) && session.observer().isOnline()) {
                synchronizeObserverPositionForBlockAction(session, target);
                TargetActionSynchronizer.playBlockPlace(session.observer(), location, material);
            }
        }
    }

    private void synchronizeObserverPositionForBlockAction(ObserverSession session, Player target) {
        Player observer = session.observer();
        Location observerLocation = observer.getLocation();
        Location targetLocation = target.getLocation();
        if (MovementSynchronizer.requiresBlockActionSnap(
                observer.getWorld() != target.getWorld(),
                positionDistanceSquared(observerLocation, targetLocation)
        )) {
            snapObserverToTarget(session, target);
        }
    }

    private void tick(UUID observerId) {
        ObserverSession session = sessions.get(observerId);
        if (session == null) {
            return;
        }
        if (!session.observer().isOnline() || !session.target().isOnline()) {
            stop(observerId);
            return;
        }

        Player observer = session.observer();
        Player target = session.target();
        Location targetLocation = target.getLocation();
        if (!synchronizeRidingState(session, target)) {
            Vector targetMovement = session.sampleTargetMovement(targetLocation);
            double positionDistanceSquared = positionDistanceSquared(observer.getLocation(), targetLocation);
            if (MovementSynchronizer.requiresPositionSnap(
                    observer.getWorld() != target.getWorld(),
                    positionDistanceSquared,
                    targetMovement
            )) {
                snapObserverToTarget(session, target);
            } else {
                observer.setVelocity(MovementSynchronizer.calculateMovement(
                        targetMovement,
                        observer.getVelocity(),
                        target.isOnGround()
                ));
                synchronizeObserverLook(session, observer, targetLocation);
                observer.setFallDistance(target.getFallDistance());
            }
        }
        if (observer.getGameMode() != target.getGameMode()) {
            observer.setGameMode(target.getGameMode());
        }
        maintainFlightPermission(observer, target.getGameMode());
        session.originalState().mirrorFrom(target, observer);
        if (session.inventorySyncEnabled()
                && session.craftingMirror() != null
                && session.targetOpenInventory() != null) {
            InventoryMenuSynchronizer.synchronize(
                    session.targetOpenInventory(),
                    session.craftingMirror()
            );
        }
        itemUseMetadataSynchronizer.update(observer, ItemUseMetadataFlags.from(target));
        PlayerPoseSynchronizer.synchronize(target, observer);
        if (observer.isInvisible()) {
            observer.setInvisible(false);
        }
        if (!observer.isInvulnerable()) {
            observer.setInvulnerable(true);
        }
        if (observer.isCollidable()) {
            observer.setCollidable(false);
        }
    }

    private void restoreObserver(
            Player observer,
            GameMode gameMode,
            Location location,
            boolean allowFlight,
            boolean flying,
            boolean invisible,
            boolean invulnerable,
            boolean collidable,
            boolean sprinting,
            boolean sneaking,
            ObserverStateSnapshot originalState
    ) {
        observer.setGameMode(gameMode);
        if (!observer.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            plugin.getLogger().severe("Could not return an observer to their original location.");
        }
        observer.setAllowFlight(allowFlight);
        observer.setFlying(flying && allowFlight);
        observer.setInvisible(invisible);
        observer.setInvulnerable(invulnerable);
        observer.setCollidable(collidable);
        observer.setSprinting(sprinting);
        observer.setSneaking(sneaking);
        originalState.restore(observer);
    }

    public void onPlayerJoin(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, this::refreshVisibility);
    }

    private void hideObserverFromOnlinePlayers(Player observer) {
        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            if (!viewer.equals(observer)) {
                viewer.hidePlayer(plugin, observer);
            }
        }
    }

    private void snapObserverToTarget(ObserverSession session, Player target) {
        Player observer = session.observer();
        Location targetLocation = target.getLocation();
        if (!observer.teleport(targetLocation, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            plugin.getLogger().warning("Could not synchronize observer position with target.");
            return;
        }
        observer.setVelocity(new Vector());
        observer.setFallDistance(target.getFallDistance());
        session.resetTargetMovement(targetLocation);
        session.lookTracker().reset();
    }

    private double positionDistanceSquared(Location first, Location second) {
        double deltaX = first.getX() - second.getX();
        double deltaY = first.getY() - second.getY();
        double deltaZ = first.getZ() - second.getZ();
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
    }

    private void maintainFlightPermission(Player observer, GameMode targetGameMode) {
        if (!observer.getAllowFlight()) {
            observer.setAllowFlight(true);
        }
        if (targetGameMode != GameMode.SPECTATOR && observer.isFlying()) {
            observer.setFlying(false);
        }
    }

    private boolean synchronizeRidingState(ObserverSession session, Player target) {
        Player observer = session.observer();
        Entity targetVehicle = target.getVehicle();
        ArmorStand proxy = session.ridingProxy();
        synchronizeBoatDriverSeatPlaceholder(observer, target, targetVehicle);

        if (targetVehicle == null) {
            if (proxy == null) {
                return false;
            }
            removeRidingProxy(session);
            snapObserverToTarget(session, target);
            return true;
        }

        boolean alreadyMounted = session.isFollowingVehicle(targetVehicle)
                && proxy.isValid()
                && !proxy.isDead()
                && proxy.getWorld() == targetVehicle.getWorld()
                && proxy.getPassengers().contains(observer);
        if (alreadyMounted) {
            Location targetLocation = target.getLocation();
            Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, target, targetVehicle);
            if (!RidingProxySynchronizer.followTarget(proxy, proxyLocation)) {
                plugin.getLogger().warning("Could not synchronize riding proxy with target player.");
            }
            synchronizeObserverLook(session, observer, targetLocation);
            session.resetTargetMovement(targetLocation);
            return true;
        }

        removeRidingProxy(session);
        if (!observer.teleport(target.getLocation(), PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            plugin.getLogger().warning("Could not position observer before mounting riding proxy.");
            return false;
        }

        Location targetLocation = target.getLocation();
        Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, target, targetVehicle);
        ArmorStand newProxy = targetVehicle.getWorld().spawn(
                proxyLocation,
                ArmorStand.class,
                CreatureSpawnEvent.SpawnReason.CUSTOM,
                false,
                stand -> {
                    stand.setInvisible(true);
                    stand.setMarker(true);
                    stand.setBasePlate(false);
                    stand.setGravity(false);
                    stand.setInvulnerable(true);
                    stand.setSilent(true);
                    stand.setPersistent(false);
                }
        );
        if (!newProxy.addPassenger(observer)) {
            newProxy.remove();
            plugin.getLogger().warning("Could not mount observer on riding proxy.");
            return false;
        }

        session.setRidingState(targetVehicle, newProxy);
        if (!RidingProxySynchronizer.followTarget(newProxy, proxyLocation)) {
            removeRidingProxy(session);
            plugin.getLogger().warning("Could not synchronize new riding proxy with target player.");
            return false;
        }
        synchronizeObserverLook(session, observer, targetLocation);
        observer.setFallDistance(target.getFallDistance());
        session.resetTargetMovement(targetLocation);
        return true;
    }

    private void synchronizeObserverLook(
            ObserverSession session,
            Player observer,
            Location targetLocation
    ) {
        Location observerLocation = observer.getLocation();
        LookSynchronizer.Rotation look = session.lookTracker().synchronize(
                observerLocation.getYaw(),
                observerLocation.getPitch(),
                targetLocation.getYaw(),
                targetLocation.getPitch()
        );
        if (!LookSynchronizer.hasMeaningfulChange(
                observerLocation.getYaw(),
                observerLocation.getPitch(),
                look.yaw(),
                look.pitch()
        )) {
            return;
        }
        observer.setRotation(look.yaw(), look.pitch());
        rotationPacketSender.send(
                observer,
                new LookSynchronizer.Rotation(observerLocation.getYaw(), observerLocation.getPitch()),
                look
        );
    }

    private void removeRidingProxy(ObserverSession session) {
        ArmorStand proxy = session.ridingProxy();
        if (proxy == null) {
            session.clearRidingState();
            return;
        }

        Player observer = session.observer();
        if (observer.isInsideVehicle() && observer.getVehicle().equals(proxy)) {
            observer.leaveVehicle();
        }
        if (proxy.isValid()) {
            proxy.remove();
        }
        session.clearRidingState();
    }

    private void openMirroredInventory(ObserverSession session, Inventory source, String title) {
        closeMirroredInventory(session);
        Player observer = session.observer();
        Inventory mirror = source;
        Inventory craftingMirror = null;
        if (InventoryMenuSynchronizer.isCraftingMenu(source)) {
            Location workbenchLocation = source.getLocation();
            if (workbenchLocation == null) {
                workbenchLocation = session.target().getLocation();
            }
            InventoryView view = observer.openWorkbench(workbenchLocation, true);
            if (view == null || !(view.getTopInventory() instanceof CraftingInventory)) {
                plugin.getLogger().warning("Could not open a crafting mirror for observer "
                        + observer.getName() + ".");
                return;
            }
            mirror = view.getTopInventory();
            if (!InventoryMenuSynchronizer.synchronize(source, mirror)) {
                observer.closeInventory();
                plugin.getLogger().warning("Could not synchronize crafting inventory for observer "
                        + observer.getName() + ".");
                return;
            }
            craftingMirror = mirror;
        } else {
            InventoryView view = observer.openInventory(source);
            if (view == null) {
                plugin.getLogger().warning("Could not open target inventory for observer "
                        + observer.getName() + ".");
                return;
            }
            mirror = view.getTopInventory();
        }
        session.setObserverOpenInventory(mirror, craftingMirror);
    }

    private void closeMirroredInventory(ObserverSession session) {
        Inventory mirroredInventory = session.observerOpenInventory();
        if (mirroredInventory == null) {
            return;
        }
        Player observer = session.observer();
        if (observer.isOnline() && observer.getOpenInventory().getTopInventory() == mirroredInventory) {
            observer.closeInventory();
        }
        session.clearObserverOpenInventory();
    }

    public void scheduleObserverItemUseMetadataRestart(Player observer, Inventory closedInventory) {
        ObserverSession session = sessions.get(observer.getUniqueId());
        if (session == null || !sameInventory(session.observerOpenInventory(), closedInventory)) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            ObserverSession current = sessions.get(observer.getUniqueId());
            if (current != session || !observer.isOnline() || !session.target().isOnline()) {
                return;
            }
            itemUseMetadataSynchronizer.restartAfterMenuClose(
                    observer,
                    ItemUseMetadataFlags.from(session.target())
            );
        }, 1L);
    }

    private boolean sameInventory(Inventory first, Inventory second) {
        return first == second || (first != null && first.equals(second));
    }

    private void removeEntityTargets(Player observer) {
        observer.getWorld().getEntities().stream()
                .filter(entity -> entity instanceof org.bukkit.entity.Mob)
                .map(entity -> (org.bukkit.entity.Mob) entity)
                .filter(mob -> observer.equals(mob.getTarget()))
                .forEach(mob -> mob.setTarget(null));
    }
}
