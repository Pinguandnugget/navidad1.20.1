package com.navidad.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.navidad.Krampus;
import com.navidad.NavidadMod;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Presentacion de Krampus dentro del mundo: mueve la camara alrededor de el mientras sale del suelo,
 * corta a negro y da el susto. Los tiempos van en ticks (20 por segundo) y salen de la edad de la accion.
 */
@Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
public class KrampusCine {
    /**
     * {desde, hasta, camara inicial xyz, camara final xyz, mira inicial xyz, mira final xyz, fov inicial, fov final}.
     * Las posiciones son respecto a los pies de Krampus; su frente es -Z.
     */
    private static final float[][] SHOTS = {
            {0, 60, 0, 0.5F, -9.5F, 0, 0.7F, -7.5F, 0, 1.9F, 0, 0, 2.0F, 0, 60, 55},
            {60, 140, 5.0F, 0.5F, -4.5F, -4.0F, 0.8F, -5.5F, 0, 1.4F, 0, 0, 2.1F, 0, 70, 65},
            {140, 200, 2.0F, 0.4F, -3.8F, 0.8F, 2.8F, -4.2F, 0, 0.6F, 0, 0, 2.6F, -0.8F, 55, 55},
            {200, 250, 0.7F, 2.1F, -4.6F, 0, 2.0F, -3.0F, 0, 2.2F, -1.2F, 0, 2.1F, -1.3F, 45, 36},
            {250, 292, 0, 1.85F, -2.5F, 0, 1.95F, -2.15F, 0, 2.1F, -1.3F, 0, 2.05F, -1.3F, 72, 66},
            {292, 390, 0, 0.9F, -4.8F, 0, 0.6F, -7.0F, 0, 1.6F, 0, 0, 1.6F, 0, 72, 62}};

    private static final ResourceLocation LOGO =
            new ResourceLocation(NavidadMod.ID, "textures/gui/titulo_krampus.png");
    private static final int RANGE = 80;
    private static Krampus boss;
    private static ArmorStand camera;
    private static CameraType oldView;
    private static int last;
    private static int waiting;
    private static float fadeIn;

    static boolean active() {
        return boss != null;
    }

