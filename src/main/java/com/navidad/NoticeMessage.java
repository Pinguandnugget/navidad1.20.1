package com.navidad;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Locale;

/** Como se ve el aviso en el chat (igual que un tellraw: sin nombre de jugador). */
public final class NoticeMessage {
    private NoticeMessage() {
    }

    /** En el texto, "|" es un salto de linea. */
    public static MutableComponent build(NoticeType type, String title, String text) {
        MutableComponent out = Component.literal("");
        if (!title.isBlank()) {
            out.append(Component.literal("✦ " + title.strip().toUpperCase(new Locale("es")) + " ✦")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(type.title)).withBold(true)));
        }
        if (!text.isBlank()) {
            if (!title.isBlank()) out.append("\n");
            out.append(Component.literal(text.strip().replaceAll("\\s*\\|\\s*", "\n"))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(type.text))));
        }
        return out;
    }
}
