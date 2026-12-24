package com.navidad.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.navidad.NavidadMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Presentacion del elfo: llega en trineo, salta, pide ayuda contra Krampus y se va volando.
 * El jugador no puede moverse ni cerrarla. Todos los tiempos estan en segundos.
 */
public class ElfoCine extends Screen {

    /** Cuanto dura cada frase. AJUSTAR AQUI para que coincida con el audio. */
    private static final float[] DURATION = {4.0F, 4.6F, 3.8F, 5.2F, 4.6F, 3.6F, 4.8F, 3.8F, 5.0F, 4.6F};
    private static final String[] LINES = {
            "¡Eh! ¡Tú! ¡Sí, tú! Por favor... no tengo mucho tiempo.",
            "Soy ayudante de Santa, y he volado desde el Polo Norte para pedirte ayuda.",
            "Esta noche... Krampus atacó el taller.",
            "Apagó las luces, rompió los juguetes... y quiere acabar con la Navidad para siempre.",
            "Intentamos escapar en el trineo, pero nos alcanzó en pleno vuelo.",
            "¡Los regalos cayeron por toda la ciudad!",
            "Encuéntralos y ábrelos. Cada uno guarda una recompensa para ti.",
            "Pero cuidado... él dejó trampas en algunos.",
            "Prepárate bien, porque antes de medianoche Krampus vendrá por el resto.",
            "Yo solo no puedo... ¿Nos ayudas a derrotarlo y salvar la Navidad?"};
    // frases en las que pasa algo
    private static final int ATTACK = 2, FALL = 4, GIFTS = 5, TRAPS = 7, RETURN = 8, PLEA = 9;

    private static final float LAND = 4.5F, JUMP = 5.8F, ON_GROUND = 6.9F, TALK = 8.6F;
    private static final SoundEvent VOICE = SoundEvent.createVariableRangeEvent(new ResourceLocation(NavidadMod.ID, "elfo_voz"));

    // cuadros del cartel final "Salva la Navidad"
    private static final float FRAME_TIME = 0.1F, TITLE_TIME = 9F;
    private static final ResourceLocation[] TITLE_IN = frames("in", 6);
    private static final ResourceLocation[] TITLE_LOOP = frames("loop", 16);

    private final float talkEnd;
    private long start = -1;
    private float last = -1;
    private SoundInstance voice;
    private boolean hasVoice;
    private int typed;
    private KrampusModel krampus;

    private ElfoCine() {
        super(Component.literal("Presentación del elfo"));
        float sum = TALK;
        for (float d : DURATION) sum += d;
        talkEnd = sum;
    }

    public static void start() {
        Minecraft.getInstance().setScreen(new ElfoCine());
    }