    private static float time(float partial) {
        return boss.actionAge() + partial;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        LocalPlayer p = mc.player;
        if (fadeIn > 0) fadeIn -= 0.08F;
        if (boss == null) {
            if (mc.level == null || p == null || !p.isAlive()) return;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof Krampus k && k.isAlive() && k.action() == Krampus.INTRO
                        && k.actionAge() < Krampus.INTRO_END - 40 && k.distanceToSqr(p) < RANGE * RANGE) {
                    boss = k;
                    last = -1;
                    waiting = 0;
                    break;
                }
            }
            if (boss == null) return;
        }
        if (mc.level == null || p == null || !p.isAlive() || boss.level() != mc.level || boss.isRemoved()
                || !boss.isAlive() || boss.action() != Krampus.INTRO || boss.actionAge() >= Krampus.INTRO_END) {
            stop();
            return;
        }
        // si estaba saltando, espera a que toque el suelo: asi el servidor no lo toma por volar
        if (camera == null && (p.onGround() || p.isPassenger() || p.getAbilities().flying || ++waiting > 20)) {
            oldView = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            camera = new ArmorStand(mc.level, p.getX(), p.getY(), p.getZ());
            move(0);
            mc.setCameraEntity(camera);
        }
        mc.getMusicManager().stopPlaying();
        sounds(boss.actionAge());
    }

    private static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (camera != null) {
            if (mc.player != null) mc.setCameraEntity(mc.player);
            mc.options.setCameraType(oldView);
            fadeIn = 1F;
        }
        camera = null;
        boss = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        stop();
        fadeIn = 0;
    }

    // ---------- camara ----------
    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.START && camera != null) move(e.renderTickTime);
    }

    private static Vec3 local(float[] s, int from, float k) {
        return new Vec3(Mth.lerp(k, s[from], s[from + 3]), Mth.lerp(k, s[from + 1], s[from + 4]),
                Mth.lerp(k, s[from + 2], s[from + 5]))
                .yRot((float) Math.toRadians(180 - boss.getYRot())).add(boss.position());
    }

    private static float[] shot(float t) {
        for (float[] s : SHOTS) if (t < s[1]) return s;
        return SHOTS[SHOTS.length - 1];
    }

    private static float progress(float[] s, float t) {
        float k = Mth.clamp((t - s[0]) / (s[1] - s[0]), 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static void move(float partial) {
        float t = time(partial);
        float[] s = shot(t);
        float k = progress(s, t);
        Vec3 pos = local(s, 2, k);
        Vec3 look = local(s, 8, k);
        // si hay una pared en medio, la camara se acerca en vez de meterse dentro
        HitResult hit = boss.level().clip(new ClipContext(look, pos, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, boss));
        if (hit.getType() != HitResult.Type.MISS) {
            pos = hit.getLocation().add(look.subtract(pos).normalize().scale(0.25));
        }
        Vec3 to = look.subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        double y = pos.y - camera.getEyeHeight();
        camera.setPos(pos.x, y, pos.z);
        camera.xo = camera.xOld = pos.x;
        camera.yo = camera.yOld = y;
        camera.zo = camera.zOld = pos.z;
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yRotO = yaw;
        camera.xRotO = pitch;
        camera.yHeadRot = camera.yHeadRotO = yaw;
    }

    /** Fuerza del temblor en este momento. */
    private static float shake(float t) {
        float s = 0;
        if (t >= Krampus.RISE_FROM && t < Krampus.RISE_TO) s = 0.7F;
        if (t >= 266) s = Math.max(s, 5F * (1 - Mth.clamp((t - 266) / 30F, 0, 1)));
        if (t >= 305) s = Math.max(s, 3F * (1 - Mth.clamp((t - 305) / 40F, 0, 1)));
        return s;
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (camera == null) return;
        float t = time((float) e.getPartialTick());
        float s = shake(t);
        e.setRoll(Mth.sin(t * 2.9F) * s * 1.5F + (t >= 140 && t < 200 ? -4 : 0));
        e.setPitch(e.getPitch() + Mth.sin(t * 4.1F) * s);
        e.setYaw(e.getYaw() + Mth.cos(t * 3.3F) * s);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (camera == null) return;
        float t = time((float) e.getPartialTick());
        float[] s = shot(t);
        e.setFOV(Mth.lerp(progress(s, t), s[14], s[15]));
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor e) {
        if (camera == null) return;
        boolean red = time((float) e.getPartialTick()) >= 266;
        e.setRed(red ? 0.16F : 0.01F);
        e.setGreen(0.0F);
        e.setBlue(red ? 0.0F : 0.02F);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog e) {
        if (camera == null) return;
        e.setNearPlaneDistance(5F);
        e.setFarPlaneDistance(30F);
        e.setCanceled(true);
    }

    // ---------- sonidos ----------
    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private static void sounds(int now) {
        while (last < now) {
            int t = ++last;
            if (now - t > 5) continue; // no repetir de golpe lo que ya paso
            if (t == 1) play(SoundEvents.AMBIENT_CAVE.value(), 0.6F, 1F);
            // villancico desafinado: cascabeles en tono menor, cada vez mas grave
            if (t >= 10 && t <= 58 && t % 8 == 2) {
                float[] notes = {1.19F, 1.0F, 0.89F, 1.19F, 0.79F, 0.75F, 0.6F};
                play(SoundEvents.NOTE_BLOCK_CHIME.value(), notes[(t - 10) / 8], 0.8F);
            }
            if (t == 30 || t == 44) play(SoundEvents.WARDEN_HEARTBEAT, 0.7F, 1F);
            if (t == Krampus.RISE_FROM) {
                play(SoundEvents.WARDEN_EMERGE, 0.7F, 1F);
                play(SoundEvents.ELDER_GUARDIAN_CURSE, 0.5F, 0.6F);
            }
            if (t >= 66 && t <= 134 && t % 17 == 0) play(SoundEvents.CHAIN_BREAK, 0.5F, 1F);
            if (t >= 145 && t <= 195 && t % 16 == 1) play(SoundEvents.CHAIN_STEP, 0.5F, 1F);
            // latidos que se aceleran y se callan de golpe
            if (t == 150 || t == 172 || t == 192 || t == 208 || t == 222 || t == 233 || t == 241 || t == 247) {
                play(SoundEvents.WARDEN_HEARTBEAT, 0.9F, 1F);
            }
            if (t == 250) Minecraft.getInstance().getSoundManager().stop();
            if (t == 266) {
                play(SoundEvents.GHAST_SCREAM, 0.5F, 1F);
                play(SoundEvents.WARDEN_ROAR, 1.3F, 1F);
                play(SoundEvents.ENDER_DRAGON_GROWL, 0.7F, 1F);
                play(SoundEvents.WARDEN_SONIC_BOOM, 0.6F, 1F);
            }
            if (t == 305) {
                play(SoundEvents.WITHER_SPAWN, 0.6F, 1F);
                play(SoundEvents.WARDEN_ROAR, 0.6F, 1F);
            }
            if (t == 345) play(SoundEvents.BELL_RESONATE, 0.5F, 1F);
        }
    }

    // ---------- pantalla ----------
    private static int color(float alpha, int rgb) {
        return (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb;
    }

    /** 1 entre from y to, con entrada y salida suaves. */
    private static float window(float t, float from, float to) {
        return Mth.clamp(Math.min((t - from) / 8F, (to - t) / 8F), 0, 1);
    }

    private static void text(GuiGraphics g, String text, float alpha, float y, float scale, int rgb, float jitter) {
        if (alpha < 0.05F) return; // con alfa casi 0 la fuente se dibuja opaca
        PoseStack pose = g.pose();
        pose.pushPose();
        float x = g.guiWidth() / 2F + (float) Math.sin(System.nanoTime() / 1.1e7) * jitter;
        pose.translate(x, y + (float) Math.cos(System.nanoTime() / 1.7e7) * jitter, 0);
        pose.scale(scale, scale, 1);
        g.drawCenteredString(Minecraft.getInstance().font, text, 0, -4, color(alpha, rgb));
        pose.popPose();
    }

    /** El nombre con texturas y la cara pixelada de Krampus. */
    private static void logo(GuiGraphics g, float alpha, float size, float jitter) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(g.guiWidth() / 2F + (float) Math.sin(System.nanoTime() / 1.1e7) * jitter,
                g.guiHeight() * 0.63F + (float) Math.cos(System.nanoTime() / 1.7e7) * jitter, 0);
        pose.scale(size, size, 1);
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, alpha);
        g.blit(LOGO, -96, -50, 0, 0, 192, 100, 192, 100);
        g.setColor(1, 1, 1, 1);
        pose.popPose();
    }

    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post e) {
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        if (boss == null) {
            if (fadeIn > 0) g.fill(0, 0, w, h, color(fadeIn, 0));
            return;
        }
        float t = time(e.getPartialTick());

        // bordes oscuros
        g.fillGradient(0, 0, w, h / 2, color(0.75F, 0), 0);
        g.fillGradient(0, h / 2, w, h, 0, color(0.75F, 0));

        // fundido de entrada, apagon antes del susto y fundido de salida
        float black = 1 - Mth.clamp((t - 8) / 35F, 0, 1);
        if (t >= 250 && t < 266) black = 1;
        black = Math.max(black, Mth.clamp((t - (Krampus.INTRO_END - 15)) / 14F, 0, 1));
        if (camera == null) black = 1;
        if (black > 0.01F) g.fill(0, 0, w, h, color(black, 0));

        // relampagueo rojo del susto
        if (t >= 266 && t < 292) {
            float flicker = ((int) t / 2) % 2 == 0 ? 0.32F : 0.06F;
            g.fill(0, 0, w, h, color(flicker, 0xC00000));
        }
        if (t >= 305 && t < 315) g.fill(0, 0, w, h, color((315 - t) / 10F * 0.8F, 0xFFFFFF));

        int bar = (int) (h * 0.11F);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);

        float low = h * 0.80F;
        text(g, "¿Escuchas los cascabeles...?", window(t, 14, 58), h * 0.5F, 1.4F, 0xD8D8E8, 0.3F);
        text(g, "No son los de Santa.", window(t, 80, 135), low, 1.4F, 0xFFFFFF, 0.3F);
        text(g, "Él no trae regalos...", window(t, 150, 196), low, 1.4F, 0xFFFFFF, 0.3F);
        text(g, "Viene por ti.", window(t, 212, 250), low, 1.8F, 0xFF3030, 1.2F);
        if (t >= 305) {
            float grow = Mth.clamp((t - 305) / 6F, 0, 1);
            float out = Mth.clamp((Krampus.INTRO_END - 8 - t) / 12F, 0, 1);
            float size = Math.min(w * 0.7F / 192F, h * 0.44F / 100F) * (1.6F - 0.6F * grow);
            float jitter = 1 + 5 * (1 - Mth.clamp((t - 305) / 30F, 0, 1));
            logo(g, out, size, jitter);
            text(g, "El castigo de la Navidad", out * Mth.clamp((t - 325) / 15F, 0, 1), h * 0.86F, 1.2F, 0xFFE0C0, 0);
        }
    }

    // ---------- el jugador no puede hacer nada mientras dura ----------
    @SubscribeEvent
    public static void hud(RenderGuiOverlayEvent.Pre e) {
        if (active()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (camera != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent e) {
        if (!active()) return;
        Input in = e.getInput();
        in.forwardImpulse = in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (!active()) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void screen(ScreenEvent.Opening e) {
        if (active() && e.getNewScreen() instanceof AbstractContainerScreen<?>) e.setCanceled(true);
    }
}
