package com.navidad;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Nadie puede hacerte daño mientras ves la presentacion, porque no puedes moverte. */
public class CineGuard {
    private static final long LENGTH_MS = 70_000;
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    public static void protect(ServerPlayer p) {
        UNTIL.put(p.getUUID(), System.currentTimeMillis() + LENGTH_MS);
    }

    public static void protect(ServerPlayer p, long millis) {
        UNTIL.put(p.getUUID(), System.currentTimeMillis() + millis);
    }

    public static void release(ServerPlayer p) {
        UNTIL.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Long until = UNTIL.get(p.getUUID());
        if (until != null && System.currentTimeMillis() < until) e.setCanceled(true);
    }
}
