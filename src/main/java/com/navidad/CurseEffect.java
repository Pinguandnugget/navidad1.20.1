package com.navidad;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Danio como el wither y, ademas, mala suerte al abrir regalos (ver EventManager). */
public class CurseEffect extends MobEffect {
    public CurseEffect() {
        super(MobEffectCategory.HARMFUL, 0x3B7A2A);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().getServer() == null) return;
        float damage = (float) EventData.get(entity.level().getServer()).get("maldicion_danio");
        if (damage > 0) entity.hurt(entity.damageSources().wither(), damage);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % Math.max(10, 40 >> amplifier) == 0;
    }
}
