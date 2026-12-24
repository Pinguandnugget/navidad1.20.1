package com.navidad.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.navidad.NavidadMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Aurora, estrella gigante, anillos y nieve dibujados en 3D (sin imagenes). */
@Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
public class SkyShow {
    private static BlockPos center;
    private static int tick = -1;
    private static int silent;

    public static void receive(BlockPos c, int t) {
        center = c;
        tick = t;
        silent = 0;
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || tick < 0 || mc.isPaused()) return;
        if (mc.level == null || mc.player == null || ++silent > 100) {
            tick = -1;
            return;
        }
        tick++;
        RandomSource r = mc.level.random;
        for (int i = 0; i < 25; i++) {
            mc.level.addParticle(ParticleTypes.SNOWFLAKE,
                    mc.player.getX() + r.nextInt(33) - 16, mc.player.getY() + 4 + r.nextInt(10),
                    mc.player.getZ() + r.nextInt(33) - 16, 0, -0.05, 0);
        }
    }

    private static float fade(float t, float start) {
        return Math.max(0F, Math.min(1F, (t - start) / 100F));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (tick < 0 || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        float t = tick + e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        float end = 1F - fade(t, 4650); // apagado suave al final
        float radius = Math.min(190F, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F * 0.9F);

        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tes = Tesselator.getInstance();
        BufferBuilder b = tes.getBuilder();

        // 1) el cielo se oscurece a azul profundo (mezcla normal)
        RenderSystem.defaultBlendFunc();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        night(b, pose.last().pose(), radius, fade(t, 0) * end);
        tes.end();

        // 2) luces aditivas: el cielo va pegado a la camara, asi cubre todo
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f sky = pose.last().pose();
        stars(b, sky, radius, t, end);
        aurora(b, sky, radius, t, end);
        shootingStars(b, sky, radius, t, end);
        tes.end();

        pose.pushPose();
        pose.translate(center.getX() + 0.5 - cam.x, center.getY() - cam.y, center.getZ() + 0.5 - cam.z);
        Matrix4f m = pose.last().pose();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        rings(b, m, t);
        star(b, m, t);
        beams(b, m, t);
        tes.end();
        pose.popPose();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** Bandas negras de cine al empezar y en el final. */
    @SubscribeEvent
    public static void bars(RenderGuiEvent.Post e) {
        if (tick < 0) return;
        float t = tick + e.getPartialTick();
        float a = Math.min(fade(t, 0), 1F - fade(t, 300));
        float b = Math.min(fade(t, 4150), 1F - fade(t, 4500));
        float amount = Math.max(a, b);
        if (amount <= 0) return;
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        int bar = (int) (h * 0.11F * amount);
        e.getGuiGraphics().fill(0, 0, w, bar, 0xFF000000);
        e.getGuiGraphics().fill(0, h - bar, w, h, 0xFF000000);
    }

    /** Punto del cielo: azimut y elevacion en radianes. */
    private static double[] dome(double az, double el, double r) {
        return new double[]{Math.cos(el) * Math.cos(az) * r, Math.sin(el) * r, Math.cos(el) * Math.sin(az) * r};
    }

    private static void p(BufferBuilder b, Matrix4f m, double[] q, float[] c, float a) {
        v(b, m, q[0], q[1], q[2], c, a);
    }

    private static final float[] DEEP = {0.01F, 0.02F, 0.09F};

    private static void night(BufferBuilder b, Matrix4f m, float r, float in) {
        double[] els = {-0.05, 0.15, 0.5, 1.0, Math.PI / 2};
        float[] alpha = {0F, 0.45F, 0.7F, 0.8F, 0.82F};
        for (int i = 0; i < els.length - 1; i++) {
            for (int k = 0; k < 24; k++) {
                double a1 = k * Math.PI / 12, a2 = (k + 1) * Math.PI / 12;
                p(b, m, dome(a1, els[i], r * 1.02), DEEP, alpha[i] * in);
                p(b, m, dome(a2, els[i], r * 1.02), DEEP, alpha[i] * in);
                p(b, m, dome(a2, els[i + 1], r * 1.02), DEEP, alpha[i + 1] * in);
                p(b, m, dome(a1, els[i + 1], r * 1.02), DEEP, alpha[i + 1] * in);
            }
        }
    }

    private static double noise(int i, int salt) {
        double x = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return x - Math.floor(x);
    }

    private static void stars(BufferBuilder b, Matrix4f m, float r, float t, float end) {
        float in = fade(t, 40) * end;
        for (int i = 0; i < 500; i++) {
            double az = noise(i, 1) * Math.PI * 2, el = Math.asin(0.08 + noise(i, 2) * 0.92);
            double s = 0.0015 + 0.003 * Math.pow(noise(i, 3), 3);
            float a = in * (float) (0.55 + 0.45 * Math.sin(t * (0.05 + noise(i, 4) * 0.12) + i));
            double w = s / Math.max(0.2, Math.cos(el));
            p(b, m, dome(az - w, el, r), WHITE, a);
            p(b, m, dome(az, el - s, r), WHITE, a);
            p(b, m, dome(az + w, el, r), WHITE, a);
            p(b, m, dome(az, el + s, r), WHITE, a);
        }
    }

    private static final float[][] AURORA = {{0.1F, 1F, 0.45F}, {0.05F, 0.75F, 1F}, {0.45F, 0.35F, 1F}, {0.95F, 0.25F, 0.8F}};

    private static float[] mix(float[] a, float[] b, float f) {
        return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }

    /** Punto de una cortina: u recorre el cielo de lado a lado, height sube por la cortina. */
    private static double[] curtain(int c, double u, double height, double t, double r) {
        double turn = c * 0.47 + Math.sin(t * 0.002 + c) * 0.12;
        double offset = (c - 3) * 0.55 + Math.sin(u * 4 + t * 0.012 + c * 2) * 0.2
                + Math.sin(u * 11 - t * 0.021 + c) * 0.07;
        double x = u * 2.6, z = offset + height * 0.35, y = 0.75 + height + Math.sin(u * 6 - t * 0.017 + c) * 0.08;
        double cs = Math.cos(turn), sn = Math.sin(turn);
        double wx = x * cs - z * sn, wz = x * sn + z * cs;
        double len = Math.sqrt(wx * wx + y * y + wz * wz);
        return new double[]{wx / len * r, y / len * r, wz / len * r};
    }

    /** Siete cortinas que cruzan todo el cielo, incluido el cenit. */
    private static void aurora(BufferBuilder b, Matrix4f m, float radius, float t, float end) {
        float in = fade(t, 60) * end;
        double reveal = -1.1 + Math.max(0, t - 80) / 140.0; // se enciende barriendo el cielo
        float boost = 1F + 0.5F * fade(t, 1400) + (t > 3800 ? 0.3F * (float) Math.abs(Math.sin(t * 0.08)) : 0F);
        double[] heights = {-0.03, 0.04, 0.22, 0.55};
        float[] levels = {0F, 1F, 0.45F, 0F};
        int seg = 120;
        for (int c = 0; c < 7; c++) {
            float shift = (float) (0.5 + 0.5 * Math.sin(t * 0.008 + c * 1.3));
            float[] low = mix(AURORA[c % 4], AURORA[(c + 1) % 4], shift);
            float[] high = mix(AURORA[(c + 2) % 4], AURORA[(c + 3) % 4], shift);
            float[][] colors = {low, low, mix(low, high, 0.6F), high};
            float[] al = new float[seg + 1];
            for (int i = 0; i <= seg; i++) {
                double u = i * 2.0 / seg - 1;
                double rays = 0.55 + 0.25 * Math.sin(u * 90 + t * 0.06 + c) + 0.2 * Math.sin(u * 37 - t * 0.045 + c * 4);
                double pulse = 0.7 + 0.3 * Math.sin(u * 5 - t * 0.04 + c * 2);
                double edge = Math.min(1, (1 - Math.abs(u)) * 3);
                double lit = Math.max(0, Math.min(1, (reveal - u) * 3));
                al[i] = (float) (0.34 * rays * pulse * edge * lit) * in * boost;
            }
            for (int i = 0; i < seg; i++) {
                double u1 = i * 2.0 / seg - 1, u2 = (i + 1) * 2.0 / seg - 1;
                for (int h = 0; h < 3; h++) {
                    p(b, m, curtain(c, u1, heights[h], t, radius), colors[h], al[i] * levels[h]);
                    p(b, m, curtain(c, u2, heights[h], t, radius), colors[h], al[i + 1] * levels[h]);
                    p(b, m, curtain(c, u2, heights[h + 1], t, radius), colors[h + 1], al[i + 1] * levels[h + 1]);
                    p(b, m, curtain(c, u1, heights[h + 1], t, radius), colors[h + 1], al[i] * levels[h + 1]);
                }
            }
        }
    }

    private static void shootingStars(BufferBuilder b, Matrix4f m, float r, float t, float end) {
        if (t < 300) return;
        for (int i = 0; i < 4; i++) {
            float time = t + i * 37;
            int n = (int) (time / 130) * 4 + i;
            float f = (time % 130) / 40F;
            if (f > 1) continue;
            double az = noise(n, 5) * Math.PI * 2, el = 0.5 + noise(n, 6) * 0.7;
            double head = az + f * 0.7, tail = head - 0.18, h = el - f * 0.3;
            float a = (float) Math.sin(f * Math.PI) * end;
            p(b, m, dome(head, h - 0.004, r), WHITE, a);
            p(b, m, dome(head, h + 0.004, r), WHITE, a);
            p(b, m, dome(tail, h + 0.078, r), WHITE, 0);
            p(b, m, dome(tail, h + 0.076, r), WHITE, 0);
        }
    }

    private static void v(BufferBuilder b, Matrix4f m, double x, double y, double z, float[] c, float a) {
        b.vertex(m, (float) x, (float) y, (float) z).color(c[0], c[1], c[2], a).endVertex();
    }

    private static final float[] GOLD = {1F, 0.8F, 0.25F}, WHITE = {1F, 0.97F, 0.8F}, ORANGE = {1F, 0.55F, 0.1F};

    /** Estrella 3D de cinco puntas que crece y gira sobre el centro. */
    private static void star(BufferBuilder b, Matrix4f m, float t) {
        float grow = fade(t, 1400);
        if (grow <= 0) return;
        double s = 12 * grow * (1 + 0.04 * Math.sin(t * 0.2));
        double cos = Math.cos(t * 0.03), sin = Math.sin(t * 0.03), cy = 38;
        for (int i = 0; i < 10; i++) {
            double a1 = i * Math.PI / 5, a2 = (i + 1) * Math.PI / 5;
            double r1 = i % 2 == 0 ? s : s * 0.43, r2 = i % 2 == 0 ? s * 0.43 : s;
            double x1 = Math.sin(a1) * r1, y1 = cy + Math.cos(a1) * r1;
            double x2 = Math.sin(a2) * r2, y2 = cy + Math.cos(a2) * r2;
            for (int side = -1; side <= 1; side += 2) {
                double d = side * s * 0.22;
                float[] col = (i % 2 == 0) == (side > 0) ? GOLD : ORANGE;
                v(b, m, -sin * d, cy, cos * d, WHITE, 0.95F);
                v(b, m, x1 * cos, y1, x1 * sin, col, 0.85F);
                v(b, m, x2 * cos, y2, x2 * sin, col, 0.85F);
                v(b, m, -sin * d, cy, cos * d, WHITE, 0.95F);
            }
        }
        // rayos de resplandor
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8 + t * 0.01;
            double len = s * (i % 2 == 0 ? 2.6 : 1.8);
            v(b, m, 0, cy, 0, GOLD, 0.35F * grow);
            v(b, m, Math.sin(a - 0.05) * len * cos, cy + Math.cos(a - 0.05) * len, Math.sin(a - 0.05) * len * sin, GOLD, 0);
            v(b, m, Math.sin(a + 0.05) * len * cos, cy + Math.cos(a + 0.05) * len, Math.sin(a + 0.05) * len * sin, GOLD, 0);
            v(b, m, 0, cy, 0, GOLD, 0.35F * grow);
        }
    }

    /** Ondas de luz que se expanden por el suelo. */
    private static void rings(BufferBuilder b, Matrix4f m, float t) {
        for (int k = 0; k < 3; k++) {
            double p = ((t + k * 40) % 120) / 120.0;
            double r = 2 + p * 34;
            float a = (float) (0.6 * (1 - p));
            float[] c = AURORA[k];
            for (int i = 0; i < 64; i++) {
                double a1 = i * Math.PI / 32, a2 = (i + 1) * Math.PI / 32;
                v(b, m, Math.cos(a1) * r, 0.15, Math.sin(a1) * r, c, a);
                v(b, m, Math.cos(a2) * r, 0.15, Math.sin(a2) * r, c, a);
                v(b, m, Math.cos(a2) * (r + 1.5), 0.15, Math.sin(a2) * (r + 1.5), c, 0);
                v(b, m, Math.cos(a1) * (r + 1.5), 0.15, Math.sin(a1) * (r + 1.5), c, 0);
            }
        }
    }

    /** Columnas de luz que giran (ultima parte del show). */
    private static void beams(BufferBuilder b, Matrix4f m, float t) {
        float in = fade(t, 2600);
        if (in <= 0) return;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + t * 0.012;
            double x = Math.cos(a) * 28, z = Math.sin(a) * 28;
            double tx = x * (0.4 + 0.3 * Math.sin(t * 0.04 + i)), tz = z * (0.4 + 0.3 * Math.sin(t * 0.04 + i));
            float[] c = i % 2 == 0 ? GOLD : AURORA[1];
            for (int plane = 0; plane < 2; plane++) {
                double dx = plane == 0 ? 0.8 : 0, dz = plane == 0 ? 0 : 0.8;
                v(b, m, x - dx, 0, z - dz, c, 0.5F * in);
                v(b, m, x + dx, 0, z + dz, c, 0.5F * in);
                v(b, m, tx + dx * 2, 60, tz + dz * 2, c, 0);
                v(b, m, tx - dx * 2, 60, tz - dz * 2, c, 0);
            }
        }
    }
}
