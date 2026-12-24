package com.navidad.client;

import com.navidad.Krampus;
import com.navidad.NavidadMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** El baston de Krampus: ambiente rojo y distorsionado, y el tiron hacia el. */
@Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
public class KrampusFx {
    private static final double RANGE = 36;
    private static Krampus source;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        source = null;
        LocalPlayer p = mc.player;
        if (mc.level == null || p == null || mc.isPaused()) return;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof Krampus k && k.isAlive() && k.action() == Krampus.CHARGE
                    && k.distanceToSqr(p) < RANGE * RANGE) {
                source = k;
                break;
            }
        }
        if (source == null || p.isCreative() || p.isSpectator() || p.isPassenger()) return;
        int age = source.actionAge();
        if (age < Krampus.CHARGE_FROM || age >= Krampus.CHARGE_TO) return;
        Vec3 to = source.position().subtract(p.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 9) return;
        // al principio se puede resistir corriendo, al final ya no
        double force = 0.07 + 0.08 * (age - Krampus.CHARGE_FROM) / (Krampus.CHARGE_TO - Krampus.CHARGE_FROM);
        if (!p.onGround()) force *= 0.25;
        p.setDeltaMovement(p.getDeltaMovement().add(to.normalize().scale(force)));
    }

    /** De 0 a 1 segun lo fuerte que se nota el efecto. */
    private static float strength(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (source == null || p == null || !source.isAlive() || source.action() != Krampus.CHARGE) return 0;
        float age = source.actionAge() + partial;
        float in = Mth.clamp((age - 8) / 50F, 0, 1);
        float out = Mth.clamp((Krampus.CHARGE_END - age) / 24F, 0, 1);
        float near = Mth.clamp((float) ((RANGE - source.distanceTo(p)) / 12), 0, 1);
        return in * out * near;
    }

    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post e) {
        float s = strength(e.getPartialTick());
        if (s <= 0) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float time = source.actionAge() + e.getPartialTick();
        float beat = 0.8F + 0.2F * Mth.sin(time * 0.45F);
        g.fill(0, 0, w, h, color(s * beat * 0.28F, 0xB00000));
        int edge = color(s * beat * 0.85F, 0x500000);
        g.fillGradient(0, 0, w, h / 3, edge, 0x00500000);
        g.fillGradient(0, h - h / 3, w, h, 0x00500000, edge);
        // franjas que se mueven, como si la vista se rompiera
        for (int i = 0; i < 6; i++) {
            int y = Math.floorMod((int) (time * (7 + i * 3)) + i * 97, Math.max(1, h));
            g.fill(0, y, w, y + 1 + i % 3, color(s * 0.22F, 0xFF2020));
        }
    }

    private static int color(float alpha, int rgb) {
        return (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb;
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        float s = strength((float) e.getPartialTick());
        if (s <= 0) return;
        float time = source.actionAge() + (float) e.getPartialTick();
        e.setRoll(e.getRoll() + Mth.sin(time * 0.3F) * 3.5F * s);
        e.setPitch(e.getPitch() + Mth.sin(time * 1.9F) * 0.6F * s);
        e.setYaw(e.getYaw() + Mth.cos(time * 2.3F) * 0.6F * s);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        float s = strength((float) e.getPartialTick());
        if (s <= 0) return;
        float time = source.actionAge() + (float) e.getPartialTick();
        e.setFOV(e.getFOV() * (1 + Mth.sin(time * 0.35F) * 0.06 * s));
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor e) {
        float s = strength((float) e.getPartialTick());
        if (s <= 0) return;
        e.setRed(Mth.lerp(s, e.getRed(), 0.45F));
        e.setGreen(Mth.lerp(s, e.getGreen(), 0.0F));
        e.setBlue(Mth.lerp(s, e.getBlue(), 0.0F));
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog e) {
        float s = strength((float) e.getPartialTick());
        if (s <= 0) return;
        e.setNearPlaneDistance(Mth.lerp(s, e.getNearPlaneDistance(), 4F));
        e.setFarPlaneDistance(Mth.lerp(s, e.getFarPlaneDistance(), 48F));
        e.setCanceled(true);
    }
}
