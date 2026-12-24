package com.navidad.client;

import com.navidad.NavidadMod;
import com.navidad.Shop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ventana de intercambio navideña, solo para el elfo mercader. */
public class MercaderScreen extends MerchantScreen {
    private static final ResourceLocation FONDO =
            new ResourceLocation(NavidadMod.ID, "textures/gui/mercader.png");

    public MercaderScreen(MerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // La imagen mide 1024x512: se dibuja al doble de detalle sobre el espacio de 512x256
        graphics.blit(FONDO, leftPos, topPos, 0, 0.0F, 0.0F, imageWidth, imageHeight, 512, 256);
    }

    @Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
    public static class Cambio {
        @SubscribeEvent
        public static void alAbrir(ScreenEvent.Opening e) {
            if (e.getScreen() instanceof MerchantScreen s && !(s instanceof MercaderScreen)
                    && s.getTitle().getString().equals(Shop.TITLE)) {
                e.setNewScreen(new MercaderScreen(s.getMenu(),
                        Minecraft.getInstance().player.getInventory(), s.getTitle()));
            }
        }
    }
}
