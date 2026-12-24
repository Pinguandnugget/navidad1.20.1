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
        entity.hurt(entity.damageSources().wither(), 1.0F);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % Math.max(10, 40 >> amplifier) == 0;
    }
}
