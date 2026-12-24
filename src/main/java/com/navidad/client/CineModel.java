package com.navidad.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.navidad.NavidadMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Modelo de cubos con huesos y animaciones (generado por tools/modelos.py) dibujado sobre la pantalla. */
final class CineModel {
    private static final Map<String, CineModel> CACHE = new HashMap<>();
    private static final Vector3f LIGHT = new Vector3f(-0.35F, 0.75F, 0.56F).normalize();

    private record Bone(String name, int parent, float[] pivot, float[] rot) {}

    private record Quad(int bone, Vector3f normal, float[][] v) {}

    private record Anim(float length, boolean loop, Map<String, Map<String, float[][]>> tracks) {}

    private final List<Bone> bones = new ArrayList<>();
    private final List<Quad> quads = new ArrayList<>();
    private final Map<String, Anim> anims = new HashMap<>();
    private final ResourceLocation texture;

    private CineModel(ResourceLocation texture) {
        this.texture = texture;
    }

    static CineModel get(String name, String textureName) {
        return CACHE.computeIfAbsent(name, n -> load(n, textureName));
    }

    private static CineModel load(String name, String textureName) {
        CineModel m = new CineModel(new ResourceLocation(NavidadMod.ID, "cine/" + textureName + ".png"));
        ResourceLocation file = new ResourceLocation(NavidadMod.ID, "cine/" + name + ".json");
        try (Reader reader = new InputStreamReader(
                Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (JsonElement e : root.getAsJsonArray("bones")) {
                JsonObject o = e.getAsJsonObject();
                m.bones.add(new Bone(o.get("name").getAsString(), o.get("parent").getAsInt(),
                        floats(o.getAsJsonArray("pivot")), floats(o.getAsJsonArray("rot"))));
            }
            for (JsonElement e : root.getAsJsonArray("quads")) {
                JsonObject o = e.getAsJsonObject();
                float[] n = floats(o.getAsJsonArray("n"));
                m.quads.add(new Quad(o.get("b").getAsInt(), new Vector3f(n[0], n[1], n[2]), rows(o.getAsJsonArray("v"))));
            }
            for (Map.Entry<String, JsonElement> a : root.getAsJsonObject("anims").entrySet()) {
                JsonObject o = a.getValue().getAsJsonObject();
                Map<String, Map<String, float[][]>> tracks = new HashMap<>();
                for (Map.Entry<String, JsonElement> bone : o.getAsJsonObject("tracks").entrySet()) {
                    Map<String, float[][]> channels = new HashMap<>();
                    bone.getValue().getAsJsonObject().entrySet()
                            .forEach(c -> channels.put(c.getKey(), rows(c.getValue().getAsJsonArray())));
                    tracks.put(bone.getKey(), channels);
                }
                m.anims.put(a.getKey(), new Anim(o.get("len").getAsFloat(), o.get("loop").getAsBoolean(), tracks));
            }
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo leer " + file, ex);
        }
        return m;
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    private static float[][] rows(JsonArray a) {
        float[][] f = new float[a.size()][];
        for (int i = 0; i < f.length; i++) f[i] = floats(a.get(i).getAsJsonArray());
        return f;
    }

    /** Fila de clave: tiempo, x, y, z, suave. */
    private static float[] sample(float[][] keys, float t) {
        if (t <= keys[0][0]) return new float[]{keys[0][1], keys[0][2], keys[0][3]};
        int last = keys.length - 1;
        if (t >= keys[last][0]) return new float[]{keys[last][1], keys[last][2], keys[last][3]};
        int i = 0;
        while (t > keys[i + 1][0]) i++;
        float[] a = keys[i], b = keys[i + 1];
        float k = (t - a[0]) / (b[0] - a[0]);
        float[] out = new float[3];
        for (int c = 0; c < 3; c++) {
            if (a[4] > 0 || b[4] > 0) {
                float p0 = keys[Math.max(i - 1, 0)][c + 1], p3 = keys[Math.min(i + 2, last)][c + 1];
                out[c] = Mth.catmullrom(k, p0, a[c + 1], b[c + 1], p3);
            } else {
                out[c] = Mth.lerp(k, a[c + 1], b[c + 1]);
            }
        }
        return out;
    }

    /**
     * Dibuja el modelo con la matriz actual (Y hacia arriba).
     *
     * @param extra  grados que se suman a la rotacion de un hueso, para gestos hechos por codigo
     * @param shade  brillo de 0 a 1
     * @param moveRoot si es false se ignora el desplazamiento animado del hueso "root"
     */
    void render(PoseStack pose, String anim, float time, Map<String, float[]> extra, float shade, boolean moveRoot) {
        Anim a = anim == null ? null : anims.get(anim);
        if (a != null) time = a.loop ? time % a.length : Math.min(time, a.length);
        Matrix4f[] global = new Matrix4f[bones.size()];
        for (int i = 0; i < global.length; i++) {
            Bone b = bones.get(i);
            float rx = b.rot[0], ry = b.rot[1], rz = b.rot[2], px = 0, py = 0, pz = 0;
            Map<String, float[][]> tracks = a == null ? null : a.tracks.get(b.name);
            if (tracks != null) {
                float[][] rot = tracks.get("rotation"), pos = tracks.get("position");
                if (rot != null) {
                    float[] r = sample(rot, time);
                    rx -= r[0];
                    ry -= r[1];
                    rz += r[2];
                }
                if (pos != null && (moveRoot || b.parent >= 0)) {
                    float[] p = sample(pos, time);
                    px = -p[0];
                    py = p[1];
                    pz = p[2];
                }
            }
            float[] add = extra.get(b.name);
            if (add != null) {
                rx += add[0];
                ry += add[1];
                rz += add[2];
            }
            Matrix4f local = new Matrix4f()
                    .translate(b.pivot[0] + px, b.pivot[1] + py, b.pivot[2] + pz)
                    .rotateZ(rz * Mth.DEG_TO_RAD).rotateY(ry * Mth.DEG_TO_RAD).rotateX(rx * Mth.DEG_TO_RAD)
                    .translate(-b.pivot[0], -b.pivot[1], -b.pivot[2]);
            global[i] = b.parent < 0 ? local : new Matrix4f(global[b.parent]).mul(local);
        }

        Matrix4f[] world = new Matrix4f[global.length];
        Matrix3f[] normals = new Matrix3f[global.length];
        for (int i = 0; i < global.length; i++) {
            world[i] = new Matrix4f(pose.last().pose()).mul(global[i]);
            normals[i] = new Matrix3f(world[i]);
        }

        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        Tesselator tes = Tesselator.getInstance();
        BufferBuilder buf = tes.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Vector3f n = new Vector3f();
        for (Quad q : quads) {
            normals[q.bone].transform(q.normal, n).normalize();
            // en pantalla la Y va hacia abajo, por eso se invierte
            float lit = Math.max(0F, n.x * LIGHT.x - n.y * LIGHT.y + n.z * LIGHT.z);
            float c = shade * (0.58F + 0.42F * lit);
            for (float[] v : q.v) {
                buf.vertex(world[q.bone], v[0], v[1], v[2]).uv(v[3], v[4]).color(c, c, c, 1F).endVertex();
            }
        }
        tes.end();
        RenderSystem.enableCull();
    }
}
