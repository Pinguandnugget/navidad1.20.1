package com.navidad.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.navidad.Animated;
import com.navidad.NavidadMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dibuja un modelo de Blockbench (convertido a JSON) con sus propias animaciones. */
public class ElfModel<T extends Mob> extends EntityModel<T> {
    private record Bone(String name, int parent, float[] origin, float[] rot, List<float[]> quads) {}
    private record Key(float time, float x, float y, float z, boolean smooth) {}
    protected record Anim(float length, String loop, Map<String, Map<String, List<Key>>> bones) {}

    private final List<Bone> bones = new ArrayList<>();
    protected final Map<String, Anim> anims = new HashMap<>();
    protected Anim base, overlay;
    protected float baseTime, overlayTime, headX, headY;

    public ElfModel(String name) {
        super(RenderType::entityCutoutNoCull);
        ResourceLocation file = new ResourceLocation(NavidadMod.ID, "elfos/" + name + ".json");
        try (BufferedReader in = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            load(JsonParser.parseReader(in).getAsJsonObject());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("No se pudo leer " + file, e);
        }
    }

    private static float[] floats(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    private void load(JsonObject root) {
        for (JsonElement e : root.getAsJsonArray("bones")) {
            JsonObject b = e.getAsJsonObject();
            List<float[]> quads = new ArrayList<>();
            for (JsonElement q : b.getAsJsonArray("quads")) quads.add(floats(q.getAsJsonArray()));
            bones.add(new Bone(b.get("name").getAsString(), b.get("parent").getAsInt(),
                    floats(b.getAsJsonArray("origin")), floats(b.getAsJsonArray("rot")), quads));
        }
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("anims").entrySet()) {
            JsonObject a = entry.getValue().getAsJsonObject();
            Map<String, Map<String, List<Key>>> perBone = new HashMap<>();
            for (Map.Entry<String, JsonElement> bone : a.getAsJsonObject("bones").entrySet()) {
                Map<String, List<Key>> channels = new HashMap<>();
                for (Map.Entry<String, JsonElement> ch : bone.getValue().getAsJsonObject().entrySet()) {
                    List<Key> keys = new ArrayList<>();
                    for (JsonElement k : ch.getValue().getAsJsonArray()) {
                        float[] v = floats(k.getAsJsonArray());
                        keys.add(new Key(v[0], v[1], v[2], v[3], v[4] > 0));
                    }
                    channels.put(ch.getKey(), keys);
                }
                perBone.put(bone.getKey(), channels);
            }
            anims.put(entry.getKey(), new Anim(a.get("length").getAsFloat(), a.get("loop").getAsString(), perBone));
        }
    }

    @Override
    public void setupAnim(T e, float swing, float amount, float age, float yaw, float pitch) {
        float seconds = (age + e.getId() * 7) / 20F;
        headY = -yaw;
        headX = -pitch;
        String move = amount > 0.7F ? "run" : amount > 0.08F ? "walk" : "idle";
        base = anims.get(move);
        baseTime = move.equals("idle") ? seconds : swing / 8F;
        overlay = null;

        // el duende bueno se pone a trabajar de vez en cuando
        if (move.equals("idle") && anims.containsKey("work") && seconds % 20F > 16F) play("work", seconds % 20F - 16F);
        if (e instanceof Animated a && a.animId() != 0) {
            float t = (age - a.animStart()) / 20F;
            String name = switch (a.animId()) {
                case Animated.ATTACK -> (a.animStart() & 1) == 0 ? "attack" : "attack_double";
                case Animated.LAUGH -> "laugh";
                case Animated.WAVE -> "wave";
                case Animated.GREET -> "greet";
                default -> "offer";
            };
            Anim anim = anims.get(name);
            if (anim != null && t >= 0 && t < anim.length()) play(name, t);
        }
        if (e.hurtTime > 0) play("hurt", (10 - e.hurtTime) / 20F);
        if (e.deathTime > 0) play("death", e.deathTime / 20F);
    }

    protected void play(String name, float time) {
        Anim a = anims.get(name);
        if (a == null) return;
        overlay = a;
        overlayTime = time;
    }

