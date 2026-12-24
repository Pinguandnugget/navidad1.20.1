package com.navidad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.state.BlockState;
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

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.List;

public class Krampus extends Monster {
    public static final int NONE = 0, CHARGE = 1, GRAB = 2, BITE = 3, DASH = 4, SUMMON = 5, CLAW = 6, STAFF = 7, INTRO = 8;

    /** Presentacion: cuando sale del suelo, cuando da el susto y cuando termina. */
    public static final int RISE_FROM = 62, RISE_TO = 136, SCARE_AT = 266, TITLE_AT = 305, INTRO_END = 390;
    private static final int INTRO_RANGE = 80;

    /** Ticks de las animaciones (20 por segundo). */
    public static final int CHARGE_FROM = 20, CHARGE_TO = 200, CHARGE_BOOM = 204, CHARGE_END = 230;
    private static final int GRAB_AT = 20, GRAB_END = 80, DASH_AT = 12, SUMMON_END = 100;

    /** Punta del baston mientras carga, respecto a los pies y mirando al norte. */
    public static final Vec3 STAFF_TIP = new Vec3(1.55, 4.2, -0.93);

    /** {tick, x, y, z} de la mano y la boca, sacados de las animaciones grab_eat y hold_mouth. */
    private static final double[][] GRAB_PATH = {{20, -0.25, 1.43, -2.06}, {24, -0.09, 1.29, -1.98},
            {32, 0.09, 1.3, -1.61}, {42, -0.04, 1.45, -1.1}, {50, 0, 1.16, -1.1}, {80, 0, 1.3, -1.27}};
    private static final double[][] BITE_PATH = {{0, 0.02, 1.31, -1.27}, {8, -0.12, 1.31, -1.3},
            {16, 0, 1.29, -1.26}, {24, 0.12, 1.4, -1.29}, {32, 0.02, 1.31, -1.27}};

    /** (numero de uso << 4) | accion: asi el cliente reinicia la animacion aunque se repita. */
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(Krampus.class, EntityDataSerializers.INT);

    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("KRAMPUS"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final Set<UUID> dashHits = new HashSet<>();
    private int actionStart;
    private int uses;
    private int timer;
    private int next;
    private ServerPlayer target;
    private ServerPlayer victim;
    private LivingEntity meleeTarget;
    private Vec3 dashDir = Vec3.ZERO;
    private float introYaw;
    private int dashTicks;
    private int held;

    public Krampus(EntityType<? extends Krampus> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setMaxUpStep(1.0F);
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
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ACTION, NONE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACTION.equals(key)) actionStart = tickCount;
    }

    public int action() {
        return entityData.get(DATA_ACTION) & 15;
    }

    /** Ticks que lleva la accion actual. */
    public int actionAge() {
        return tickCount - actionStart;
    }

    private void begin(int action) {
        entityData.set(DATA_ACTION, (++uses << 4) | action);
        actionStart = tickCount;
    }

    private boolean busy() {
        return action() != NONE;
    }

    // ---------- presentacion ----------
    /** Empieza la presentacion: no ataca ni recibe daño, y protege a quienes la estan viendo. */
    public void startIntro() {
        if (!(level() instanceof ServerLevel sl) || !isAlive()) return;
        release(false);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        List<ServerPlayer> watching = sl.getPlayers(p -> p.distanceToSqr(this) < INTRO_RANGE * INTRO_RANGE);
        ServerPlayer front = closest(watching);
        if (front != null) face(front.position()); // mira hacia la gente
        introYaw = getYRot();
        for (ServerPlayer p : watching) CineGuard.protect(p, (INTRO_END + 40) * 50L);
        timer = 0;
        begin(INTRO);
        Net.sendMusic(sl, false);
    }

    public void stopIntro() {
        if (action() != INTRO) return;
        begin(NONE);
        for (ServerPlayer p : ((ServerLevel) level()).players()) CineGuard.release(p);
    }

