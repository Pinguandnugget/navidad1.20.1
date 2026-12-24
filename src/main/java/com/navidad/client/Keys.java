package com.navidad.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.navidad.NavidadMod;
import com.navidad.Net;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tecla N (se puede cambiar en Controles). El servidor revisa que seas admin. */
public class Keys {
    private static final KeyMapping MENU = new KeyMapping("key.navidad.menu", InputConstants.KEY_N, "key.categories.navidad");

    @Mod.EventBusSubscriber(modid = NavidadMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MENU);
        }
    }

    @Mod.EventBusSubscriber(modid = NavidadMod.ID, value = Dist.CLIENT)
    public static class Press {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
            while (MENU.consumeClick()) Net.ask();
        }
    }
}
