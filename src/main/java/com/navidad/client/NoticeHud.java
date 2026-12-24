package com.navidad.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.navidad.NavidadMod;
import com.navidad.NoticeMessage;
import com.navidad.NoticeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * El regalo de los avisos. Solo se dibuja encima del HUD: no abre ninguna pantalla ni toca el
 * teclado o el raton, asi que el jugador sigue jugando con normalidad.
 */
@Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
public class NoticeHud {
    // tiempos en ticks (20 = 1 s). OPEN cae en el golpe final del redoble.
    private static final int ARRIVE = 30, OPEN = 85, PAPER_UP = 103, TREMBLE = 135, BOOM = 167, END = 203;

    private record Notice(NoticeType type, String title, String text) {
    }

    private static final ArrayDeque<Notice> QUEUE = new ArrayDeque<>();
    private static Notice current;
    private static int age;
    private static SimpleSoundInstance drums;

    private static final ResourceLocation BOX = texture("caja");
    private static final ResourceLocation LID = texture("tapa");
    private static final ResourceLocation BOW = texture("lazo");
    private static final ResourceLocation BOOT = texture("bota");
    private static final ResourceLocation GLOW = texture("brillo");
    private static final ResourceLocation RAYS = texture("rayos");
    private static final ResourceLocation SPARK = texture("destello");
    private static final ResourceLocation PAPER = texture("hoja");
    private static final ResourceLocation ICONS = texture("iconos");

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(NavidadMod.ID, "textures/gui/aviso/" + name + ".png");
    }

    public static void add(NoticeType type, String title, String text) {
        if (QUEUE.size() < 8) QUEUE.add(new Notice(type, title, text));
    }

    // ---------- tiempo, sonidos y mensaje ----------
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused() || mc.player == null) return;
        if (current == null) {
            current = QUEUE.poll();
            if (current == null) return;
            age = 0;
            drums = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(NavidadMod.ID, "aviso_redoble")), 1F, 1F);
            mc.getSoundManager().play(drums);
            return;
        }
        age++;
        if (age < ARRIVE && age % 4 == 0) sound(SoundEvents.SNOW_STEP, 1.5F, 0.8F);
        if (age == OPEN) {
            sound(SoundEvents.CHEST_OPEN, 1.3F, 0.8F);
            sound(SoundEvents.PLAYER_LEVELUP, 1.6F, 0.35F);
        }
        if (age == OPEN + 4 || age == TREMBLE) sound(SoundEvents.BOOK_PAGE_TURN, 1F, 1F);
        if (age > TREMBLE && age < BOOM && age % 4 == 0) {
            sound(SoundEvents.BOOK_PAGE_TURN, 1.2F + (age - TREMBLE) / 40F, 0.6F);
        }
        if (age == BOOM) {
            sound(SoundEvents.FIREWORK_ROCKET_BLAST, 1F, 1F);
            sound(SoundEvents.GENERIC_EXPLODE, 1.6F, 0.25F);
            mc.gui.getChat().addMessage(NoticeMessage.build(current.type, current.title, current.text));
        }
        if (age >= END) current = null;
    }

    private static void sound(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        if (drums != null) Minecraft.getInstance().getSoundManager().stop(drums);
        QUEUE.clear();
        current = null;
    }

    // ---------- dibujo ----------
    @SubscribeEvent
    public static void render(RenderGuiEvent.Post e) {
        if (current == null) return;
        GuiGraphics g = e.getGuiGraphics();
        float t = age + e.getPartialTick();
        float s = Math.min(g.guiWidth() / 320F, g.guiHeight() / 240F);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(g.guiWidth() / 2F, g.guiHeight() / 2F, 300);
        pose.scale(s, s, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        scene(g, current.type, t, g.guiWidth() / 2F / s);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        pose.popPose();
    }

    /** Todo en coordenadas con (0,0) en el centro de la pantalla. */
    private static void scene(GuiGraphics g, NoticeType type, float t, float halfWidth) {
        PoseStack pose = g.pose();
        // recorrido: entra por la derecha frenando
        float run = Mth.clamp(t / ARRIVE, 0, 1);
        float x = (halfWidth + 60) * (float) Math.pow(1 - run, 1.5);
        float hop = t < ARRIVE ? Math.abs(Mth.sin(t * 0.52F)) * 13 * (1 - run * 0.6F) : 0;
        float tilt = 0;
        if (t < ARRIVE - 6) tilt = -10;
        else if (t < ARRIVE + 10) tilt = -10 * Mth.cos((t - ARRIVE + 6) * 0.39F) * (1 - (t - ARRIVE + 6) / 16F);
        // se menea antes de abrirse, cada vez mas fuerte
        if (t >= ARRIVE + 8 && t < OPEN) {
            float k = (t - ARRIVE - 8) / (OPEN - ARRIVE - 8);
            tilt += Mth.sin(t * 1.25F) * (3 + 9 * k) * (0.55F + 0.45F * Mth.sin(t * 0.32F));
        }
        // al abrirse la caja baja un poco para dejar sitio a la nota
        float opened = ease((t - OPEN) / (PAPER_UP - OPEN));
        float boxY = 6 + 46 * opened;
        float gone = 1 - Mth.clamp((t - BOOM - 8) / 20F, 0, 1);

        // --- brillo de fondo ---
        float appear = Mth.clamp(t / 20F, 0, 1) * gone;
        int glow = t < OPEN ? 0xFFC845 : type.paper;
        float flash = t >= OPEN ? Math.max(0, 1 - (t - OPEN) / 12F) : 0;
        float pulse = 1 + 0.07F * Mth.sin(t * 0.3F);
        float glowY = boxY - 8 - 60 * opened;
        additive();
        sprite(g, GLOW, x, glowY - hop, 210 * pulse + 120 * flash, 0, glow, 0.75F * appear);
        sprite(g, RAYS, x, glowY - hop, 230 + 90 * opened, t * 1.3F, glow, 0.55F * appear);
        sprite(g, RAYS, x, glowY - hop, 190, -t * 0.9F, 0xFFF3C0, 0.3F * appear);
        if (flash > 0) sprite(g, GLOW, 0, glowY, 320, 0, 0xFFFFFF, flash);
        normal();

        // --- polvo de nieve al correr ---
        if (t < ARRIVE + 8) {
            for (int i = 0; i < 7; i++) {
                float life = ((t * 0.11F + i / 7F) % 1F);
                float a = (1 - life) * Mth.clamp((ARRIVE + 8 - t) / 10F, 0, 1);
                sprite(g, GLOW, x + 34 + life * 55, boxY + 34 - life * (6 + i * 3), 9 + life * 12, 0, 0xEAF6FF, a);
            }
        }

        // --- tapa volando ---
        if (t >= OPEN && t < OPEN + 24) {
            float k = t - OPEN;
            pose.pushPose();
            pose.translate(k * 3.2F, boxY - 26 - k * 7.5F + k * k * 0.22F, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(k * 17));
            float a = 1 - k / 24F;
            g.setColor(1, 1, 1, a);
            g.blit(LID, -37, -9, 0, 0, 74, 18, 74, 18);
            g.blit(BOW, -24, -33, 0, 0, 48, 26, 48, 26);
            g.setColor(1, 1, 1, 1);
            pose.popPose();
        }

        // --- la nota (detras de la caja mientras sale) ---
        if (t >= OPEN && t < BOOM) paper(g, type, t);

        // --- la caja ---
        if (gone > 0) {
            float squash = 0;
            if (t < ARRIVE) squash = Math.max(0, 1 - hop / 5F) * 0.09F;
            else if (t < ARRIVE + 10) squash = Mth.sin((t - ARRIVE) * 0.63F) * 0.12F * (1 - (t - ARRIVE) / 10F);
            else if (t >= OPEN && t < OPEN + 12) squash = Mth.sin((t - OPEN) * 0.52F) * 0.18F * (1 - (t - OPEN) / 12F);
            pose.pushPose();
            pose.translate(x, boxY + 34 - hop, 0); // se gira desde los pies
            pose.mulPose(Axis.ZP.rotationDegrees(tilt));
            pose.scale(1 + squash, 1 - squash, 1);
            g.setColor(1, 1, 1, gone);
            float step = t < ARRIVE ? Mth.sin(t * 1.05F) * 7 : 0;
            g.blit(BOOT, (int) (-24 + step), (int) (-10 - Math.max(0, step) * 0.6F), 0, 0, 18, 14, 18, 14);
            g.blit(BOOT, (int) (6 - step), (int) (-10 - Math.max(0, -step) * 0.6F), 0, 0, 18, 14, 18, 14);
            g.blit(BOX, -32, -52, 0, 0, 64, 46, 64, 46);
            if (t < OPEN) {
                float lift = t > OPEN - 18 ? Math.abs(Mth.sin(t * 1.6F)) * 6 * (t - OPEN + 18) / 18F : 0;
                pose.translate(0, -lift, 0);
                g.blit(LID, -37, -68, 0, 0, 74, 18, 74, 18);
                g.blit(BOW, -24, -92, 0, 0, 48, 26, 48, 26);
            }
            g.setColor(1, 1, 1, 1);
            pose.popPose();
        }

        // --- destellos alrededor ---
        additive();
        for (int i = 0; i < 12; i++) {
            float life = (t * 0.035F + i * 0.37F) % 1F;
            float angle = i * 2.4F + t * 0.01F;
            float radius = 55 + (i % 4) * 13;
            sprite(g, SPARK, x + Mth.cos(angle) * radius, glowY - hop + Mth.sin(angle) * radius * 0.8F,
                    6 + 9 * Mth.sin(life * Mth.PI), t * 2, 0xFFF6D0, Mth.sin(life * Mth.PI) * appear);
        }
        // chispas al abrirse
        if (t >= OPEN && t < OPEN + 22) burst(g, t - OPEN, 0, boxY - 18, 26, 0xFFE37A, 1);
        normal();

        if (t >= BOOM) explosion(g, type, t - BOOM);
    }

    private static void paper(GuiGraphics g, NoticeType type, float t) {
        PoseStack pose = g.pose();
        float rise = ease((t - OPEN) / (PAPER_UP - OPEN));
        float back = (t - OPEN) / (PAPER_UP - OPEN);
        float over = back < 1 ? Mth.sin(Math.max(0, back) * Mth.PI) * 0.12F : 0;
        float shake = Mth.clamp((t - TREMBLE) / (BOOM - TREMBLE), 0, 1);
        float scale = Mth.lerp(rise, 0.3F, 1F) + over + shake * shake * 0.14F;
        float x = Mth.sin(t * 7.3F) * 4.5F * shake;
        float y = Mth.lerp(rise, 12, -20) + Mth.sin(t * 0.18F) * 2 * (1 - shake) + Mth.cos(t * 9.1F) * 3.5F * shake;
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.14F) * 2.5F + Mth.sin(t * 5.7F) * 7 * shake));
        pose.scale(scale, scale, 1);
        color(g, type.paper, 1);
        g.blit(PAPER, -48, -58, 0, 0, 96, 116, 96, 116);
        g.setColor(1, 1, 1, 1);

        pose.pushPose();
        pose.translate(0, -24, 0);
        pose.scale(2.5F, 2.5F, 1);
        g.blit(ICONS, -8, -8, type.ordinal() * 16, 0, 16, 16, 144, 16);
        pose.popPose();

        Font font = Minecraft.getInstance().font;
        // letra oscura en las hojas claras y blanca en las oscuras
        int rgb = type.paper;
        boolean light = ((rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255)) / 10 > 150;
        float textScale = Math.min(1.5F, 84F / font.width(type.label));
        pose.pushPose();
        pose.translate(0, 12, 0);
        pose.scale(textScale, textScale, 1);
        g.drawString(font, type.label, -font.width(type.label) / 2, -4, light ? 0x2A1A10 : 0xFFFFFF, !light);
        pose.popPose();
        g.flush();
        pose.popPose();

        // parpadea cada vez mas antes de explotar
        if (shake > 0) {
            additive();
            float blink = 0.5F + 0.5F * Mth.sin(shake * shake * 40);
            sprite(g, GLOW, x, y, 150 + 90 * shake, 0, 0xFFFFFF, shake * blink * 0.85F);
            normal();
        }
    }

    private static void explosion(GuiGraphics g, NoticeType type, float k) {
        PoseStack pose = g.pose();
        float fade = Mth.clamp(1 - k / 34F, 0, 1);
        additive();
        sprite(g, GLOW, 0, -20, 90 + k * 34, 0, 0xFFFFFF, Math.max(0, 1 - k / 9F));
        sprite(g, GLOW, 0, -20, 130 + k * 16, 0, type.paper, Math.max(0, 1 - k / 18F));
        burst(g, k, 0, -20, 34, type.paper, 1.7F);
        normal();
        // trocitos de papel
        Random random = new Random(1224);
        for (int i = 0; i < 60; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float speed = 2 + random.nextFloat() * 7;
            int w = 3 + random.nextInt(6), h = 2 + random.nextInt(5);
            float drag = (1 - (float) Math.pow(0.88, k)) / 0.12F;
            pose.pushPose();
            pose.translate(Mth.cos(angle) * speed * drag, -20 + Mth.sin(angle) * speed * drag + k * k * 0.09F, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * 360 + k * (random.nextFloat() * 30 - 15)));
            int shade = i % 3 == 0 ? 0xFFFFFF : type.paper;
            g.fill(-w / 2, -h / 2, w - w / 2, h - h / 2, (int) (255 * fade) << 24 | shade);
            pose.popPose();
        }
        g.flush();
    }

    private static void burst(GuiGraphics g, float k, float x, float y, int count, int rgb, float power) {
        for (int i = 0; i < count; i++) {
            float angle = i * 2.39996F;
            float speed = (2.5F + (i % 5)) * power;
            float drag = (1 - (float) Math.pow(0.86, k)) / 0.14F;
            sprite(g, SPARK, x + Mth.cos(angle) * speed * drag, y + Mth.sin(angle) * speed * drag + k * k * 0.05F,
                    8 + i % 3 * 4, k * 9, i % 2 == 0 ? 0xFFFFFF : rgb, Math.max(0, 1 - k / 22F));
        }
    }

    private static float ease(float v) {
        float k = 1 - Mth.clamp(v, 0, 1);
        return 1 - k * k * k;
    }

    private static void additive() {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
    }

    private static void normal() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void color(GuiGraphics g, int rgb, float alpha) {
        g.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, alpha);
    }

    /** Textura cuadrada centrada en (x, y), de lado "size", girada y teñida. */
    private static void sprite(GuiGraphics g, ResourceLocation texture, float x, float y, float size, float degrees,
                               int rgb, float alpha) {
        if (alpha <= 0.01F) return;
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        pose.scale(size / 100F, size / 100F, 1);
        color(g, rgb, Math.min(1, alpha));
        g.blit(texture, -50, -50, 100, 100, 0, 0, 1, 1, 1, 1);
        g.setColor(1, 1, 1, 1);
        pose.popPose();
    }
}
