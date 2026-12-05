package io.github.b0nlock.bestspectator.session;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ObservationActionListener implements Listener {
    private final ObserverSessionManager sessions;
    private final Map<UUID, PendingAttack> pendingAttacks = new HashMap<>();

    public ObservationActionListener(ObserverSessionManager sessions) {
        this.sessions = sessions;
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetBlockBreak(BlockBreakEvent event) {
        sessions.syncTargetBlockBreak(event.getPlayer(), event.getBlock());
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onObserverEntityChangeBlock(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Player player) {
            cancelIfObserving(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onObserverBlockForm(EntityBlockFormEvent event) {
        if (event.getEntity() instanceof Player player) {
            cancelIfObserving(player, event);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetBlockPlace(BlockPlaceEvent event) {
        sessions.syncTargetBlockPlace(
                event.getPlayer(),
                event.getBlockPlaced().getLocation(),
                event.getItemInHand().getType()
        );
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetItemInteract(PlayerInteractEvent event) {
        if (sessions.isTarget(event.getPlayer().getUniqueId())) {
            sessions.scheduleTargetItemUseSync(event.getPlayer());
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onDamageEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            cancelIfObserving(player, event);
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            cancelIfObserving(player, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onObserverDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && sessions.isObserving(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onObserverFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && sessions.isObserving(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onObserverHealthRegain(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player && sessions.isObserving(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        if (event.isFlying() && sessions.isObserving(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onToggleSprint(PlayerToggleSprintEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onObserverDismount(EntityDismountEvent event) {
        if (event.isCancellable()
                && event.getEntity() instanceof Player observer
                && sessions.shouldPreventObserverDismount(
                        observer.getUniqueId(),
                        event.getDismounted()
                )) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player target && event.getFinalDamage() > 0.0) {
            sessions.syncTargetDamage(target);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player target && event.getFinalDamage() > 0.0) {
            PendingAttack pendingAttack = pendingAttacks.remove(target.getUniqueId());
            boolean sprinting = pendingAttack != null
                    && pendingAttack.victimId().equals(event.getEntity().getUniqueId())
                    ? pendingAttack.sprinting()
                    : target.isSprinting();
            sessions.syncTargetAttack(target, event.getEntity(), event.isCritical(), sprinting);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPrePlayerAttack(PrePlayerAttackEntityEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        if (!sessions.isTarget(playerId) || event.isCancelled() || !event.willAttack()) {
            pendingAttacks.remove(playerId);
            return;
        }
        pendingAttacks.put(
                playerId,
                new PendingAttack(event.getAttacked().getUniqueId(), event.getPlayer().isSprinting())
        );
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        pendingAttacks.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetExperiencePickup(PlayerPickupExperienceEvent event) {
        sessions.syncTargetExperiencePickup(event.getPlayer());
    }

    @EventHandler
    public void onEntityTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player && sessions.isObserving(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAdvancementCriterionGrant(PlayerAdvancementCriterionGrantEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            cancelIfObserving(player, event);
        }
    }

    @EventHandler
    public void onExperiencePickup(PlayerPickupExperienceEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            cancelIfObserving(player, event);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player target && sessions.isTarget(target.getUniqueId())) {
            sessions.scheduleTargetInventoryOpen(
                    target,
                    event.getView().getTopInventory(),
                    event.getView().getTitle()
            );
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player target) {
            sessions.syncTargetInventoryClose(target, event.getView().getTopInventory());
            sessions.scheduleObserverItemUseMetadataRestart(target, event.getView().getTopInventory());
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            cancelIfObserving(player, event);
        }
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetItemConsume(PlayerItemConsumeEvent event) {
        if (sessions.isTarget(event.getPlayer().getUniqueId())) {
            sessions.scheduleTargetItemUseSync(event.getPlayer());
        }
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetSwapHands(PlayerSwapHandItemsEvent event) {
        if (sessions.isTarget(event.getPlayer().getUniqueId())) {
            sessions.scheduleTargetItemUseSync(event.getPlayer());
        }
    }

    @EventHandler
    public void onHeldItemChange(PlayerItemHeldEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetHeldItemChange(PlayerItemHeldEvent event) {
        if (sessions.isTarget(event.getPlayer().getUniqueId())) {
            sessions.scheduleTargetItemUseSync(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTargetBowShot(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player target && sessions.isTarget(target.getUniqueId())) {
            sessions.scheduleTargetItemUseSync(target);
        }
    }

    @EventHandler
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onBucketFill(PlayerBucketFillEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onLeash(PlayerLeashEntityEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    @EventHandler
    public void onShear(PlayerShearEntityEvent event) {
        cancelIfObserving(event.getPlayer(), event);
    }

    private void cancelIfObserving(Player player, org.bukkit.event.Cancellable event) {
        if (sessions.isObserving(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    private record PendingAttack(UUID victimId, boolean sprinting) {
    }
}
