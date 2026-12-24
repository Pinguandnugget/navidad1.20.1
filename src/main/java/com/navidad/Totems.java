package com.navidad;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** Totems navideños: registro y lo que pasa cuando un jugador popea uno. */
public class Totems {
    private static final String SHIELDS = "nav_totems_escudo";
    private static final String SHIELD_OWNER = "nav_totems_de";
    private static final int SHIELD_AMOUNT = 3;
    private static final double SHIELD_RANGE = 16;
    private static final double REPEL_RANGE = 12;

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, NavidadMod.ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, NavidadMod.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NavidadMod.ID);

    public static final Map<TotemItem.Kind, RegistryObject<Item>> TOTEMS = new EnumMap<>(TotemItem.Kind.class);
    static {
        for (TotemItem.Kind k : TotemItem.Kind.values()) TOTEMS.put(k, ITEMS.register(k.id, () -> new TotemItem(k)));
    }

    public static final RegistryObject<MobEffect> PROTECCION = effect("proteccion_mercader", 0x2C8CA0);
    public static final RegistryObject<MobEffect> AMIGO_DUENDE = effect("amigo_duende", 0x70367A);

    static {
        TABS.register("totems", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.navidad.totems"))
                .icon(() -> new ItemStack(TOTEMS.get(TotemItem.Kind.ELFO_AYUDANTE).get()))
                .displayItems((params, out) -> TOTEMS.values().forEach(t -> out.accept(t.get())))
                .build());
    }

    private static RegistryObject<MobEffect> effect(String name, int color) {
        return EFFECTS.register(name, () -> new MobEffect(MobEffectCategory.BENEFICIAL, color) {
        });
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        EFFECTS.register(bus);
        TABS.register(bus);
    }

    // ---------- muerte ----------
    /** Antes de que el golpe mortal baje la vida: primero los escudos, despues los totems propios. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getAmount() < p.getHealth() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        int shields = shields(p);
        if (shields > 0) {
            persisted(p).putInt(SHIELDS, shields - 1);
            e.setCanceled(true);
            revive(p);
            animate(p, new ItemStack(TOTEMS.get(TotemItem.Kind.SANTA_EN_RENO).get()));
            sync(p, false);
            return;
        }
        // un totem vanilla en la mano lo resuelve el juego
        if (p.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;

        ItemStack totem = find(p);
        if (totem.isEmpty()) return;
        TotemItem.Kind kind = ((TotemItem) totem.getItem()).kind;
        ItemStack shown = totem.copy();
        p.awardStat(Stats.ITEM_USED.get(totem.getItem()));
        CriteriaTriggers.USED_TOTEM.trigger(p, shown);
        totem.shrink(1);
        e.setCanceled(true);
        revive(p);
        animate(p, shown);
        power(p, kind);
    }

    private static ItemStack find(ServerPlayer p) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (s.getItem() instanceof TotemItem) return s;
        }
        for (ItemStack s : p.getInventory().items) {
            if (s.getItem() instanceof TotemItem t && t.kind.fromInventory) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Los mismos efectos que el totem de la inmortalidad. */
    private static void revive(ServerPlayer p) {
        p.setHealth(1.0F);
        p.removeAllEffects();
        add(p, MobEffects.REGENERATION, 900, 1);
        add(p, MobEffects.ABSORPTION, 100, 1);
        add(p, MobEffects.FIRE_RESISTANCE, 800, 0);
    }

    private static void animate(ServerPlayer p, ItemStack totem) {
        Net.sendTotemPop(p, totem);
    }

    private static void add(ServerPlayer p, MobEffect effect, int ticks, int level) {
        p.addEffect(new MobEffectInstance(effect, ticks, level));
    }

    private static void power(ServerPlayer p, TotemItem.Kind kind) {
        switch (kind) {
            case ELFO_KRAMPUS -> {
                add(p, MobEffects.REGENERATION, 600, 2);
                add(p, AMIGO_DUENDE.get(), 1200, 0);
                p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40),
                        m -> isElf(m) && m.getTarget() == p).forEach(m -> m.setTarget(null));
            }
            case ELFO_MERCADO -> add(p, PROTECCION.get(), 100, 0);
            case SANTA_SACO -> {
                add(p, MobEffects.REGENERATION, 600, 2);
                repel(p);
            }
            case RODOLFO -> {
                add(p, MobEffects.DAMAGE_BOOST, 1200, 0);
                add(p, MobEffects.MOVEMENT_SPEED, 1200, 1);
                add(p, MobEffects.FIRE_RESISTANCE, 1200, 0);
            }
            case RENO_ESCARCHA -> randomTeleport(p);
            case SANTA_EN_RENO -> protectNearby(p);
            default -> {
            }
        }
    }

    private static void repel(ServerPlayer p) {
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(REPEL_RANGE),
                m -> m instanceof Enemy)) {
            Vec3 away = new Vec3(m.getX() - p.getX(), 0, m.getZ() - p.getZ());
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            away = away.normalize().scale(2.2);
            m.setTarget(null);
            m.setDeltaMovement(away.x, 0.6, away.z);
            m.hurtMarked = true;
        }
    }

    private static void randomTeleport(ServerPlayer p) {
        p.stopRiding();
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (int i = 0; i < 32; i++) {
            double angle = p.getRandom().nextDouble() * Math.PI * 2;
            double dist = 3 + p.getRandom().nextDouble() * 7;
            // randomTeleport solo acepta lugares con suelo, sin bloques ni liquidos
            if (p.randomTeleport(x + Math.cos(angle) * dist, y + p.getRandom().nextInt(9) - 4,
                    z + Math.sin(angle) * dist, true)) {
                p.fallDistance = 0;
                return;
            }
        }
    }

    private static void protectNearby(ServerPlayer source) {
        for (ServerPlayer other : source.serverLevel().players()) {
            if (other.isSpectator()
                    || other.distanceToSqr(source) > SHIELD_RANGE * SHIELD_RANGE) continue;
            persisted(other).putInt(SHIELDS, SHIELD_AMOUNT);
            persisted(other).putString(SHIELD_OWNER, source.getScoreboardName());
            sync(other, true);
            other.sendSystemMessage(other == source
                    ? Component.translatable("totem.navidad.aviso_propio")
                    : Component.translatable("totem.navidad.aviso", source.getScoreboardName()));
        }
    }

    // ---------- efectos ----------
    private static boolean isElf(Entity e) {
        return e != null && e.getTags().contains("nav_duende");
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (p.hasEffect(PROTECCION.get())
                || (p.hasEffect(AMIGO_DUENDE.get()) && isElf(e.getSource().getEntity()))) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) {
        if (isElf(e.getEntity()) && e.getNewTarget() != null && e.getNewTarget().hasEffect(AMIGO_DUENDE.get())) {
            e.setCanceled(true);
        }
    }

    // ---------- escudos ----------
    private static CompoundTag persisted(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static int shields(ServerPlayer p) {
        return persisted(p).getInt(SHIELDS);
    }

    private static void sync(ServerPlayer p, boolean fresh) {
        Net.sendShields(p, shields(p), persisted(p).getString(SHIELD_OWNER), fresh);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p, false);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sync(p, false);
    }
}
