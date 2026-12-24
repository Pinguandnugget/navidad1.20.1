package com.navidad;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Duende bueno y mercader: se quedan donde los pones y no reciben danio. */
public class NpcEntity extends PathfinderMob implements Animated {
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

    private static final String COOLDOWN = "navidad_duende_espera";

    public NpcEntity(EntityType<? extends NpcEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && !sp.isSpectator()) {
            if (getType() == NavidadMod.MERCADER.get()) {
                level().broadcastEntityEvent(this, random.nextBoolean() ? GREET : OFFER);
                Shop.open(sp);
            } else {
                level().broadcastEntityEvent(this, WAVE);
                talk(sp);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void talk(ServerPlayer player) {
        long now = player.serverLevel().getServer().overworld().getGameTime();
        long ready = player.getPersistentData().getLong(COOLDOWN);
        if (now < ready) {
            say(player, "Vuelve en " + ((ready - now) / 1200 + 1) + " min, estoy envolviendo más regalos.");
            return;
        }
        // espera por jugador, le toque o no
        EventData cfg = EventData.get(player.serverLevel().getServer());
        player.getPersistentData().putLong(COOLDOWN, now + cfg.getInt("duende_espera") * 1200L);
        if (random.nextFloat() * 100 < cfg.get("duende_regalo")) {
            GiftEntity gift = NavidadMod.GIFT.get().create(level());
            if (gift == null) return;
            gift.setVariant(random.nextInt(6));
            gift.setPos((getX() + player.getX()) / 2, getY() + 2, (getZ() + player.getZ()) / 2);
            level().addFreshEntity(gift);
            playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.6F);
            say(player, "¡Feliz Navidad! Toma, este es para ti.");
        } else {
            playSound(SoundEvents.VILLAGER_NO, 1.0F, 1.6F);
            say(player, "Hoy no me queda nada para ti... prueba más tarde.");
        }
    }

    private void say(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal("§a[Duende] §f" + text));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
