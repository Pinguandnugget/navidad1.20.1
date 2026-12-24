package com.navidad.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.navidad.NavidadMod;
import com.navidad.NoticeMessage;
import com.navidad.NoticeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * El regalo de los avisos. Solo se dibuja encima del HUD: no abre ninguna pantalla ni toca el
 * teclado o el raton, asi que el jugador sigue jugando con normalidad.
 */
@Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
public class NoticeHud {
    private record Notice(NoticeType type, String title, String text) {
    }

    private static final ArrayDeque<Notice> QUEUE = new ArrayDeque<>();
    private static Notice current;
    private static int age;
    private static SimpleSoundInstance drums;
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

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
        if (age < NoticeScene.ARRIVE && age % 4 == 0) sound(SoundEvents.SNOW_STEP, 1.5F, 0.8F);
        if (age == NoticeScene.OPEN) {
            sound(SoundEvents.CHEST_OPEN, 1.3F, 0.8F);
            sound(SoundEvents.PLAYER_LEVELUP, 1.6F, 0.35F);
        }
        if (age == NoticeScene.OPEN + 4 || age == NoticeScene.TREMBLE) sound(SoundEvents.BOOK_PAGE_TURN, 1F, 1F);
        if (age > NoticeScene.TREMBLE && age < NoticeScene.BOOM && age % 4 == 0) {
            sound(SoundEvents.BOOK_PAGE_TURN, 1.2F + (age - NoticeScene.TREMBLE) / 40F, 0.6F);
        }
        if (age == NoticeScene.BOOM) {
            sound(SoundEvents.FIREWORK_ROCKET_BLAST, 1F, 1F);
            sound(SoundEvents.GENERIC_EXPLODE, 1.6F, 0.25F);
            mc.gui.getChat().addMessage(NoticeMessage.build(current.type, current.title, current.text));
        }
        if (age >= NoticeScene.END) current = null;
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
        float time = age + e.getPartialTick();
        float s = Math.min(g.guiWidth() / 320F, g.guiHeight() / 240F);
        g.flush();
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(g.guiWidth() / 2F, g.guiHeight() / 2F, 1000); // muy delante, para el 3D
        pose.scale(s, s, 1);
        Matrix4f matrix = pose.last().pose();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        new NoticeScene((texture, mode, xyz, uv, rgba) -> draw(matrix, texture, mode, xyz, uv, rgba))
                .draw(time, current.type.paper, g.guiWidth() / 2F / s);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        pose.popPose();
    }

    private static void draw(Matrix4f matrix, String texture, NoticeScene.Mode mode, float[] xyz, float[] uv, float[] rgba) {
        boolean depth = mode == NoticeScene.Mode.SOLID || mode == NoticeScene.Mode.SHINE;
        if (depth) RenderSystem.enableDepthTest();
        else RenderSystem.disableDepthTest();
        RenderSystem.depthMask(mode == NoticeScene.Mode.SOLID);
        if (mode == NoticeScene.Mode.ADD || mode == NoticeScene.Mode.SHINE) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.setShaderTexture(0, TEXTURES.computeIfAbsent(texture,
                name -> new ResourceLocation(NavidadMod.ID, "textures/gui/aviso/" + name + ".png")));
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        for (int i = 0; i < 4; i++) {
            buffer.vertex(matrix, xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2])
                    .color(rgba[i * 4], rgba[i * 4 + 1], rgba[i * 4 + 2], rgba[i * 4 + 3])
                    .uv(uv[i * 2], uv[i * 2 + 1])
                    .endVertex();
        }
        BufferUploader.drawWithShader(buffer.end());
    }
}