    public static void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ElfoCine) mc.setScreen(null);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        minecraft.getMusicManager().stopPlaying();
        hasVoice = minecraft.getResourceManager()
                .getResource(new ResourceLocation(NavidadMod.ID, "sounds/elfo_voz.ogg")).isPresent();
    }

    @Override
    public void removed() {
        if (voice != null) minecraft.getSoundManager().stop(voice);
    }

    // ---------- tiempo y sonidos ----------
    private static float clamp(float v) {
        return Mth.clamp(v, 0F, 1F);
    }

    private static float progress(float t, float from, float to) {
        return clamp((t - from) / (to - from));
    }

    private static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    private boolean crossed(float t, float at) {
        return last < at && t >= at;
    }

    private float lineStart(int index) {
        float s = TALK;
        for (int i = 0; i < index; i++) s += DURATION[i];
        return s;
    }

    private int lineAt(float t) {
        if (t < TALK || t >= talkEnd) return -1;
        float s = TALK;
        for (int i = 0; i < DURATION.length; i++) {
            s += DURATION[i];
            if (t < s) return i;
        }
        return -1;
    }

    private void play(SoundEvent s, float pitch, float volume) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    private void sounds(float t) {
        // cascabeles mientras el trineo vuela
        for (float at = 0.3F; at < LAND; at += 0.28F) {
            if (crossed(t, at)) play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.6F + (at % 0.56F), 0.6F);
        }
        for (float at = talkEnd + 1.4F; at < talkEnd + 3.6F; at += 0.28F) {
            if (crossed(t, at)) play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.8F, 0.6F);
        }
        if (crossed(t, LAND)) play(SoundEvents.SNOW_BREAK, 0.6F, 1F);
        if (crossed(t, JUMP) || crossed(t, talkEnd)) play(SoundEvents.SLIME_JUMP_SMALL, 1.3F, 0.8F);
        if (crossed(t, ON_GROUND)) play(SoundEvents.SNOW_STEP, 0.8F, 1F);
        if (crossed(t, ON_GROUND + 0.3F)) play(SoundEvents.VILLAGER_CELEBRATE, 1.7F, 0.7F);
        if (crossed(t, TALK) && hasVoice) {
            voice = SimpleSoundInstance.forUI(VOICE, 1F, 1F);
            minecraft.getSoundManager().play(voice);
        }
        if (crossed(t, lineStart(ATTACK) + 1.2F)) {
            play(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7F, 0.8F);
            play(SoundEvents.WITHER_AMBIENT, 0.6F, 0.7F);
        }
        if (crossed(t, lineStart(FALL) + 2.4F)) play(SoundEvents.GENERIC_EXPLODE, 0.8F, 0.6F);
        if (crossed(t, lineStart(GIFTS))) play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.4F, 1F);
        if (crossed(t, lineStart(GIFTS + 1) + 2.2F)) play(SoundEvents.PLAYER_LEVELUP, 1.4F, 0.6F);
        for (int i = 0; i < 4; i++) {
            if (crossed(t, lineStart(RETURN) + 0.4F + i * 1.1F)) play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.5F, 1F);
        }
        if (crossed(t, talkEnd + 3.4F)) play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1F, 1F);
    }

    // ---------- dibujo ----------
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (start < 0) start = System.currentTimeMillis();
        float t = (System.currentTimeMillis() - start) / 1000F;
        float end = talkEnd + 3.4F + TITLE_TIME;
        if (t >= end) {
            onClose();
            return;
        }
        sounds(t);
        int line = lineAt(t);
        float since = line < 0 ? 0 : t - lineStart(line);

        float danger = progress(t, lineStart(ATTACK) + 0.8F, lineStart(ATTACK) + 1.6F)
                * (1 - progress(t, lineStart(GIFTS) - 0.5F, lineStart(GIFTS)));
        danger = Math.max(danger, progress(t, lineStart(RETURN), lineStart(RETURN) + 1F)
                * (1 - progress(t, lineStart(PLEA), lineStart(PLEA) + 0.8F)));

        background(g, t, danger);
        g.flush(); // el fondo no debe tapar lo que va detras (z negativa)
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);

        float shake = 0;
        shake += 7 * (1 - progress(t, LAND, LAND + 0.5F)) * (t >= LAND ? 1 : 0);
        float thunder = lineStart(ATTACK) + 1.2F, crash = lineStart(FALL) + 2.4F;
        if (t >= thunder) shake += 9 * (1 - progress(t, thunder, thunder + 0.9F));
        if (t >= crash) shake += 8 * (1 - progress(t, crash, crash + 0.7F));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(Mth.sin(t * 91) * shake, Mth.cos(t * 77) * shake, 0);

        if (danger > 0.01F) krampus(g, t, danger);
        if (line >= GIFTS && line <= TRAPS) gifts(g, t - lineStart(GIFTS), progress(t, lineStart(RETURN) - 0.8F, lineStart(RETURN)));
        sleigh(g, t);
        elf(g, t, line, since);

        pose.popPose();

        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        snow(g, t, 90, 1);
        if (t >= LAND && t < LAND + 0.9F) burst(g, t - LAND);
        flash(g, t, thunder, 0xFFFFFF);
        flash(g, t, lineStart(TRAPS) + 1.0F, 0xFF2020);
        bars(g, t, end);
        if (line >= 0) dialogue(g, line, since);
        if (t >= talkEnd + 3.4F) finalTitle(g, t - talkEnd - 3.4F);
        fade(g, progress(t, end - 0.9F, end));
        last = t;
    }

    private void background(GuiGraphics g, float t, float danger) {
        float in = progress(t, 0, 1F);
        int top = color((int) (in * 225), lerpRgb(0x050A1E, 0x1E0306, danger));
        int bottom = color((int) (in * 200), lerpRgb(0x1B3358, 0x4A0A0A, danger));
        g.fillGradient(0, 0, width, height, top, bottom);
        for (int i = 0; i < 60; i++) { // estrellas
            int x = Math.floorMod(i * 7919, width), y = Math.floorMod(i * 3571, height / 2);
            int a = (int) (in * (1 - danger) * (120 + 100 * Mth.sin(t * 2 + i)));
            if (a > 8) g.fill(x, y, x + 1, y + 1, color(a, 0xFFFFFF));
        }
    }

    private void snow(GuiGraphics g, float t, int count, int size) {
        for (int i = 0; i < count; i++) {
            float speed = 14 + (i % 7) * 5;
            float y = (i * 53 + t * speed) % (height + 10) - 5;
            float x = Math.floorMod(i * 131, width) + Mth.sin(t + i) * 8;
            int s = i % 11 == 0 ? size + 1 : size;
            g.fill((int) x, (int) y, (int) x + s, (int) y + s, color(130 + i % 5 * 20, 0xFFFFFF));
        }
    }

    /** Nieve que salta cuando el trineo aterriza. */
    private void burst(GuiGraphics g, float k) {
        float cx = width / 2F, cy = height * 0.68F;
        for (int i = 0; i < 70; i++) {
            float dir = (i % 2 == 0 ? -1 : 1) * (0.1F + (i * 37 % 100) / 100F);
            float x = cx + dir * width * 0.4F * k;
            float y = cy - (i * 53 % 100) / 100F * height * 0.35F * k + height * 0.3F * k * k;
            g.fill((int) x, (int) y, (int) x + 3, (int) y + 3, color((int) (255 * (1 - k / 0.9F)), 0xFFFFFF));
        }
    }

    private void model(GuiGraphics g, float x, float y, float z, float scale, float roll, float tilt, float yaw) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.mulPose(Axis.XP.rotationDegrees(tilt));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    /** Posicion del trineo: x, y, escala, inclinacion, brillo. */
    private float[] sleighPlace(float t) {
        float s = height / 80F;
        float parkX = width * 0.5F + 9 * s, parkY = height * 0.68F;
        if (t < LAND) { // entra desde la esquina superior derecha
            float k = progress(t, 0.3F, LAND);
            float e = 1 - (1 - k) * (1 - k) * (1 - k);
            float x = Mth.lerp(e, width + 40 * s, parkX);
            float y = Mth.lerp(k * k * (3 - 2 * k), -20 * s, parkY) - Mth.sin(k * Mth.PI) * height * 0.08F;
            return new float[]{x, y, s * Mth.lerp(e, 0.55F, 1F), 18 * (1 - e) + Mth.sin(t * 5) * 3 * (1 - k), 1F};
        }
        if (t < talkEnd + 1.1F) { // estacionado; luego pasa al fondo para dejar solo al elfo
            float back = smooth(progress(t, ON_GROUND, ON_GROUND + 1.4F)) * (1 - smooth(progress(t, talkEnd - 0.2F, talkEnd + 0.4F)));
            float bounce = t < LAND + 0.6F ? Mth.sin((t - LAND) / 0.6F * Mth.PI) * height * 0.015F : 0;
            return new float[]{Mth.lerp(back, parkX, width * 0.22F + 9 * s * 0.6F), Mth.lerp(back, parkY, height * 0.56F) - bounce,
                    s * Mth.lerp(back, 1F, 0.6F), 0, Mth.lerp(back, 1F, 0.55F)};
        }
        float k = progress(t, talkEnd + 1.1F, talkEnd + 3.8F); // despega hacia la izquierda
        float e = k * k;
        return new float[]{Mth.lerp(e, parkX, -50 * s), Mth.lerp(e, parkY, -10 * s),
                s * Mth.lerp(e, 1F, 0.6F), -18 * Math.min(1F, k * 2.5F), 1F};
    }

    private void sleigh(GuiGraphics g, float t) {
        float[] p = sleighPlace(t);
        boolean flying = t < LAND || t > talkEnd + 1.1F;
        model(g, p[0], p[1], 0, p[2], p[3], 14, 112);
        PoseStack pose = g.pose();
        CineModel.get("trineo", "paleta").render(pose, null, 0, Map.of(), p[4], true);
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.translate(i == 0 ? -4.2F : 4.2F, flying ? Mth.sin(t * 8 + i * 2) * 0.8F : 0, -21);
            CineModel.get("reno", "paleta").render(pose, flying ? "volar" : "idle", t + i * 0.3F, Map.of(), p[4], true);
            pose.popPose();
        }
        // el elfo va sentado dentro mientras el trineo vuela
        if (t < JUMP || t >= talkEnd + 1.1F) {
            pose.pushPose();
            pose.translate(0, 3, -2);
            pose.mulPose(Axis.YP.rotationDegrees(t < JUMP ? 35 * smooth(progress(t, LAND, JUMP)) : 0));
            boolean bye = t > talkEnd;
            CineModel.get("elfo", "elfo").render(pose, bye ? "wave" : "idle", bye ? (t - talkEnd) % 1.6F : t, Map.of(), p[4], true);
            pose.popPose();
        }
        pose.popPose();
    }

    private void elf(GuiGraphics g, float t, int line, float since) {
        if (t < JUMP || t >= talkEnd + 1.1F) return;
        float hero = height / 29F, heroX = width * 0.5F, heroY = height * 0.74F;
        if (line == PLEA) { // acercamiento
            float z = smooth(clamp(since / 3F));
            hero *= 1 + 0.18F * z;
            heroY += height * 0.04F * z;
        }
        float x = heroX, y = heroY, scale = hero, yaw = 180, tilt = 6;
        String anim = "idle";
        float time = t;
        boolean moveRoot = true;
        Map<String, float[]> extra = new HashMap<>();

        boolean out = t < ON_GROUND, in = t >= talkEnd;
        if (out || in) { // salto desde / hacia el trineo
            float k = out ? progress(t, JUMP, ON_GROUND) : 1 - progress(t, talkEnd, talkEnd + 1.1F);
            float[] p = sleighPlace(t);
            float seatX = p[0] - 2 * p[2], seatY = p[1] - 3 * p[2];
            x = Mth.lerp(k, seatX, heroX);
            y = Mth.lerp(k, seatY, height * 0.74F) - Mth.sin(k * Mth.PI) * height * 0.3F;
            scale = Mth.lerp(k, p[2], height / 29F);
            yaw = Mth.lerp(k, 147, 180) + (out ? 360 * smooth(k) : 0);
            anim = "jump";
            time = 0.18F + (out ? k : 1 - k) * 0.54F;
            moveRoot = false;
        } else if (t < ON_GROUND + 1.8F) { // saludo
            anim = "wave";
            time = t - ON_GROUND - 0.15F;
        } else if (line >= 0) {
            boolean speaking = typed < LINES[line].length();
            if (speaking) {
                extra.put("head", new float[]{Mth.sin(t * 11) * 5, Mth.sin(t * 2.3F) * 8, 0});
            }
            float gesture = smooth(clamp(since / 0.4F)) * smooth(clamp((DURATION[line] - since) / 0.4F));
            switch (line) {
                case 0 -> { // llama la atencion agitando los brazos
                    float w = Mth.sin(t * 12) * 20;
                    extra.put("arm_left", new float[]{0, 0, gesture * (-130 + w)});
                    extra.put("arm_right", new float[]{0, 0, gesture * (130 + w)});
                }
                case 1 -> extra.put("arm_right", new float[]{gesture * 70, 0, gesture * 20});
                case ATTACK, ATTACK + 1 -> {
                    if (line == ATTACK && since > 1.2F && since < 1.6F) {
                        anim = "hurt";
                        time = since - 1.2F;
                    }
                    float fear = line == ATTACK ? clamp(since - 1.2F) : 1;
                    x += Mth.sin(t * 40) * fear * height * 0.003F;
                    extra.put("arm_left", new float[]{fear * 55, 0, -fear * 25});
                    extra.put("arm_right", new float[]{fear * 55, 0, fear * 25});
                }
                case FALL -> extra.put("arm_right", new float[]{gesture * 160, 0, gesture * 15});
                case GIFTS -> {
                    anim = "jump";
                    time = since % 1.1F;
                }
                case GIFTS + 1 -> extra.put("arm_left", new float[]{gesture * 80, 0, -gesture * 30});
                case TRAPS -> extra.put("body", new float[]{-gesture * 14, 0, 0});
                case RETURN -> yaw = 180 - 40 * gesture; // mira hacia atras
                case PLEA -> { // suplica con las manos juntas
                    extra.put("arm_left", new float[]{gesture * 75, 0, gesture * 30});
                    extra.put("arm_right", new float[]{gesture * 75, 0, -gesture * 30});
                    extra.put("head", new float[]{-gesture * 6 + (speaking ? Mth.sin(t * 8) * 3 : 0), 0, gesture * 6});
                }
                default -> {
                }
            }
        }
        model(g, x, y, 600, scale, 0, tilt, yaw);
        CineModel.get("elfo", "elfo").render(g.pose(), anim, Math.max(0, time), extra, 1F, moveRoot);
        g.pose().popPose();
    }

    private void krampus(GuiGraphics g, float t, float danger) {
        if (krampus == null) krampus = new KrampusModel();
        krampus.idle(t);
        float scale = height * 0.27F;
        PoseStack pose = g.pose();
        g.flush();
        pose.pushPose();
        pose.translate(width * 0.73F + Mth.sin(t * 0.7F) * 6, height * (1.355F - 0.88F * smooth(danger)), -700);
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(160 + Mth.sin(t * 0.9F) * 8));
        Lighting.setupForEntityInInventory();
        ResourceLocation skin = new ResourceLocation(NavidadMod.ID, "textures/entity/krampus.png");
        VertexConsumer body = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(skin));
        krampus.renderToBuffer(pose, body, 0xF000F0, OverlayTexture.NO_OVERLAY, 0.28F, 0.12F, 0.12F, 1F);
        VertexConsumer eyes = g.bufferSource().getBuffer(
                RenderType.eyes(new ResourceLocation(NavidadMod.ID, "textures/entity/krampus_eyes.png")));
        krampus.renderToBuffer(pose, eyes, 0xF000F0, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        g.flush();
        pose.popPose();
        Lighting.setupFor3DItems();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /** Lluvia de regalos detras del elfo. */
    private void gifts(GuiGraphics g, float k, float leave) {
        float size = height / 11F;
        PoseStack pose = g.pose();
        for (int i = 0; i < 22; i++) {
            float wait = (i * 37 % 22) * 0.16F;
            if (k < wait) continue;
            float fall = k - wait;
            float ground = height * (0.66F + (i * 13 % 10) / 100F);
            float y = Math.min(ground, -size + fall * fall * height * 0.35F + fall * height * 0.2F) + leave * height;
            float x = width * (0.04F + 0.92F * ((i * 61 % 100) / 100F));
            pose.pushPose();
            pose.translate(x, y, -300 + i * 8);
            pose.scale(size, -size, size);
            pose.mulPose(Axis.XP.rotationDegrees(20));
            pose.mulPose(Axis.YP.rotationDegrees(i * 47 + (y < ground ? fall * 140 : 0)));
            pose.translate(-0.5, 0, -0.5);
            minecraft.getBlockRenderer().renderSingleBlock(
                    NavidadMod.GIFT_BLOCKS.get(i % NavidadMod.GIFT_BLOCKS.size()).get().defaultBlockState(),
                    pose, g.bufferSource(), 0xF000F0, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        g.flush();
    }

    // ---------- textos y efectos ----------
    private static int color(int alpha, int rgb) {
        return Mth.clamp(alpha, 0, 255) << 24 | rgb;
    }

    private static int lerpRgb(int a, int b, float k) {
        int r = (int) Mth.lerp(k, a >> 16 & 255, b >> 16 & 255);
        int g = (int) Mth.lerp(k, a >> 8 & 255, b >> 8 & 255);
        int bl = (int) Mth.lerp(k, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    private void flash(GuiGraphics g, float t, float at, int rgb) {
        if (t >= at && t < at + 0.35F) g.fill(0, 0, width, height, color((int) (200 * (1 - (t - at) / 0.35F)), rgb));
    }

    private void fade(GuiGraphics g, float amount) {
        if (amount > 0.01F) g.fill(0, 0, width, height, color((int) (255 * amount), 0));
    }

    private void bars(GuiGraphics g, float t, float end) {
        int h = (int) (height * 0.08F * smooth(progress(t, 0, 1F)) * (1 - progress(t, end - 1F, end)));
        g.fill(0, 0, width, h, 0xFF000000);
        g.fill(0, height - h, width, height, 0xFF000000);
    }

    private void dialogue(GuiGraphics g, int line, float since) {
        String text = LINES[line];
        // el texto termina de escribirse un poco antes de que acabe la frase
        int count = Math.min(text.length(), (int) (text.length() * since / (DURATION[line] * 0.65F)));
        if (!hasVoice && count > typed && count % 3 == 0) play(SoundEvents.NOTE_BLOCK_HARP.value(), 1.8F, 0.25F);
        typed = count;

        int boxW = Math.min(width - 30, 340);
        List<FormattedCharSequence> full = font.split(Component.literal(text), boxW - 20);
        List<FormattedCharSequence> shown = font.split(Component.literal(text.substring(0, count)), boxW - 20);
        int boxH = full.size() * 11 + 14;
        int x = (width - boxW) / 2, y = height - boxH - (int) (height * 0.09F);
        g.fill(x, y, x + boxW, y + boxH, 0xD0101820);
        g.renderOutline(x, y, boxW, boxH, 0xFFE8C34A);
        Component name = Component.literal(" Ayudante de Santa ");
        g.fill(x + 8, y - 7, x + 8 + font.width(name), y + 4, 0xFF9E1B1B);
        g.drawString(font, name, x + 8, y - 5, 0xFFFFE9A8, true);
        for (int i = 0; i < shown.size(); i++) g.drawString(font, shown.get(i), x + 10, y + 9 + i * 11, 0xFFFFFFFF, true);
    }

    /** Cartel animado: primero la entrada (Krampus sube) y luego el bucle. Cada cuadro dura 0.1 s. */
    private void finalTitle(GuiGraphics g, float k) {
        int frame = (int) (k / FRAME_TIME);
        ResourceLocation texture = frame < TITLE_IN.length ? TITLE_IN[frame]
                : TITLE_LOOP[(frame - TITLE_IN.length) % TITLE_LOOP.length];
        // las imagenes miden 512x256 (proporcion 2:1)
        int w = (int) Math.min(width * 0.9F, height * 1.5F);
        int h = w / 2;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1F, 1F, 1F, clamp(k / 0.3F));
        g.blit(texture, (width - w) / 2, (height - h) / 2, w, h, 0, 0, 512, 256, 512, 256);
        g.setColor(1F, 1F, 1F, 1F);
    }

    private static ResourceLocation[] frames(String prefix, int count) {
        ResourceLocation[] list = new ResourceLocation[count];
        for (int i = 0; i < count; i++) {
            list[i] = new ResourceLocation(NavidadMod.ID, "textures/gui/titulo/" + prefix + i + ".png");
        }
        return list;
    }

    /** Oculta la barra, corazones, etc. mientras corre la presentacion. */
    @Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
    public static class HideHud {
        @SubscribeEvent
        public static void overlay(RenderGuiOverlayEvent.Pre e) {
            if (Minecraft.getInstance().screen instanceof ElfoCine) e.setCanceled(true);
        }
    }
}
