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
        pose.pushPose();
        pose.translate(center.getX() + 0.5 - cam.x, center.getY() - cam.y, center.getZ() + 0.5 - cam.z);
        Matrix4f m = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tes = Tesselator.getInstance();
        BufferBuilder b = tes.getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        aurora(b, m, t);
        rings(b, m, t);
        star(b, m, t);
        beams(b, m, t);
        tes.end();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void v(BufferBuilder b, Matrix4f m, double x, double y, double z, float[] c, float a) {
        b.vertex(m, (float) x, (float) y, (float) z).color(c[0], c[1], c[2], a).endVertex();
    }

    private static final float[][] AURORA = {{0.1F, 1F, 0.5F}, {0.1F, 0.7F, 1F}, {0.7F, 0.25F, 1F}};

    /** Cortinas ondulantes que rodean todo el cielo. */
    private static void aurora(BufferBuilder b, Matrix4f m, float t) {
        float in = fade(t, 40);
        int seg = 160;
        for (int band = 0; band < 3; band++) {
            float[] c = AURORA[band];
            float[] top = AURORA[(band + 1) % 3];
            for (int i = 0; i < seg; i++) {
                double[] p = new double[2], q = new double[2], y = new double[2], h = new double[2];
                float[] al = new float[2];
                for (int k = 0; k < 2; k++) {
                    double a = (i + k) * Math.PI * 2 / seg;
                    double rad = 55 + band * 9 + Math.sin(a * 5 + t * 0.02 + band) * 6;
                    p[k] = Math.cos(a) * rad;
                    q[k] = Math.sin(a) * rad;
                    y[k] = 30 + band * 6 + Math.sin(a * 3 - t * 0.03 + band * 2) * 5;
                    h[k] = 14 + Math.sin(a * 9 + t * 0.05) * 5;
                    al[k] = in * (float) (0.30 + 0.22 * Math.sin(a * 23 + t * 0.08 + band));
                }
                v(b, m, p[0], y[0], q[0], c, al[0]);
                v(b, m, p[1], y[1], q[1], c, al[1]);
                v(b, m, p[1], y[1] + h[1], q[1], top, 0);
                v(b, m, p[0], y[0] + h[0], q[0], top, 0);
            }
        }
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
