package com.navidad;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class TotemItem extends Item {
    public enum Kind {
        ELFO_AYUDANTE("totem_elfo_ayudante", 1, false),
        ELFO_KRAMPUS("totem_elfo_krampus", 2, false),
        ELFO_MERCADO("totem_elfo_mercado", 1, false),
        SANTA("totem_santa", 1, true),
        SANTA_SACO("totem_santa_saco", 2, true),
        RODOLFO("totem_rodolfo", 2, false),
        RENO_ESCARCHA("totem_reno_escarcha", 1, false),
        SANTA_EN_RENO("totem_santa_en_reno", 2, false);

        public final String id;
        final int lines;
        /** Se activa desde cualquier casilla, no solo desde las manos. */
        final boolean fromInventory;

        Kind(String id, int lines, boolean fromInventory) {
            this.id = id;
            this.lines = lines;
            this.fromInventory = fromInventory;
        }
    }

    public final Kind kind;

    public TotemItem(Kind kind) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 0; i < kind.lines; i++) {
            tooltip.add(Component.translatable(getDescriptionId() + ".desc" + i).withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable(kind.fromInventory ? "totem.navidad.inventario" : "totem.navidad.mano")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
