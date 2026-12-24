package com.navidad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;

public class DuendeMalo extends Zombie implements Animated {
    private int animId;
    private int animStart;

    @Override
    public int animId() {
        return animId;
    }

    @Override
    public int animStart() {
        return animStart;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= ATTACK && id <= OFFER) {
            animId = id;
            animStart = tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    public DuendeMalo(EntityType<? extends DuendeMalo> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        setBaby(false);
        Stats.elf(this, EventData.get(level.getLevel().getServer()));
        setHealth(getMaxHealth());
        return result;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, ATTACK);
        int seconds = level().getServer() == null ? 0 : EventData.get(level().getServer()).getInt("maldicion_seg");
        boolean hit = super.doHurtTarget(target);
        if (hit && seconds > 0 && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(NavidadMod.MALDICION.get(), seconds * 20), this);
            if (random.nextFloat() < 0.25F) level().broadcastEntityEvent(this, LAUGH);
        }
        return hit;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return 0.9F;
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }
}