    private void lightning(ServerLevel sl, double x, double z) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt == null) return;
        bolt.moveTo(local(x, 0, z));
        bolt.setVisualOnly(true);
        sl.addFreshEntity(bolt);
    }

    private void intro(ServerLevel sl, int age) {
        setYRot(introYaw);
        yBodyRot = introYaw;
        yHeadRot = introYaw;
        if (age == RISE_FROM) lightning(sl, 5, 4);
        if (age == 98) lightning(sl, -6, 2);
        if (age == 128) lightning(sl, 0, 6);
        if (age == SCARE_AT + 2) lightning(sl, -4, 5);
        if (age == TITLE_AT) {
            lightning(sl, 5, 3);
            lightning(sl, -5, 3);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 30, 4, 0.3, 4, 0);
        }
        if (age >= RISE_FROM && age < RISE_TO) { // rompe el suelo al salir
            BlockState ground = sl.getBlockState(blockPosition().below());
            if (!ground.isAir()) {
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                        getX(), getY() + 0.1, getZ(), 25, 1.2, 0.1, 1.2, 0.15);
            }
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.1, getZ(), 6, 1.3, 0.1, 1.3, 0.01);
        }
        if (age >= RISE_FROM && age % 3 == 0 && (age < SCARE_AT - 20 || age > SCARE_AT + 30)) {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4 + age * 0.03;
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        getX() + Math.cos(a) * 2.8, getY() + 0.1, getZ() + Math.sin(a) * 2.8, 1, 0, 0.05, 0, 0.005);
            }
        }
        if (age >= INTRO_END) begin(NONE);
    }

    @Override
    public void tick() {
        super.tick();
        // en el cliente el cuerpo no gira solo estando quieto, y la camara cuenta con que mire bien
        if (level().isClientSide && action() == INTRO) {
            yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = getYRot();
        }
    }

    @Override
    public boolean isPushable() {
        return action() != INTRO && super.isPushable();
    }

    public boolean isHolding(Entity e) {
        return e == victim;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !busy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !busy() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return !busy() && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F) {
            @Override
            public boolean canUse() {
                return !busy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !busy() && super.canContinueToUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private boolean furious() {
        return getHealth() < getMaxHealth() / 2;
    }

    private List<ServerPlayer> playersWithin(double range) {
        return ((ServerLevel) level()).getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                && p.distanceToSqr(this) < range * range);
    }

    private ServerPlayer closest(List<ServerPlayer> players) {
        ServerPlayer best = null;
        for (ServerPlayer p : players) {
            if (best == null || p.distanceToSqr(this) < best.distanceToSqr(this)) best = p;
        }
        return best;
    }

    private void sound(SoundEvent sound, float pitch) {
        playSound(sound, 3.0F, pitch);
    }

    private Vec3 local(double x, double y, double z) {
        return position().add(new Vec3(x, y, z).yRot((float) Math.toRadians(180 - yBodyRot)));
    }

    private void face(Vec3 point) {
        float yaw = (float) Math.toDegrees(Math.atan2(point.z - getZ(), point.x - getX())) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    /** Devuelve false si esta ocupado o no hay a quien atacar. */
    public boolean useAbility(int ability) {
        if (busy() || !isAlive() || level().isClientSide) return false;
        List<ServerPlayer> near = playersWithin(48);
        if (near.isEmpty()) return false;
        ServerPlayer random1 = near.get(random.nextInt(near.size()));
        switch (ability) {
            case CHARGE -> {
                begin(CHARGE);
                face(random1.position());
                sound(SoundEvents.WARDEN_SONIC_CHARGE, 0.6F);
            }
            case GRAB -> {
                ServerPlayer p = closest(near);
                if (p.distanceToSqr(this) > 7 * 7 || p.isPassenger()) return false;
                target = p;
                begin(GRAB);
                face(p.position());
                sound(SoundEvents.RAVAGER_ROAR, 1.2F);
            }
            case DASH -> {
                target = random1;
                dashHits.clear();
                begin(DASH);
                face(target.position());
                sound(SoundEvents.RAVAGER_ROAR, 0.6F);
            }
            case SUMMON -> {
                begin(SUMMON);
                face(random1.position());
                sound(SoundEvents.EVOKER_PREPARE_SUMMON, 0.6F);
            }
            default -> {
                return false;
            }
        }
        getNavigation().stop();
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());
        if (!isAlive()) return;
        // la barra y la musica llegan a todos los que esten en el mundo, aunque esten lejos
        boolean titleDrop = action() == INTRO && actionAge() == TITLE_AT;
        if (tickCount % 20 == 0 || titleDrop) {
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) {
                if (!sl.players().contains(p)) bar.removePlayer(p);
            }
            sl.players().forEach(bar::addPlayer);
            Net.sendMusic(sl, action() != INTRO || actionAge() >= TITLE_AT);
        }
        if (action() == INTRO) {
            getNavigation().stop();
            intro(sl, actionAge());
            return;
        }
        if (tickCount % 4 == 0) {
            sl.sendParticles(furious() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SNOWFLAKE,
                    getX(), getY() + 1.8, getZ(), 4, 0.8, 1.4, 0.8, 0.02);
        }
        if (busy()) {
            getNavigation().stop();
            EventData cfg = EventData.get(sl.getServer());
            int age = actionAge();
            switch (action()) {
                case CHARGE -> charge(sl, cfg, age);
                case GRAB, BITE -> bite(sl, cfg, age);
                case DASH -> dash(sl, cfg, age);
                case SUMMON -> summon(sl, cfg, age);
                default -> melee(sl, age);
            }
            return;
        }
        int every = EventData.get(sl.getServer()).getInt("jefe_habilidad") * 20;
        if (furious()) every = every * 5 / 8;
        if (++timer < every) return;
        timer = 0;
        List<ServerPlayer> near = playersWithin(48);
        if (near.isEmpty()) return;
        ServerPlayer far = closest(near);
        if (far.distanceToSqr(this) > 30 * 30) { // todos lejos: se aparece junto a uno
            teleportTo(far.getX(), far.getY(), far.getZ());
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 60, 1, 1.5, 1, 0.05);
            sound(SoundEvents.ENDERMAN_TELEPORT, 0.5F);
            return;
        }
        int[] order = {DASH, SUMMON, CHARGE, GRAB};
        // si no hay nadie para morder, se lanza con el dash
        if (!useAbility(order[next++ % order.length])) useAbility(DASH);
    }

    // ---------- baston: atrae a los jugadores (el tiron y el rojo se hacen en el cliente) ----------
    private void charge(ServerLevel sl, EventData cfg, int age) {
        Vec3 tip = local(STAFF_TIP.x, STAFF_TIP.y, STAFF_TIP.z);
        if (age >= CHARGE_FROM && age < CHARGE_TO) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.05F, 0.05F), 2.0F),
                    tip.x, tip.y, tip.z, 8, 0.4, 0.4, 0.4, 0);
            sl.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 2, 0.1, 0.1, 0.1, 0.12);
            if (age % 20 == 0) sound(SoundEvents.WARDEN_HEARTBEAT, 0.8F);
        }
        if (age == CHARGE_BOOM) {
            sl.sendParticles(ParticleTypes.FLASH, tip.x, tip.y, tip.z, 4, 0.2, 0.2, 0.2, 0);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 40, 5, 0.5, 5, 0);
            sound(SoundEvents.WARDEN_SONIC_BOOM, 0.7F);
            float damage = (float) cfg.get("jefe_nova");
            for (ServerPlayer p : playersWithin(9)) {
                p.hurt(damageSources().indirectMagic(this, this), damage);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
                fling(p, away.x, 0.6, away.z);
            }
        }
        if (age >= CHARGE_END) begin(NONE);
    }

    private static void fling(ServerPlayer p, double x, double y, double z) {
        p.setDeltaMovement(x, y, z);
        p.hurtMarked = true;
    }

    /** Golpe mortal: gasta un totem (o mata a quien no lo tenga). Atraviesa armadura y escudo. */
    private void popTotem(ServerPlayer p) {
        p.invulnerableTime = 0;
        p.hurt(damageSources().indirectMagic(this, this), 100000.0F);
    }

    // ---------- mordida ----------
    private void bite(ServerLevel sl, EventData cfg, int age) {
        if (action() == GRAB && age < GRAB_AT) {
            if (target != null) face(target.position());
            return;
        }
        if (action() == GRAB && age == GRAB_AT) {
            held = 0;
            if (target == null || !target.isAlive() || target.isCreative() || target.isSpectator()
                    || target.level() != level() || target.distanceToSqr(this) > 8 * 8) {
                return; // se escapo: termina la animacion sin nadie
            }
            victim = target;
            if (!victim.startRiding(this, true)) victim = null;
            return;
        }
        if (victim != null) {
            if (!victim.isAlive() || victim.isCreative() || victim.isSpectator() || victim.getVehicle() != this) {
                release(false);
                begin(NONE);
                return;
            }
            held++;
            int total = cfg.getInt("jefe_mordida_seg") * 20;
            int interval = Math.max(10, (int) Math.round(cfg.get("jefe_mordida_cada") * 20));
            if (held % interval == 0) {
                Vec3 mouth = local(0, 1.4, -1.3);
                sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, mouth.x, mouth.y, mouth.z, 12, 0.3, 0.3, 0.3, 0.1);
                sound(SoundEvents.EVOKER_FANGS_ATTACK, 0.6F);
                sound(SoundEvents.GENERIC_EAT, 0.5F);
                popTotem(victim);
            }
            if (held >= total) {
                release(true);
                begin(NONE);
                return;
            }
        }
        if (action() == GRAB && age >= GRAB_END) begin(victim != null ? BITE : NONE);
        else if (action() == BITE && victim == null) begin(NONE);
    }

    /** Suelta a la victima; si lo pide, ademas la escupe hacia delante. */
    public void release(boolean spit) {
        ServerPlayer p = victim;
        victim = null;
        if (p == null || p.getVehicle() != this) return;
        p.stopRiding();
        Vec3 out = local(0, 0.3, -2.5);
        p.teleportTo(out.x, out.y, out.z);
        if (spit && p.isAlive()) {
            Vec3 dir = out.subtract(position()).multiply(1, 0, 1).normalize();
            fling(p, dir.x, 0.5, dir.z);
        }
    }

    private static Vec3 path(double[][] keys, double t) {
        int i = 0;
        while (i < keys.length - 2 && keys[i + 1][0] <= t) i++;
        double[] a = keys[i], b = keys[i + 1];
        double f = Math.max(0, Math.min(1, (t - a[0]) / (b[0] - a[0])));
        return new Vec3(a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f, a[3] + (b[3] - a[3]) * f);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        Vec3 at = action() == BITE ? path(BITE_PATH, actionAge() % 32) : path(GRAB_PATH, actionAge());
        // los pies van por debajo para que la cabeza quede entre los dientes
        Vec3 p = local(at.x, at.y - 1.2, at.z - 0.3);
        move.accept(passenger, p.x, p.y, p.z);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    // ---------- dash ----------
    private void dash(ServerLevel sl, EventData cfg, int age) {
        if (age < DASH_AT) {
            if (target != null && age < DASH_AT - 2) {
                face(target.position());
                dashDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                double distance = Math.sqrt(target.distanceToSqr(this));
                dashTicks = (int) Math.max(5, Math.min(12, Math.ceil((distance + 5) / 1.5)));
            }
            return;
        }
        face(position().add(dashDir));
        if (age < DASH_AT + dashTicks && !horizontalCollision) {
            setDeltaMovement(dashDir.x * 1.5, getDeltaMovement().y, dashDir.z * 1.5);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 14, 0.5, 0.7, 0.5, 0.02);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 3, 0.4, 0.1, 0.4, 0.01);
            AABB reach = getBoundingBox().expandTowards(dashDir.scale(1.5)).inflate(1.0, 0.5, 1.0);
            double strength = cfg.get("jefe_dash") / 10;
            for (ServerPlayer p : playersWithin(8)) {
                if (!p.getBoundingBox().intersects(reach) || !dashHits.add(p.getUUID())) continue;
                sl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 3, 0.3, 0.3, 0.3, 0);
                sound(SoundEvents.RAVAGER_ATTACK, 0.7F);
                popTotem(p);
                // en suelo plano sale volando unos 10 bloques (el primer tick frena contra el piso)
                if (p.isAlive()) fling(p, dashDir.x * 1.7 * strength, 0.6, dashDir.z * 1.7 * strength);
            }
        } else {
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        if (age >= 38) begin(NONE);
    }

    // ---------- invocacion ----------
    private void summon(ServerLevel sl, EventData cfg, int age) {
        if (age >= 16 && age <= 84 && age % 4 == 0) {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6 + age * 0.05;
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        getX() + Math.cos(a) * 3.5, getY() + 0.1, getZ() + Math.sin(a) * 3.5, 1, 0, 0.1, 0, 0.01);
            }
        }
        if (age >= 30 && age <= 80 && age % 10 == 0) { // salen de a uno o dos
            int cap = Math.min(cfg.getInt("jefe_duendes"), 3 + playersWithin(48).size());
            int alive = sl.getEntitiesOfClass(DuendeMalo.class, getBoundingBox().inflate(40), Entity::isAlive).size();
            for (int i = 0; i < 2 && alive + i < cap; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                BlockPos pos = BlockPos.containing(getX() + Math.cos(a) * 3.5, getY() + 0.1, getZ() + Math.sin(a) * 3.5);
                if (!sl.getBlockState(pos).getCollisionShape(sl, pos).isEmpty()) pos = blockPosition();
                NavidadMod.DUENDE_MALO.get().spawn(sl, pos, MobSpawnType.EVENT);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        15, 0.2, 0.4, 0.2, 0.02);
            }
        }
        if (age >= SUMMON_END) begin(NONE);
    }

    // ---------- golpes basicos ----------
    @Override
    public boolean doHurtTarget(Entity entity) {
        if (busy() || !(entity instanceof LivingEntity living)) return false;
        meleeTarget = living;
        begin(random.nextBoolean() ? CLAW : STAFF);
        return true;
    }

    /** El daño cae cuando el golpe llega en la animacion, no al empezar. */
    private void melee(ServerLevel sl, int age) {
        boolean staff = action() == STAFF;
        if (age < 8 && meleeTarget != null) face(meleeTarget.position());
        if (age == (staff ? 17 : 11) && meleeTarget != null) {
            if (meleeTarget.isAlive() && distanceTo(meleeTarget) < 5.0F) super.doHurtTarget(meleeTarget);
            if (staff) { // el bastonazo tambien alcanza a los de al lado
                Vec3 hit = local(0, 0, -3);
                sl.sendParticles(ParticleTypes.EXPLOSION, hit.x, hit.y + 0.3, hit.z, 6, 1, 0.1, 1, 0);
                sound(SoundEvents.ANVIL_LAND, 0.5F);
                for (ServerPlayer p : playersWithin(6)) {
                    if (p != meleeTarget && p.position().distanceToSqr(hit) < 6) super.doHurtTarget(p);
                }
            }
        }
        if (age >= (staff ? 32 : 20)) begin(NONE);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // /kill y el vacio no se reducen
        boolean absolute = source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!absolute && action() == INTRO) return false;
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
        release(false);
        begin(NONE);
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            Net.sendMusic(sl, false);
            EventManager.onKrampusDeath(sl);
        }
    }

    /** Da tiempo a la animacion de muerte antes de desaparecer. */
    @Override
    protected void tickDeath() {
        if (++deathTime >= 60 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 2.0, 4.0);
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
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }
}
