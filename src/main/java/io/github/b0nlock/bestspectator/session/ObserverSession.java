package io.github.b0nlock.bestspectator.session;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class ObserverSession {
    private final Player observer;
    private final Player target;
    private final GameMode originalGameMode;
    private final Location originalLocation;
    private final boolean originalAllowFlight;
    private final boolean originalFlying;
    private final boolean originalInvisible;
    private final boolean originalInvulnerable;
    private final boolean originalCollidable;
    private final boolean originalSprinting;
    private final boolean originalSneaking;
    private final ObserverStateSnapshot originalState;
    private final LookSynchronizer.Tracker lookTracker = new LookSynchronizer.Tracker();
    private BossBar bossBar;
    private boolean inventorySyncEnabled = true;
    private Inventory targetOpenInventory;
    private Inventory observerOpenInventory;
    private Inventory craftingMirror;
    private Location previousTargetLocation;
    private Entity targetVehicle;
    private ArmorStand ridingProxy;
    private BukkitTask task;

    public ObserverSession(
            Player observer,
            Player target,
            GameMode originalGameMode,
            Location originalLocation,
            boolean originalAllowFlight,
            boolean originalFlying,
            boolean originalInvisible,
            boolean originalInvulnerable,
            boolean originalCollidable,
            boolean originalSprinting,
            boolean originalSneaking,
            ObserverStateSnapshot originalState
    ) {
        this.observer = observer;
        this.target = target;
        this.originalGameMode = originalGameMode;
        this.originalLocation = originalLocation;
        this.originalAllowFlight = originalAllowFlight;
        this.originalFlying = originalFlying;
        this.originalInvisible = originalInvisible;
        this.originalInvulnerable = originalInvulnerable;
        this.originalCollidable = originalCollidable;
        this.originalSprinting = originalSprinting;
        this.originalSneaking = originalSneaking;
        this.originalState = originalState;
        this.previousTargetLocation = target.getLocation().clone();
    }

    public Player observer() {
        return observer;
    }

    public Player target() {
        return target;
    }

    public GameMode originalGameMode() {
        return originalGameMode;
    }

    public Location originalLocation() {
        return originalLocation;
    }

    public boolean originalAllowFlight() {
        return originalAllowFlight;
    }

    public boolean originalFlying() {
        return originalFlying;
    }

    public boolean originalInvisible() {
        return originalInvisible;
    }

    public boolean originalInvulnerable() {
        return originalInvulnerable;
    }

    public boolean originalCollidable() {
        return originalCollidable;
    }

    public boolean originalSprinting() {
        return originalSprinting;
    }

    public boolean originalSneaking() {
        return originalSneaking;
    }

    public ObserverStateSnapshot originalState() {
        return originalState;
    }

    public LookSynchronizer.Tracker lookTracker() {
        return lookTracker;
    }

    public void setBossBar(BossBar bossBar) {
        this.bossBar = bossBar;
    }

    public void removeBossBar() {
        if (bossBar != null) {
            observer.hideBossBar(bossBar);
            bossBar = null;
        }
    }

    public Vector sampleTargetMovement(Location currentLocation) {
        Vector movement = currentLocation.toVector().subtract(previousTargetLocation.toVector());
        previousTargetLocation = currentLocation.clone();
        return movement;
    }

    public void resetTargetMovement(Location location) {
        previousTargetLocation = location.clone();
    }

    public Entity targetVehicle() {
        return targetVehicle;
    }

    public ArmorStand ridingProxy() {
        return ridingProxy;
    }

    public boolean isFollowingVehicle(Entity vehicle) {
        return targetVehicle != null
                && ridingProxy != null
                && targetVehicle.getUniqueId().equals(vehicle.getUniqueId());
    }

    public void setRidingState(Entity targetVehicle, ArmorStand ridingProxy) {
        this.targetVehicle = targetVehicle;
        this.ridingProxy = ridingProxy;
    }

    public void clearRidingState() {
        targetVehicle = null;
        ridingProxy = null;
    }

    public boolean inventorySyncEnabled() {
        return inventorySyncEnabled;
    }

    public void setInventorySyncEnabled(boolean inventorySyncEnabled) {
        this.inventorySyncEnabled = inventorySyncEnabled;
    }

    public Inventory targetOpenInventory() {
        return targetOpenInventory;
    }

    public void setTargetOpenInventory(Inventory targetOpenInventory) {
        this.targetOpenInventory = targetOpenInventory;
    }

    public Inventory observerOpenInventory() {
        return observerOpenInventory;
    }

    public Inventory craftingMirror() {
        return craftingMirror;
    }

    public void setObserverOpenInventory(Inventory observerOpenInventory, Inventory craftingMirror) {
        this.observerOpenInventory = observerOpenInventory;
        this.craftingMirror = craftingMirror;
    }

    public void clearObserverOpenInventory() {
        observerOpenInventory = null;
        craftingMirror = null;
    }

    public void setTask(BukkitTask task) {
        this.task = task;
    }

    public void cancelTask() {
        if (task != null) {
            task.cancel();
        }
    }
}
