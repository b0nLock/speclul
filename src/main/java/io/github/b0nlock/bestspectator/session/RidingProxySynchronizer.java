package io.github.b0nlock.bestspectator.session;

import org.bukkit.Location;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Camel;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public final class RidingProxySynchronizer {
    private static final double POSITION_EPSILON_SQUARED = 1.0e-6;

    private RidingProxySynchronizer() {
    }

    public static Location proxyLocation(Location targetLocation, Player target, Entity targetVehicle) {
        double heightOffset;
        if (targetVehicle instanceof Boat) {
            heightOffset = isNonDriverBoatPassenger(target, targetVehicle) ? 1.0 : 0.2;
        } else if (targetVehicle instanceof Camel camel && hasSaddle(camel)) {
            heightOffset = 2.2;
        } else if (targetVehicle instanceof AbstractHorse horse && hasSaddle(horse)) {
            heightOffset = 1.4;
        } else {
            heightOffset = 0.6;
        }
        return targetLocation.clone().add(0.0, heightOffset, 0.0);
    }

    public static boolean isBoatDriver(Player target, Entity vehicle) {
        return vehicle instanceof Boat boat
                && !boat.getPassengers().isEmpty()
                && boat.getPassengers().getFirst().equals(target);
    }

    private static boolean isNonDriverBoatPassenger(Player target, Entity boat) {
        return boat.getPassengers().indexOf(target) > 0;
    }

    private static boolean hasSaddle(AbstractHorse horse) {
        ItemStack saddle = horse.getInventory().getSaddle();
        return saddle != null && !saddle.getType().isAir();
    }

    public static boolean followTarget(ArmorStand proxy, Location targetLocation) {
        Location proxyLocation = proxy.getLocation();
        boolean positionChanged = proxyLocation.getWorld() != targetLocation.getWorld()
                || proxyLocation.distanceSquared(targetLocation) > POSITION_EPSILON_SQUARED;
        if (positionChanged && !proxy.teleport(
                targetLocation,
                PlayerTeleportEvent.TeleportCause.PLUGIN
        )) {
            return false;
        }

        proxy.setVelocity(new Vector());
        proxy.setRotation(targetLocation.getYaw(), targetLocation.getPitch());
        return true;
    }
}
