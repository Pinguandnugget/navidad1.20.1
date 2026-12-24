package com.navidad;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Aplica los valores del menu a las entidades, conservando el porcentaje de vida. */
public final class Stats {
    private static void set(LivingEntity e, Attribute attribute, double value) {
        AttributeInstance a = e.getAttribute(attribute);
        if (a != null) a.setBaseValue(value);
    }

    private static void apply(LivingEntity e, double health, double damage, double speed) {
        float ratio = e.getMaxHealth() > 0 ? e.getHealth() / e.getMaxHealth() : 1F;
        set(e, Attributes.MAX_HEALTH, health);
        set(e, Attributes.ATTACK_DAMAGE, damage);
        set(e, Attributes.MOVEMENT_SPEED, speed);
        e.setHealth(e.getMaxHealth() * ratio);
    }

    public static void krampus(Krampus k, EventData d) {
        // vanilla limita la vida a 1024; lo que pase de ahi se convierte en resistencia
        apply(k, Math.min(1024, d.get("jefe_vida")), d.get("jefe_danio"), 0.3 * d.get("jefe_velocidad") / 100);
        set(k, Attributes.ARMOR, d.get("jefe_armadura"));
    }

    public static void elf(DuendeMalo e, EventData d) {
        apply(e, Math.min(1024, d.get("elfo_vida")), d.get("elfo_danio"), 0.3 * d.get("elfo_velocidad") / 100);
    }

    /** Mobs que salen de los regalos: porcentajes sobre su valor normal. */
    public static void giftMob(LivingEntity e, EventData d) {
        AttributeInstance health = e.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Math.min(1024, health.getBaseValue() * d.get("mob_vida") / 100));
            e.setHealth(e.getMaxHealth());
        }
        AttributeInstance damage = e.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(damage.getBaseValue() * d.get("mob_danio") / 100);
    }

    private Stats() {
    }
}
