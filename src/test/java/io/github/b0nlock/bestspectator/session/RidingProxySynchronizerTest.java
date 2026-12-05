package io.github.b0nlock.bestspectator.session;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Camel;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Strider;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.AbstractHorseInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RidingProxySynchronizerTest {
    @Test
    void recognizesOnlyTheFirstBoatPassengerAsTheDriver() {
        Boat boat = mock(Boat.class);
        Player driver = mock(Player.class);
        Player passenger = mock(Player.class);
        when(boat.getPassengers()).thenReturn(List.of(driver, passenger));

        assertTrue(RidingProxySynchronizer.isBoatDriver(driver, boat));
        assertFalse(RidingProxySynchronizer.isBoatDriver(passenger, boat));
    }

    @Test
    void offsetsProxyForBoatDriverByPointTwoBlocks() {
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);
        Boat boat = mock(Boat.class);
        Player driver = mock(Player.class);
        when(boat.getPassengers()).thenReturn(List.of(driver));

        Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, driver, boat);

        assertEquals(64.2, proxyLocation.getY(), 1.0e-9);
        assertEquals(64.0, targetLocation.getY(), 1.0e-9);
    }

    @Test
    void raisesProxyByAdditionalPointEightForBoatPassengersAfterTheDriver() {
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);
        Boat boat = mock(Boat.class);
        Player driver = mock(Player.class);
        Player passenger = mock(Player.class);
        when(boat.getPassengers()).thenReturn(List.of(driver, passenger));

        Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, passenger, boat);

        assertEquals(65.0, proxyLocation.getY(), 1.0e-9);
        assertEquals(64.0, targetLocation.getY(), 1.0e-9);
    }

    @Test
    void offsetsProxyForOtherVehiclesByPointSixBlocks() {
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);

        Location proxyLocation = RidingProxySynchronizer.proxyLocation(
                targetLocation,
                mock(Player.class),
                mock(Entity.class)
        );

        assertEquals(64.6, proxyLocation.getY(), 1.0e-9);
        assertEquals(64.0, targetLocation.getY(), 1.0e-9);
    }

    @Test
    void offsetsProxyForSaddledHorseLikeVehicleByOnePointFourBlocks() {
        AbstractHorse horse = mock(AbstractHorse.class);
        AbstractHorseInventory inventory = mock(AbstractHorseInventory.class);
        when(horse.getInventory()).thenReturn(inventory);
        when(inventory.getSaddle()).thenReturn(new ItemStack(Material.SADDLE));
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);

        Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, mock(Player.class), horse);

        assertEquals(65.4, proxyLocation.getY(), 1.0e-9);
    }

    @Test
    void offsetsProxyForSaddledCamelByTwoPointTwoBlocks() {
        Camel camel = mock(Camel.class);
        AbstractHorseInventory inventory = mock(AbstractHorseInventory.class);
        when(camel.getInventory()).thenReturn(inventory);
        when(inventory.getSaddle()).thenReturn(new ItemStack(Material.SADDLE));
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);

        Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, mock(Player.class), camel);

        assertEquals(66.2, proxyLocation.getY(), 1.0e-9);
    }

    @Test
    void keepsUnsaddledHorseLikeVehicleAtPointSixBlocks() {
        AbstractHorse horse = mock(AbstractHorse.class);
        AbstractHorseInventory inventory = mock(AbstractHorseInventory.class);
        when(horse.getInventory()).thenReturn(inventory);
        when(inventory.getSaddle()).thenReturn(null);
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);

        Location proxyLocation = RidingProxySynchronizer.proxyLocation(targetLocation, mock(Player.class), horse);

        assertEquals(64.6, proxyLocation.getY(), 1.0e-9);
    }

    @Test
    void keepsPigAndStriderProxyOffsetAtPointSixBlocks() {
        Location targetLocation = new Location(mock(World.class), 1.0, 64.0, 2.0);

        assertEquals(
                64.6,
                RidingProxySynchronizer.proxyLocation(targetLocation, mock(Player.class), mock(Pig.class)).getY(),
                1.0e-9
        );
        assertEquals(
                64.6,
                RidingProxySynchronizer.proxyLocation(targetLocation, mock(Player.class), mock(Strider.class)).getY(),
                1.0e-9
        );
    }

    @Test
    void teleportsProxyToTargetPositionIncludingTargetHeight() {
        ArmorStand proxy = mock(ArmorStand.class);
        World world = mock(World.class);
        Location previous = new Location(world, 0.0, 64.0, 0.0);
        Location next = new Location(world, 0.15, 66.25, 0.0, 90.0f, 0.0f);
        when(proxy.getLocation()).thenReturn(previous);
        when(proxy.teleport(
                next,
                PlayerTeleportEvent.TeleportCause.PLUGIN
        )).thenReturn(true);

        assertTrue(RidingProxySynchronizer.followTarget(proxy, next));

        verify(proxy).teleport(
                next,
                PlayerTeleportEvent.TeleportCause.PLUGIN
        );
        verify(proxy).setVelocity(new Vector());
        verify(proxy).setRotation(90.0f, 0.0f);
    }

    @Test
    void doesNotTeleportProxyWhenTargetIsStationary() {
        ArmorStand proxy = mock(ArmorStand.class);
        Location location = new Location(mock(World.class), 0.0, 64.0, 0.0);
        when(proxy.getLocation()).thenReturn(location);

        assertTrue(RidingProxySynchronizer.followTarget(proxy, location));

        org.mockito.Mockito.verify(
                proxy,
                org.mockito.Mockito.never()
        ).teleport(
                location,
                PlayerTeleportEvent.TeleportCause.PLUGIN
        );
    }
}
