package io.github.b0nlock.bestspectator;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import io.github.b0nlock.bestspectator.command.ObserveCommand;
import io.github.b0nlock.bestspectator.session.ObservationActionListener;
import io.github.b0nlock.bestspectator.session.ObserverSessionManager;
import io.github.b0nlock.bestspectator.session.ObserverStateSnapshot;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ArmorStand;
import org.bukkit.block.Block;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ObservationPluginTest {
    private ServerMock server;
    private BestSpectatorPlugin plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(BestSpectatorPlugin.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void observeCommandMirrorsStateAndRestoresObserverStateOnStop() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        PlayerMock other = server.addPlayer("other");
        observer.setOp(true);

        ItemStack originalItem = new ItemStack(Material.DIAMOND);
        ItemStack targetItem = new ItemStack(Material.GOLD_INGOT, 4);
        observer.getInventory().setItem(0, originalItem);
        target.getInventory().setItem(0, targetItem);
        target.setFoodLevel(7);
        target.setLevel(12);
        target.setExp(0.5f);
        target.setGameMode(GameMode.SURVIVAL);

        assertTrue(server.dispatchCommand(observer, "spectate target"));
        assertFalse(observer.canSee(target));
        assertFalse(target.canSee(observer));
        assertFalse(other.canSee(observer));
        assertTrue(other.canSee(target));
        assertEquals(targetItem, observer.getInventory().getItem(0));
        assertEquals(7, observer.getFoodLevel());
        assertEquals(12, observer.getLevel());
        assertEquals(0.5f, observer.getExp());
        assertEquals(GameMode.SURVIVAL, observer.getGameMode());
        assertTrue(observer.getAllowFlight());
        assertFalse(observer.isFlying());
        var bossBars = observer.activeBossBars().iterator();
        assertTrue(bossBars.hasNext());
        assertEquals(
                "Наблюдаете за target",
                PlainTextComponentSerializer.plainText().serialize(bossBars.next().name())
        );

        assertTrue(server.dispatchCommand(observer, "spectate"));
        assertFalse(observer.activeBossBars().iterator().hasNext());
        assertTrue(observer.canSee(target));
        assertTrue(target.canSee(observer));
        assertTrue(other.canSee(observer));
        assertEquals(originalItem, observer.getInventory().getItem(0));
        assertFalse(observer.getAllowFlight());
    }

    @Test
    void targetBlockBreakTeleportsObserverWhenTheyAreMoreThanOneAndAHalfBlocksApart() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        observer.setOp(true);
        assertTrue(server.dispatchCommand(observer, "spectate target"));

        Location targetLocation = target.getLocation();
        observer.teleport(targetLocation.clone().add(2.0, 0.0, 0.0));
        BlockBreakEvent event = new BlockBreakEvent(targetLocation.getBlock(), target);

        server.getPluginManager().callEvent(event);

        assertTrue(observer.getLocation().distance(targetLocation) < 0.001);
    }

    @Test
    void targetBlockPlaceTeleportsObserverWhenTheyAreMoreThanOneAndAHalfBlocksApart() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        observer.setOp(true);
        assertTrue(server.dispatchCommand(observer, "spectate target"));

        Location targetLocation = target.getLocation();
        observer.teleport(targetLocation.clone().add(2.0, 0.0, 0.0));
        Block placedBlock = targetLocation.getBlock().getRelative(0, 1, 0);
        Block againstBlock = placedBlock.getRelative(0, -1, 0);
        BlockPlaceEvent event = new BlockPlaceEvent(
                placedBlock,
                placedBlock.getState(),
                againstBlock,
                new ItemStack(Material.STONE),
                target,
                true,
                EquipmentSlot.HAND
        );

        server.getPluginManager().callEvent(event);

        assertTrue(observer.getLocation().distance(targetLocation) < 0.001);
    }

    @Test
    void spectateCommandSwitchesTargetAndSupportsInventoryName() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock first = server.addPlayer("first");
        PlayerMock inventory = server.addPlayer("inventory");
        observer.setOp(true);

        assertTrue(server.dispatchCommand(observer, "spectate first"));
        assertFalse(observer.canSee(first));

        assertTrue(server.dispatchCommand(observer, "spectate inventory"));
        assertTrue(observer.canSee(first));
        assertFalse(observer.canSee(inventory));

        assertTrue(server.dispatchCommand(observer, "spectate"));
        assertTrue(observer.canSee(inventory));
    }

    @Test
    void spectateCanAssignAnotherPlayerToObserveWithSeparatePermission() {
        PlayerMock admin = server.addPlayer("admin");
        PlayerMock target = server.addPlayer("target");
        PlayerMock observer = server.addPlayer("observer");
        admin.setOp(true);

        assertTrue(server.dispatchCommand(admin, "spectate target observer"));

        assertFalse(observer.canSee(target));
        assertTrue(admin.canSee(target));
        assertTrue(admin.nextMessage().contains("observer теперь наблюдает за игроком target"));
    }

    @Test
    void spectateAssignmentRequiresItsOwnPermission() {
        PlayerMock admin = server.addPlayer("admin");
        PlayerMock target = server.addPlayer("target");
        PlayerMock observer = server.addPlayer("observer");
        admin.setOp(true);
        admin.addAttachment(plugin, "bestspectator.observe.assign", false);

        assertTrue(server.dispatchCommand(admin, "spectate target observer"));

        assertTrue(observer.canSee(target));
        assertTrue(admin.nextMessage().contains("нет права назначать наблюдение"));
    }

    @Test
    void cannotObserveSelfOrAPlayerWhoIsAlreadyObserving() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        PlayerMock finalTarget = server.addPlayer("finalTarget");
        ObserverSessionManager sessions = new ObserverSessionManager(plugin);

        assertThrows(IllegalArgumentException.class, () -> sessions.start(observer, observer));

        sessions.start(target, finalTarget);
        assertThrows(IllegalStateException.class, () -> sessions.start(observer, target));

        assertFalse(sessions.isObserving(observer.getUniqueId()));
        assertTrue(sessions.isObserving(target.getUniqueId()));
        sessions.stopAll();
    }

    @Test
    void stopsExistingViewersWhenTheirTargetStartsObserving() {
        PlayerMock viewer = server.addPlayer("viewer");
        PlayerMock newObserver = server.addPlayer("newObserver");
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = new ObserverSessionManager(plugin);

        sessions.start(viewer, newObserver);
        sessions.start(newObserver, target);

        assertFalse(sessions.isObserving(viewer.getUniqueId()));
        assertTrue(sessions.isObserving(newObserver.getUniqueId()));
        sessions.stopAll();
    }

    @Test
    void observerCannotEnableFlightWhileObserving() {
        PlayerMock observer = server.addPlayer("observer");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isObserving(observer.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        PlayerToggleFlightEvent event = mock(PlayerToggleFlightEvent.class);
        when(event.getPlayer()).thenReturn(observer);
        when(event.isFlying()).thenReturn(true);

        listener.onToggleFlight(event);

        verify(event).setCancelled(true);
    }

    @Test
    void observerCannotOverrideMirroredSprintOrSneakState() {
        PlayerMock observer = server.addPlayer("observer");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isObserving(observer.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);

        PlayerToggleSprintEvent sprintEvent = mock(PlayerToggleSprintEvent.class);
        when(sprintEvent.getPlayer()).thenReturn(observer);
        listener.onToggleSprint(sprintEvent);
        verify(sprintEvent).setCancelled(true);

        PlayerToggleSneakEvent sneakEvent = mock(PlayerToggleSneakEvent.class);
        when(sneakEvent.getPlayer()).thenReturn(observer);
        listener.onToggleSneak(sneakEvent);
        verify(sneakEvent).setCancelled(true);
    }

    @Test
    void observerCannotDismountFromProxyWhileTargetIsRiding() {
        PlayerMock observer = server.addPlayer("observer");
        ArmorStand proxy = mock(ArmorStand.class);
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.shouldPreventObserverDismount(observer.getUniqueId(), proxy)).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        EntityDismountEvent event = mock(EntityDismountEvent.class);
        when(event.isCancellable()).thenReturn(true);
        when(event.getEntity()).thenReturn(observer);
        when(event.getDismounted()).thenReturn(proxy);

        listener.onObserverDismount(event);

        verify(event).setCancelled(true);
    }

    @Test
    void observerCannotLoseFoodOrRegainHealthIndependentlyWhileObserving() {
        PlayerMock observer = server.addPlayer("observer");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isObserving(observer.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);

        FoodLevelChangeEvent foodChange = mock(FoodLevelChangeEvent.class);
        when(foodChange.getEntity()).thenReturn(observer);
        listener.onObserverFoodLevelChange(foodChange);
        verify(foodChange).setCancelled(true);

        EntityRegainHealthEvent healthRegain = mock(EntityRegainHealthEvent.class);
        when(healthRegain.getEntity()).thenReturn(observer);
        listener.onObserverHealthRegain(healthRegain);
        verify(healthRegain).setCancelled(true);
    }

    @Test
    void observerCannotCauseEntityBlockChanges() {
        PlayerMock observer = server.addPlayer("observer");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isObserving(observer.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        EntityChangeBlockEvent event = mock(EntityChangeBlockEvent.class);
        when(event.getEntity()).thenReturn(observer);

        listener.onObserverEntityChangeBlock(event);

        verify(event).setCancelled(true);
    }

    @Test
    void observerCannotTriggerFrostWalkerBlockFormation() {
        PlayerMock observer = server.addPlayer("observer");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isObserving(observer.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        EntityBlockFormEvent event = mock(EntityBlockFormEvent.class);
        when(event.getEntity()).thenReturn(observer);

        listener.onObserverBlockForm(event);

        verify(event).setCancelled(true);
    }

    @Test
    void inventorySynchronizationCanBeToggledForCurrentSession() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = new ObserverSessionManager(plugin);
        sessions.start(observer, target);
        ObserveCommand command = new ObserveCommand(sessions);
        Command observeCommand = mock(Command.class);

        command.onCommand(observer, observeCommand, "observe", new String[]{"off"});
        assertFalse(sessions.isInventorySyncEnabled(observer.getUniqueId()));

        command.onCommand(observer, observeCommand, "observe", new String[]{});
        assertTrue(sessions.isInventorySyncEnabled(observer.getUniqueId()));
        sessions.stop(observer.getUniqueId());
    }

    @Test
    void targetContainerOpensForObserverUsingTheSameInventory() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = new ObserverSessionManager(plugin);
        sessions.start(observer, target);
        server.getPluginManager().registerEvents(new ObservationActionListener(sessions), plugin);

        Inventory chestInventory = Bukkit.createInventory(null, InventoryType.CHEST);
        ItemStack storedItem = new ItemStack(Material.DIAMOND, 3);
        chestInventory.setItem(0, storedItem);
        target.openInventory(chestInventory);
        server.getScheduler().performTicks(2);

        assertEquals(chestInventory, observer.getOpenInventory().getTopInventory());
        assertEquals(storedItem, observer.getOpenInventory().getItem(0));

        sessions.setInventorySyncEnabled(observer.getUniqueId(), false);
        assertEquals(chestInventory, target.getOpenInventory().getTopInventory());
        assertFalse(observer.getOpenInventory().getTopInventory() == chestInventory);
        sessions.stop(observer.getUniqueId());
    }

    @Test
    void damageAndAdvancementAreCancelledOnlyDuringObservation() {
        PlayerMock observer = server.addPlayer("observer");
        server.addPlayer("target");
        observer.setOp(true);
        ObserverSessionManager sessions = new ObserverSessionManager(plugin);
        sessions.start(observer, server.getPlayer("target"));
        ObservationActionListener listener = new ObservationActionListener(sessions);

        EntityDamageEvent damage = new EntityDamageEvent(
                observer,
                EntityDamageEvent.DamageCause.CUSTOM,
                1.0
        );
        listener.onObserverDamage(damage);
        assertTrue(damage.isCancelled());

        PlayerAdvancementCriterionGrantEvent advancement = mock(PlayerAdvancementCriterionGrantEvent.class);
        when(advancement.getPlayer()).thenReturn(observer);
        listener.onAdvancementCriterionGrant(advancement);
        verify(advancement).setCancelled(true);

        sessions.stop(observer.getUniqueId());

        EntityDamageEvent afterStop = new EntityDamageEvent(
                observer,
                EntityDamageEvent.DamageCause.CUSTOM,
                1.0
        );
        listener.onObserverDamage(afterStop);
        assertFalse(afterStop.isCancelled());

        clearInvocations(advancement);
        listener.onAdvancementCriterionGrant(advancement);
        verify(advancement, org.mockito.Mockito.never()).setCancelled(true);
    }

    @Test
    void targetDamageIsForwardedToTheSessionManager() {
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(target);
        when(event.isCancelled()).thenReturn(false);
        when(event.getFinalDamage()).thenReturn(2.0);

        listener.onTargetDamage(event);

        verify(sessions).syncTargetDamage(target);
    }

    @Test
    void targetItemInteractionSchedulesImmediateUseStateSynchronization() {
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isTarget(target.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        PlayerInteractEvent event = mock(PlayerInteractEvent.class);
        when(event.getPlayer()).thenReturn(target);

        listener.onTargetItemInteract(event);

        verify(sessions).scheduleTargetItemUseSync(target);
    }

    @Test
    void observerMenuCloseSchedulesItemUseMetadataRestart() {
        PlayerMock observer = server.addPlayer("observer");
        Inventory inventory = mock(Inventory.class);
        InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(inventory);
        InventoryCloseEvent event = mock(InventoryCloseEvent.class);
        when(event.getPlayer()).thenReturn(observer);
        when(event.getView()).thenReturn(view);
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        ObservationActionListener listener = new ObservationActionListener(sessions);

        listener.onInventoryClose(event);

        verify(sessions).scheduleObserverItemUseMetadataRestart(observer, inventory);
    }

    @Test
    void targetAttackIsForwardedForEffectSynchronization() {
        PlayerMock target = server.addPlayer("target");
        Entity victim = mock(Entity.class);
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isTarget(target.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        PrePlayerAttackEntityEvent preAttack = mock(PrePlayerAttackEntityEvent.class);
        when(preAttack.getPlayer()).thenReturn(target);
        when(preAttack.getAttacked()).thenReturn(victim);
        when(victim.getUniqueId()).thenReturn(UUID.randomUUID());
        when(preAttack.willAttack()).thenReturn(true);
        when(preAttack.isCancelled()).thenReturn(false);
        target.setSprinting(true);
        listener.onPrePlayerAttack(preAttack);

        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(target);
        when(event.getEntity()).thenReturn(victim);
        when(event.getFinalDamage()).thenReturn(3.0);
        when(event.isCritical()).thenReturn(true);
        when(event.isCancelled()).thenReturn(false);

        listener.onTargetAttack(event);

        verify(sessions).syncTargetAttack(target, victim, true, true);
    }

    @Test
    void targetBlockBreakIsForwardedForSoundSynchronization() {
        PlayerMock target = server.addPlayer("target");
        Block block = mock(Block.class);
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        org.bukkit.event.block.BlockBreakEvent event = mock(org.bukkit.event.block.BlockBreakEvent.class);
        when(event.getPlayer()).thenReturn(target);
        when(event.getBlock()).thenReturn(block);

        listener.onTargetBlockBreak(event);

        verify(sessions).syncTargetBlockBreak(target, block);
    }

    @Test
    void targetBlockPlaceIsForwardedForSoundSynchronization() {
        PlayerMock target = server.addPlayer("target");
        Block block = mock(Block.class);
        Location location = new Location(target.getWorld(), 1, 2, 3);
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        BlockPlaceEvent event = mock(BlockPlaceEvent.class);
        when(event.getPlayer()).thenReturn(target);
        when(event.getBlockPlaced()).thenReturn(block);
        when(block.getLocation()).thenReturn(location);
        when(event.getItemInHand()).thenReturn(new ItemStack(Material.STONE));

        listener.onTargetBlockPlace(event);

        verify(sessions).syncTargetBlockPlace(target, location, Material.STONE);
    }

    @Test
    void targetExperiencePickupIsForwardedForSoundSynchronization() {
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        PlayerPickupExperienceEvent event = mock(PlayerPickupExperienceEvent.class);
        when(event.getPlayer()).thenReturn(target);

        listener.onTargetExperiencePickup(event);

        verify(sessions).syncTargetExperiencePickup(target);
    }

    @Test
    void experiencePickupIsCancelledWhileObserving() {
        PlayerMock observer = server.addPlayer("observer");
        ObserverSessionManager sessions = mock(ObserverSessionManager.class);
        when(sessions.isObserving(observer.getUniqueId())).thenReturn(true);
        ObservationActionListener listener = new ObservationActionListener(sessions);
        PlayerPickupExperienceEvent event = mock(PlayerPickupExperienceEvent.class);
        when(event.getPlayer()).thenReturn(observer);

        listener.onExperiencePickup(event);

        verify(event).setCancelled(true);
    }

    @Test
    void commandRequiresPermissionAndRejectsSelfObservation() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");

        observer.setOp(false);
        server.dispatchCommand(observer, "spectate target");
        assertTrue(observer.canSee(target));

        observer.setOp(true);
        GameMode originalGameMode = observer.getGameMode();
        server.dispatchCommand(observer, "spectate observer");
        assertEquals(originalGameMode, observer.getGameMode());
        assertTrue(observer.canSee(target));
    }

    @Test
    void followsTargetTeleportsAndGameModeChanges() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        ObserverSessionManager sessions = new ObserverSessionManager(plugin);
        sessions.start(observer, target);

        target.setGameMode(GameMode.ADVENTURE);
        sessions.syncTargetGameMode(target);
        assertEquals(GameMode.ADVENTURE, observer.getGameMode());

        Location destination = new Location(target.getWorld(), 8, 70, -3, 90, 15);
        target.teleport(destination);
        sessions.followTarget(target);
        assertEquals(destination.getX(), observer.getLocation().getX());
        assertEquals(destination.getY(), observer.getLocation().getY());
        assertEquals(destination.getZ(), observer.getLocation().getZ());
        assertEquals(destination.getYaw(), observer.getLocation().getYaw());

        sessions.stopWatchingTarget(target.getUniqueId());
        assertEquals(GameMode.SURVIVAL, observer.getGameMode());
        assertTrue(observer.canSee(target));
    }

    @Test
    void observerStateSnapshotMirrorsAndRestoresInventoryAndHud() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        ItemStack original = new ItemStack(Material.DIAMOND);
        ItemStack mirrored = new ItemStack(Material.IRON_INGOT, 3);
        observer.getInventory().setItem(0, original);
        observer.getInventory().setHelmet(new ItemStack(Material.LEATHER_HELMET));
        observer.getInventory().setItemInOffHand(new ItemStack(Material.SHIELD));
        observer.getInventory().setHeldItemSlot(2);
        observer.setHealth(14);
        observer.setSaturation(3.0f);
        observer.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 200, 0));
        ObserverStateSnapshot snapshot = ObserverStateSnapshot.capture(observer);

        target.getInventory().setItem(0, mirrored);
        target.getInventory().setHelmet(new ItemStack(Material.IRON_HELMET));
        target.getInventory().setItemInOffHand(new ItemStack(Material.TORCH));
        target.getInventory().setHeldItemSlot(4);
        target.setFoodLevel(5);
        target.setSaturation(2.0f);
        target.setLevel(3);
        target.setHealth(10);
        target.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1, false, false, false));

        snapshot.mirrorFrom(target, observer);
        assertEquals(mirrored, observer.getInventory().getItem(0));
        assertEquals(new ItemStack(Material.IRON_HELMET), observer.getInventory().getHelmet());
        assertEquals(new ItemStack(Material.TORCH), observer.getInventory().getItemInOffHand());
        assertEquals(4, observer.getInventory().getHeldItemSlot());
        assertEquals(5, observer.getFoodLevel());
        assertEquals(2.0f, observer.getSaturation());
        assertEquals(3, observer.getLevel());
        assertEquals(10, observer.getHealth(), 1.0e-9);
        assertTrue(observer.hasPotionEffect(PotionEffectType.SPEED));
        assertFalse(observer.hasPotionEffect(PotionEffectType.POISON));

        snapshot.restore(observer);
        assertEquals(original, observer.getInventory().getItem(0));
        assertEquals(new ItemStack(Material.LEATHER_HELMET), observer.getInventory().getHelmet());
        assertEquals(new ItemStack(Material.SHIELD), observer.getInventory().getItemInOffHand());
        assertEquals(2, observer.getInventory().getHeldItemSlot());
        assertEquals(3.0f, observer.getSaturation());
        assertEquals(14, observer.getHealth(), 1.0e-9);
        assertTrue(observer.hasPotionEffect(PotionEffectType.POISON));
        assertFalse(observer.hasPotionEffect(PotionEffectType.SPEED));
    }
}