    /** Devuelve {x, y, z} del canal o null si la animacion no mueve ese hueso. */
    protected static float[] sample(Anim a, float time, String bone, String channel) {
        if (a == null) return null;
        Map<String, List<Key>> channels = a.bones().get(bone);
        if (channels == null) return null;
        List<Key> k = channels.get(channel);
        if (k == null || k.isEmpty()) return null;
        float t = a.loop().equals("loop") ? time % a.length() : Math.min(time, a.length());
        int i = 0;
        while (i < k.size() - 1 && k.get(i + 1).time() <= t) i++;
        Key p1 = k.get(i);
        if (i == k.size() - 1 || t <= p1.time()) return new float[]{p1.x(), p1.y(), p1.z()};
        Key p2 = k.get(i + 1);
        float f = (t - p1.time()) / (p2.time() - p1.time());
        if (!p1.smooth() && !p2.smooth()) {
            return new float[]{Mth.lerp(f, p1.x(), p2.x()), Mth.lerp(f, p1.y(), p2.y()), Mth.lerp(f, p1.z(), p2.z())};
        }
        Key p0 = k.get(Math.max(0, i - 1)), p3 = k.get(Math.min(k.size() - 1, i + 2));
        return new float[]{spline(f, p0.x(), p1.x(), p2.x(), p3.x()),
                spline(f, p0.y(), p1.y(), p2.y(), p3.y()), spline(f, p0.z(), p1.z(), p2.z(), p3.z())};
    }

    private static float spline(float f, float a, float b, float c, float d) {
        return 0.5F * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f * f * f);
    }

    protected float[] pose(String bone, String channel) {
        float[] v = sample(overlay, overlayTime, bone, channel);
        if (v == null) v = sample(base, baseTime, bone, channel);
        if (v != null) return v;
        return channel.equals("scale") ? new float[]{1, 1, 1} : new float[3];
    }

    /** Huesos que se ven encendidos aunque sea de noche. */
    protected boolean glows(String bone) {
        return false;
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer out, int light, int overlayUv,
                               float red, float green, float blue, float alpha) {
        stack.pushPose();
        // deshace el volteo que aplica Minecraft: Blockbench usa Y hacia arriba
        stack.translate(0, 1.501F, 0);
        stack.scale(-1, -1, 1);
        draw(stack, out, -1, light, overlayUv, red, green, blue, alpha);
        stack.popPose();
    }

    private void draw(PoseStack stack, VertexConsumer out, int parent, int light, int overlayUv,
                      float red, float green, float blue, float alpha) {
        for (int i = 0; i < bones.size(); i++) {
            Bone b = bones.get(i);
            if (b.parent() != parent) continue;
            float[] s = pose(b.name(), "scale");
            if (s[0] == 0 && s[1] == 0 && s[2] == 0) continue; // efecto oculto
            float[] r = pose(b.name(), "rotation"), p = pose(b.name(), "position"), o = b.origin();
            float rx = b.rot()[0] - r[0], ry = b.rot()[1] - r[1], rz = b.rot()[2] + r[2];
            if (b.name().equals("head")) {
                rx += headX;
                ry += headY;
            }
            stack.pushPose();
            stack.translate((o[0] - p[0]) / 16F, (o[1] + p[1]) / 16F, (o[2] + p[2]) / 16F);
            stack.mulPose(Axis.ZP.rotationDegrees(rz));
            stack.mulPose(Axis.YP.rotationDegrees(ry));
            stack.mulPose(Axis.XP.rotationDegrees(rx));
            stack.scale(s[0], s[1], s[2]);
            stack.translate(-o[0] / 16F, -o[1] / 16F, -o[2] / 16F);
            int boneLight = glows(b.name()) ? 0xF000F0 : light;
            Matrix4f m = stack.last().pose();
            Matrix3f n = stack.last().normal();
            for (float[] q : b.quads()) {
                for (int v = 0; v < 4; v++) {
                    int at = 3 + v * 5;
                    out.vertex(m, q[at] / 16F, q[at + 1] / 16F, q[at + 2] / 16F)
                            .color(red, green, blue, alpha)
                            .uv(q[at + 3], q[at + 4])
                            .overlayCoords(overlayUv)
                            .uv2(boneLight)
                            .normal(n, q[0], q[1], q[2])
                            .endVertex();
                }
            }
            draw(stack, out, i, light, overlayUv, red, green, blue, alpha);
            stack.popPose();
        }
    }
}
