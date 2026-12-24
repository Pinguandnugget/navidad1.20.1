package com.navidad;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

public class GiftEntity extends Entity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(GiftEntity.class, EntityDataSerializers.INT);
    private static final float[][] SIZE = {{1.0F, 1.2F}, {0.75F, 1.0F}, {0.9F, 0.85F}, {0.6F, 0.6F},
            {0.95F, 0.75F}, {0.95F, 0.95F}, {1.0F, 1.2F}};

    public GiftEntity(EntityType<? extends GiftEntity> type, Level level) {
        super(type, level);
    }

    public int getVariant() {
        return Math.floorMod(entityData.get(VARIANT), SIZE.length);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, v);
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(VARIANT, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (VARIANT.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float[] s = SIZE[getVariant()];
        return EntityDimensions.fixed(s[0], s[1]);
    }

    @Override
    public void tick() {
        super.tick();
        if (!onGround()) {
            // caida lenta, como con paracaidas
            setDeltaMovement(0, Math.max(getDeltaMovement().y - 0.02, -0.25), 0);
            move(MoverType.SELF, getDeltaMovement());
        } else {
            setDeltaMovement(0, 0, 0);
        }
        if (level() instanceof ServerLevel sl) {
            if (!onGround() && tickCount % 3 == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight(), getZ(), 1, 0.2, 0.3, 0.2, 0.01);
            } else if (getVariant() == NavidadMod.GOLDEN && tickCount % 4 == 0) {
                sl.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.7, getZ(), 3, 0.6, 0.6, 0.6, 0.1);
            }
        }
    }

    private void open(ServerPlayer player) {
        if (isRemoved()) return;
        ServerLevel sl = player.serverLevel();
        int variant = getVariant();
        discard();
        EventManager.openGift(sl, player, position(), variant);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && !sp.isSpectator()) open(sp);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer sp && !sp.isSpectator()) open(sp);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setVariant(tag.getInt("Variant"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Variant", getVariant());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
