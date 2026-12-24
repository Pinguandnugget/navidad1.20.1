package com.navidad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class Krampus extends Monster {
    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("KRAMPUS"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private int timer;
    private int next;

    public Krampus(EntityType<? extends Krampus> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 500;
    }

    public static AttributeSupplier.Builder createAttributes() {
        // 1024 es la vida maxima que permite vanilla; la resistencia se suma en hurt()
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024)
                .add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.ARMOR, 10);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private boolean furious() {
        return getHealth() < getMaxHealth() / 2;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 4 == 0) {
            sl.sendParticles(furious() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SNOWFLAKE,
                    getX(), getY() + 1.8, getZ(), 4, 0.8, 1.4, 0.8, 0.02);
        }
        EventData cfg = EventData.get(sl.getServer());
        int every = cfg.getInt("jefe_habilidad") * 20;
        if (furious()) every = every * 5 / 8;
        if (++timer == Math.max(1, every - 30)) {
            // aviso antes de cada ataque
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.2, getZ(), 150, 4, 0.1, 4, 0.01);
            playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 3.0F, 0.6F);
        }
        if (timer < every) return;
        timer = 0;
        List<ServerPlayer> near = sl.getPlayers(p -> !p.isCreative() && !p.isSpectator() && p.distanceToSqr(this) < 48 * 48);
        if (near.isEmpty()) return;
        ServerPlayer victim = near.get(random.nextInt(near.size()));
        switch (next++ % 4) {
            case 0 -> { // nova de hielo
                sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 25, 4, 0.5, 4, 0);
                playSound(SoundEvents.GLASS_BREAK, 3.0F, 0.5F);
                for (ServerPlayer p : near) {
                    if (p.distanceToSqr(this) < 81) {
                        p.hurt(damageSources().freeze(), (float) cfg.get("jefe_nova"));
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    }
                }
            }
            case 1 -> summonElves(sl, Math.min(cfg.getInt("jefe_duendes"), 2 + near.size() / 2));
            case 2 -> { // salto
                teleportTo(victim.getX(), victim.getY(), victim.getZ());
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 60, 1, 1.5, 1, 0.05);
                playSound(SoundEvents.ENDERMAN_TELEPORT, 3.0F, 0.5F);
            }
            default -> { // cadena: atrae a los lejanos
                for (ServerPlayer p : near) {
                    if (p.distanceToSqr(this) < 100) continue;
                    Vec3 pull = position().subtract(p.position()).normalize().scale(1.4);
                    p.setDeltaMovement(pull.x, 0.5, pull.z);
                    p.hurtMarked = true;
                }
                playSound(SoundEvents.CHAIN_BREAK, 3.0F, 0.6F);
            }
        }
    }

    private void summonElves(ServerLevel sl, int count) {
        int alive = sl.getEntitiesOfClass(DuendeMalo.class, getBoundingBox().inflate(40)).size();
        for (int i = alive; i < count; i++) {
            BlockPos pos = blockPosition().offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
            NavidadMod.DUENDE_MALO.get().spawn(sl, pos, MobSpawnType.EVENT);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // /kill y el vacio no se reducen
        boolean absolute = source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        float factor = 1F;
        if (!absolute && level().getServer() != null) {
            double health = EventData.get(level().getServer()).get("jefe_vida");
            if (health > 1024) factor = (float) (1024 / health);
        }
        return super.hurt(source, amount * factor);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        Stats.krampus(this, EventData.get(level.getLevel().getServer()));
        setHealth(getMaxHealth());
        return result;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) EventManager.onKrampusDeath(sl);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }
}
