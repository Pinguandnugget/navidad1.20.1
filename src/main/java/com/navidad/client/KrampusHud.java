package com.navidad.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.navidad.NavidadMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La barra de jefe propia de Krampus y su musica. */
@Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
public class KrampusHud {
    private static final ResourceLocation BACK = texture("barra_fondo");
    private static final ResourceLocation FILL = texture("barra_vida");
    private static final ResourceLocation FLAMES = texture("barra_llamas");
    private static final ResourceLocation ICON = texture("barra_icono");
    // medidas de las texturas (ver tools/barra.py)
    private static final int WIDTH = 256, HEIGHT = 48, FILL_FROM = 6, FILL_TO = 222;

    private static SoundInstance song;
    private static int songTicks;
    private static int retry;

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(NavidadMod.ID, "textures/gui/" + name + ".png");
    }

    // ---------- barra ----------
    @SubscribeEvent
    public static void bar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (!e.getBossEvent().getName().getString().equals("KRAMPUS")) return;
        e.setCanceled(true);
        GuiGraphics g = e.getGuiGraphics();
        float life = Mth.clamp(e.getBossEvent().getProgress(), 0, 1);
        int filled = life <= 0 ? 0 : FILL_FROM + Math.max(1, Math.round((FILL_TO - FILL_FROM) * life));
        float scale = Math.min(1F, (g.guiWidth() - 16) / (float) WIDTH);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate((g.guiWidth() - WIDTH * scale) / 2F, e.getY() - 10, 0);
        pose.scale(scale, scale, 1);
        RenderSystem.enableBlend();
        g.blit(BACK, 0, 0, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        g.blit(FILL, 0, 0, 0, 0, filled, HEIGHT, WIDTH, HEIGHT);
        int frame = (int) (System.currentTimeMillis() / 110 % 4);
        g.blit(FLAMES, 0, 0, 0, frame * HEIGHT, filled, HEIGHT, WIDTH, HEIGHT * 4);
        g.blit(ICON, 0, 0, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        pose.popPose();
        e.setIncrement((int) (HEIGHT * scale));
    }

    // ---------- musica ----------
    public static void music(boolean on) {
        songTicks = on ? 60 : 0; // si el servidor deja de avisar, se corta sola
    }

    private static void stopSong() {
        if (song != null) Minecraft.getInstance().getSoundManager().stop(song);
        song = null;
        retry = 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (songTicks > 0) songTicks--;
        if (retry > 0) retry--;
        if (songTicks <= 0 || mc.level == null) {
            stopSong();
            return;
        }
        mc.getMusicManager().stopPlaying(); // sin la musica de Minecraft por encima
        if (retry > 0 || song != null && mc.getSoundManager().isActive(song)) return;
        song = new SimpleSoundInstance(new ResourceLocation(NavidadMod.ID, "krampus_musica"), SoundSource.RECORDS,
                1F, 1F, SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        mc.getSoundManager().play(song);
        retry = 40;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        songTicks = 0;
        stopSong();
    }
}
