package com.navidad.client;

import com.navidad.NavidadMod;
import com.navidad.TotemItem;
import com.navidad.Totems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Animacion del totem y aviso de proteccion arriba a la derecha. */
public class TotemClient {
    private static int shields;
    private static String owner = "";
    private static long flashUntil;

    public static void pop(int entityId, ItemStack totem) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (e == null) return;
        mc.particleEngine.createTrackingEmitter(e, ParticleTypes.TOTEM_OF_UNDYING, 30);
        mc.level.playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.TOTEM_USE, e.getSoundSource(), 1F, 1F, false);
        if (e == mc.player) mc.gameRenderer.displayItemActivation(totem);
    }

    public static void shields(int count, String from, boolean fresh) {
        shields = count;
        owner = from;
        if (fresh) flashUntil = System.currentTimeMillis() + 6000;
    }

    private static void draw(GuiGraphics g, int width) {
        Minecraft mc = Minecraft.getInstance();
        if (shields <= 0 || mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;
        Component title = Component.translatable("totem.navidad.hud", shields);
        Component from = Component.translatable("totem.navidad.hud_quien", owner);
        int w = Math.max(font.width(title), font.width(from)) + 30;
        int x = width - w - 4;
        // los iconos de efectos ocupan la esquina: el panel baja para no taparlos
        int y = mc.player.getActiveEffects().isEmpty() ? 4 : 56;
        boolean flash = System.currentTimeMillis() < flashUntil && System.currentTimeMillis() / 300 % 2 == 0;
        g.fill(x, y, x + w, y + 24, 0xA0000000);
        g.fill(x, y, x + 2, y + 24, flash ? 0xFFFFFFFF : 0xFFE0B040);
        g.renderItem(new ItemStack(Totems.TOTEMS.get(TotemItem.Kind.SANTA_EN_RENO).get()), x + 6, y + 4);
        g.drawString(font, title, x + 26, y + 3, flash ? 0xFFFFFF : 0xFFD84D);
        g.drawString(font, from, x + 26, y + 13, 0xCCCCCC);
    }

    @Mod.EventBusSubscriber(modid = NavidadMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Overlay {
        @SubscribeEvent
        public static void register(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("totem_escudo", (gui, g, partial, width, height) -> draw(g, width));
        }
    }

    @Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
    public static class Session {
        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
            shields = 0;
        }
    }
}
