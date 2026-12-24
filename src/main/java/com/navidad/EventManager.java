package com.navidad;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class EventManager {
    private static final String TOP = "navtop";
    public static final int SHOW_LENGTH = 4800; // 4 minutos

    private static final ServerBossEvent NEXT_WAVE = new ServerBossEvent(Component.literal("Lluvia de regalos"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);

    private static final String[] INTRO = {
            "Es Nochebuena...", "y los regalos caen del cielo",
            "Ábrelos todos", "pero cuidado: algunos muerden",
            "Solo existen dos tickets", "uno N y uno Z",
            "Algo observa desde la nieve...", "sobrevivan hasta la medianoche"};

    private static final List<EntityType<?>> MOBS = List.of(
            EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER, EntityType.SKELETON,
            EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.CAVE_SPIDER,
            EntityType.ENDERMAN, EntityType.WITCH, EntityType.SLIME, EntityType.MAGMA_CUBE, EntityType.BLAZE,
            EntityType.GHAST, EntityType.PHANTOM, EntityType.SILVERFISH, EntityType.ENDERMITE, EntityType.GUARDIAN,
            EntityType.SHULKER, EntityType.HOGLIN, EntityType.ZOGLIN, EntityType.PIGLIN_BRUTE, EntityType.PILLAGER,
            EntityType.VINDICATOR, EntityType.EVOKER, EntityType.VEX, EntityType.RAVAGER);

    // ---------- control ----------
    public static void start(ServerLevel level, BlockPos center) {
        EventData d = EventData.get(level.getServer());
        clearGifts(level);
        d.center = center;
        d.phase = EventData.RUNNING;
        d.elapsed = 0;
        d.wave = 0;
        RandomSource r = level.random;
        // momentos al azar en que cada ticket entra en juego
        d.timeN = minutes(d.getInt("duracion") * (0.20 + 0.25 * r.nextDouble()));
        d.timeZ = minutes(d.getInt("duracion") * (0.55 + 0.25 * r.nextDouble()));
        d.setDirty();
        forceChunks(level, center, true);
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
        Scoreboard sb = level.getScoreboard();
        Objective old = sb.getObjective(TOP);
        if (old != null) sb.removeObjective(old);
        Objective o = sb.addObjective(TOP, ObjectiveCriteria.DUMMY,
                Component.literal("Regalos abiertos").withStyle(ChatFormatting.GOLD), ObjectiveCriteria.RenderType.INTEGER);
        sb.setDisplayObjective(1, o);
    }

    public static void stop(ServerLevel level) {
        EventData d = EventData.get(level.getServer());
        d.phase = EventData.IDLE;
        d.setDirty();
        NEXT_WAVE.removeAllPlayers();
        clearGifts(level);
        level.getEntities(NavidadMod.KRAMPUS.get(), e -> true).forEach(Entity::discard);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, level.getServer());
        forceChunks(level, d.center, false);
        Net.sendShow(level, d.center, -1);
    }

    private static int minutes(double m) {
        return (int) (m * 1200);
    }

    private static void forceChunks(ServerLevel level, BlockPos c, boolean on) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) level.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, on);
        }
    }

    public static void clearGifts(ServerLevel level) {
        List<Entity> gifts = new ArrayList<>(level.getEntities(NavidadMod.GIFT.get(),
                e -> !e.getTags().contains(GiftHouses.TAG)));
        gifts.forEach(Entity::discard);
    }

    // ---------- ciclo ----------
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        EventData d = EventData.get(server);
        if (d.phase == EventData.IDLE) return;
        ServerLevel level = server.overworld();
        if (d.phase == EventData.RUNNING) running(level, d);
        else if (d.phase == EventData.SHOW) show(level, d);
    }

    private static void running(ServerLevel level, EventData d) {
        int t = ++d.elapsed;
        d.setDirty();
        if (t <= 1200 && (t - 20) % 280 == 0) {
            int i = (t - 20) / 280 * 2;
            if (i + 1 < INTRO.length) title(level, INTRO[i], INTRO[i + 1], ChatFormatting.AQUA);
        }
        int interval = minutes(d.getInt("intervalo"));
        int since = (t - 1200) % interval;
        if (t >= 1200 && since == 0) wave(level, d);
        int end = minutes(d.getInt("duracion") - 10);
        if (t == end - 6000) title(level, "5 minutos", "Prepárense: algo se acerca", ChatFormatting.RED);
        if (t == end - 1200) title(level, "1 minuto", "Vayan al centro", ChatFormatting.DARK_RED);
        if (t >= end) {
            startBoss(level);
            return;
        }
        if (t % 20 == 0) {
            int left = t < 1200 ? 1200 - t : interval - since;
            NEXT_WAVE.setName(Component.literal(String.format("Próxima lluvia de regalos %d:%02d", left / 1200, left / 20 % 60)));
            NEXT_WAVE.setProgress(Math.min(1F, (float) left / interval));
            level.players().forEach(NEXT_WAVE::addPlayer);
        }
    }

    public static void wave(ServerLevel level, EventData d) {
        d.wave++;
        d.setDirty();
        if (level.getEntities(NavidadMod.GIFT.get(), e -> !e.getTags().contains(GiftHouses.TAG)).size()
                >= d.getInt("max_regalos")) return;
        RandomSource r = level.random;
        for (int i = 0; i < d.getInt("regalos"); i++) spawnGift(level, d, r.nextInt(6));
        boolean golden = d.getInt("dorado_cada") > 0 && d.wave % d.getInt("dorado_cada") == 0;
        if (golden) spawnGift(level, d, NavidadMod.GOLDEN);
        title(level, golden ? "¡REGALO DORADO!" : "¡Lluvia de regalos!",
                golden ? "Búscalo antes que los demás" : "", ChatFormatting.GOLD);
        sound(level, SoundEvents.NOTE_BLOCK_BELL.value(), 1.5F);
    }

    private static void spawnGift(ServerLevel level, EventData d, int variant) {
        RandomSource r = level.random;
        double a = r.nextDouble() * Math.PI * 2;
        double dist = Math.sqrt(r.nextDouble()) * d.getInt("radio");
        int x = d.center.getX() + (int) Math.round(Math.cos(a) * dist);
        int z = d.center.getZ() + (int) Math.round(Math.sin(a) * dist);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        GiftEntity g = NavidadMod.GIFT.get().create(level);
        if (g == null) return;
        g.setVariant(variant);
        g.setPos(x + 0.5, y + 18 + r.nextInt(14), z + 0.5);
        level.addFreshEntity(g);
    }

    // ---------- premios ----------
    public static void openGift(ServerLevel level, ServerPlayer player, Vec3 pos, int variant) {
        EventData d = EventData.get(level.getServer());
        level.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y + 0.6, pos.z, 40, 0.3, 0.3, 0.3, 0.12);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y + 0.6, pos.z, 30, 0.2, 0.2, 0.2, 0.4);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 1F, 1.4F);

        Scoreboard sb = level.getScoreboard();
        Objective o = sb.getObjective(TOP);
        if (o != null) sb.getOrCreatePlayerScore(player.getScoreboardName(), o).add(1);

        // extras independientes del premio normal: 50% copos (1 a 3) y 1% estrella
        boolean cursed = player.hasEffect(NavidadMod.MALDICION.get());
        if (!cursed && level.random.nextFloat() * 100 < d.get("copo_prob")) {
            int min = d.getInt("copo_min"), max = Math.max(min, d.getInt("copo_max"));
            drop(level, pos, NavidadMod.COPO.get(), min + level.random.nextInt(max - min + 1));
        }
        if (!cursed && level.random.nextFloat() * 100 < d.get("estrella_prob")) {
            drop(level, pos, NavidadMod.ESTRELLA.get(), 1);
            broadcast(level, "★ " + player.getScoreboardName() + " encontró una ESTRELLA NAVIDEÑA", ChatFormatting.YELLOW);
        }

        if (variant == NavidadMod.GOLDEN) {
            drop(level, pos, Items.DIAMOND, d.getInt("oro_diamantes"));
            drop(level, pos, Items.NETHERITE_SCRAP, d.getInt("oro_netherite"));
            drop(level, pos, Items.ENCHANTED_GOLDEN_APPLE, d.getInt("oro_manzanas"));
            broadcast(level, "★ " + player.getScoreboardName() + " abrió un REGALO DORADO", ChatFormatting.GOLD);
            return;
        }
        if (tryTicket(level, d, player)) return;

        // con la maldicion, la mitad de las veces el regalo trae algo malo
        if (player.hasEffect(NavidadMod.MALDICION.get()) && level.random.nextFloat() * 100 < d.get("maldicion_mala")) {
            badGift(level, d, player, pos);
            return;
        }

        roll(level, d, pos);
    }

    /** Elige un premio de la tabla segun su peso; el resto del peso es un mob. */
    private static void roll(ServerLevel level, EventData d, Vec3 pos) {
        double total = d.get("peso_mobs");
        for (DropEntry e : d.drops) total += e.weight();
        if (total <= 0) return;
        double pick = level.random.nextDouble() * total;
        for (DropEntry e : d.drops) {
            pick -= e.weight();
            if (pick < 0) {
                int left = e.min() + level.random.nextInt(e.max() - e.min() + 1);
                while (left > 0) {
                    ItemStack stack = e.stack().copy();
                    stack.setCount(Math.min(left, stack.getMaxStackSize()));
                    left -= stack.getCount();
                    level.addFreshEntity(new ItemEntity(level, pos.x, pos.y + 0.5, pos.z, stack));
                }
                return;
            }
        }
        spawnMob(level, d, BlockPos.containing(pos));
    }

    private static void badGift(ServerLevel level, EventData d, ServerPlayer player, Vec3 pos) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.6, pos.z, 40, 0.4, 0.4, 0.4, 0.05);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1F, 0.8F);
        int r = level.random.nextInt(5);
        if (r == 0) player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200));
        else if (r == 1) player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        else if (r == 2) NavidadMod.DUENDE_MALO.get().spawn(level, BlockPos.containing(pos), MobSpawnType.EVENT);
        else spawnMob(level, d, BlockPos.containing(pos));
    }

    private static boolean tryTicket(ServerLevel level, EventData d, ServerPlayer player) {
        if (d.phase != EventData.RUNNING || player.getTags().contains("nav_con_ticket")) return false;
        boolean n = !d.givenN && d.elapsed >= d.timeN;
        boolean z = !d.givenZ && d.elapsed >= d.timeZ;
        if ((!n && !z) || level.random.nextFloat() * 100 >= d.get("ticket_prob")) return false;
        if (n) d.givenN = true;
        else d.givenZ = true;
        d.setDirty();
        player.addTag("nav_con_ticket");
        give(player, (n ? NavidadMod.TICKET_N : NavidadMod.TICKET_Z).get(), 1);
        broadcast(level, "★ " + player.getScoreboardName() + " encontró el TICKET " + (n ? "N" : "Z"),
                n ? ChatFormatting.RED : ChatFormatting.BLUE);
        sound(level, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1F);
        return true;
    }

    private static void spawnMob(ServerLevel level, EventData d, BlockPos pos) {
        RandomSource r = level.random;
        EntityType<?> type = MOBS.get(r.nextInt(MOBS.size()));
        if (d.getInt("jefes_regalo") > 0) {
            int rare = r.nextInt(50);
            if (rare == 0) type = EntityType.WITHER;
            else if (rare == 1) type = EntityType.WARDEN;
            else if (rare == 2) type = EntityType.ELDER_GUARDIAN;
        }
        // los duendes malos reemplazan a los zombies y salen mas seguido
        if (type == EntityType.ZOMBIE || r.nextFloat() * 100 < d.get("mob_elfo")) type = NavidadMod.DUENDE_MALO.get();
        Entity e = type.spawn(level, pos, MobSpawnType.EVENT);
        if (e instanceof LivingEntity living && !(e instanceof DuendeMalo)) Stats.giftMob(living, d);
        if (e instanceof PiglinBrute brute) brute.setImmuneToZombification(true);
        if (e instanceof Hoglin hoglin) hoglin.setImmuneToZombification(true);
    }

    private static void drop(ServerLevel level, Vec3 p, Item item, int count) {
        if (count <= 0) return;
        level.addFreshEntity(new ItemEntity(level, p.x, p.y + 0.5, p.z, new ItemStack(item, count)));
    }

    private static void give(ServerPlayer p, Item item, int count) {
        ItemStack s = new ItemStack(item, count);
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** Guarda lo aceptado en el menu y actualiza lo que ya esta en el mundo. */
    public static void applyConfig(ServerPlayer admin, CompoundTag config) {
        MinecraftServer server = admin.server;
        EventData d = EventData.get(server);
        d.applyConfig(config);
        for (ServerLevel level : server.getAllLevels()) {
            level.getEntities(NavidadMod.KRAMPUS.get(), e -> true).forEach(k -> Stats.krampus(k, d));
            level.getEntities(NavidadMod.DUENDE_MALO.get(), e -> true).forEach(e -> Stats.elf(e, d));
        }
        Shop.refresh();
        admin.sendSystemMessage(Component.literal("Cambios aplicados").withStyle(ChatFormatting.GREEN));
    }

    // ---------- final ----------
    public static void startBoss(ServerLevel level) {
        EventData d = EventData.get(level.getServer());
        d.phase = EventData.BOSS;
        d.setDirty();
        NEXT_WAVE.removeAllPlayers();
        clearGifts(level);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(18000);
        BlockPos c = d.center;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
        Krampus k = NavidadMod.KRAMPUS.get().spawn(level, new BlockPos(c.getX(), y, c.getZ()), MobSpawnType.EVENT);
        if (k == null) return;
        k.startIntro();
        // a los que estan demasiado lejos para ver la presentacion se les avisa
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(k) < 80 * 80) continue;
            p.connection.send(new ClientboundSetTitleTextPacket(
                    Component.literal("\uE000").withStyle(
                    s -> s.withFont(new ResourceLocation(NavidadMod.ID, "titulo")))));
            p.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.MASTER, 1F, 0.8F);
        }
    }

    public static void onKrampusDeath(ServerLevel level) {
        EventData d = EventData.get(level.getServer());
        if (d.phase == EventData.BOSS) startShow(level);
    }

    public static void startShow(ServerLevel level) {
        EventData d = EventData.get(level.getServer());
        d.phase = EventData.SHOW;
        d.showTicks = 0;
        d.setDirty();
        NEXT_WAVE.removeAllPlayers();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(18000);
        title(level, "¡Navidad salvada!", "Miren al cielo", ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            give(p, NavidadMod.ESTRELLA.get(), 1);
            give(p, NavidadMod.COPO.get(), 1);
        }
    }

    private static void show(ServerLevel level, EventData d) {
        int t = ++d.showTicks;
        d.setDirty();
        if (t % 20 == 1) Net.sendShow(level, d.center, t);
        RandomSource r = level.random;
        BlockPos c = d.center;
        double y = c.getY() + 12;
        if (t > 200 && t < 1400 && t % 10 == 0) { // espiral
            double a = t * 0.07;
            rocket(level, c.getX() + Math.cos(a) * 20, y, c.getZ() + Math.sin(a) * 20, r.nextInt(5));
        }
        if (t >= 1400 && t < 2600 && t % 40 == 0) { // anillos
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI / 5;
                rocket(level, c.getX() + Math.cos(a) * 24, y, c.getZ() + Math.sin(a) * 24, (t / 40) % 5);
            }
        }
        if (t >= 2600 && t < 3800 && t % 7 == 0) {
            rocket(level, c.getX() + r.nextInt(61) - 30, y + r.nextInt(8), c.getZ() + r.nextInt(61) - 30, r.nextInt(5));
        }
        if (t >= 3800 && t < 4200 && t % 20 == 0) { // gran final
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8 + t * 0.01;
                double rad = 10 + (i % 2) * 14;
                rocket(level, c.getX() + Math.cos(a) * rad, y + (i % 2) * 6, c.getZ() + Math.sin(a) * rad, 1 + r.nextInt(4));
            }
        }
        if (t == 4200) {
            title(level, "¡Feliz Navidad!", "Gracias por jugar", ChatFormatting.RED);
            sound(level, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1F);
            ranking(level);
        }
        if (t >= SHOW_LENGTH) stop(level);
    }

    private static final int[][] PALETTE = {{0xFF2020, 0xFFD84D}, {0x20FF60, 0xFFFFFF}, {0xFFD84D, 0xFFFFFF},
            {0x40A0FF, 0xFFFFFF}, {0xD040FF, 0x40FFFF}};

    private static void rocket(ServerLevel level, double x, double y, double z, int style) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag fw = stack.getOrCreateTagElement("Fireworks");
        fw.putByte("Flight", (byte) 1);
        ListTag list = new ListTag();
        CompoundTag ex = new CompoundTag();
        int[] colors = PALETTE[level.random.nextInt(PALETTE.length)];
        ex.putByte("Type", (byte) style);
        ex.putIntArray("Colors", new int[]{colors[0]});
        ex.putIntArray("FadeColors", new int[]{colors[1]});
        ex.putBoolean("Trail", true);
        ex.putBoolean("Flicker", true);
        list.add(ex);
        fw.put("Explosions", list);
        level.addFreshEntity(new FireworkRocketEntity(level, x, y, z, stack));
    }

    private static void ranking(ServerLevel level) {
        Scoreboard sb = level.getScoreboard();
        Objective o = sb.getObjective(TOP);
        if (o == null) return;
        List<Score> scores = new ArrayList<>(sb.getPlayerScores(o));
        scores.sort(Comparator.comparingInt(Score::getScore).reversed());
        int[] prize = {16, 8, 4};
        broadcast(level, "=== Top de regalos ===", ChatFormatting.GOLD);
        for (int i = 0; i < Math.min(3, scores.size()); i++) {
            Score s = scores.get(i);
            broadcast(level, (i + 1) + ". " + s.getOwner() + " - " + s.getScore(), ChatFormatting.YELLOW);
            ServerPlayer p = level.getServer().getPlayerList().getPlayerByName(s.getOwner());
            if (p != null) give(p, Items.DIAMOND, prize[i]);
        }
    }

    // ---------- mensajes ----------
    private static void title(ServerLevel level, String main, String sub, ChatFormatting color) {
        for (ServerPlayer p : level.players()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(main).withStyle(color, ChatFormatting.BOLD)));
        }
    }

    private static void broadcast(ServerLevel level, String text, ChatFormatting color) {
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(text).withStyle(color), false);
    }

    private static void sound(ServerLevel level, SoundEvent s, float pitch) {
        for (ServerPlayer p : level.players()) p.playNotifySound(s, SoundSource.MASTER, 1F, pitch);
    }
}
