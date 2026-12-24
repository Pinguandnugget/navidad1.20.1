package com.navidad;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Impide bajarse de Krampus mientras te muerde. */
public class KrampusGuard {
    @SubscribeEvent
    public static void dismount(EntityMountEvent e) {
        if (e.isDismounting() && e.getEntityBeingMounted() instanceof Krampus k && k.isAlive()
                && e.getEntityMounting() instanceof ServerPlayer p && p.isAlive() && p.isShiftKeyDown()
                && k.isHolding(p)) {
            e.setCanceled(true);
        }
    }

    /** Si la victima se desconecta, se suelta antes: si no, Krampus se guardaria con ella. */
    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getVehicle() instanceof Krampus k) {
            k.release(false);
        }
    }
}
