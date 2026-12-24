package com.navidad;

/** Los tipos de hoja de los avisos. El orden tambien es el de la textura gui/aviso/iconos.png. */
public enum NoticeType {
    ROJA("Hoja roja", "¡ALGO MALO!", 0xE5383F, 0xFF2B2B, 0xFF9C9C),
    VERDE("Hoja verde", "ANUNCIO", 0x45C552, 0x22C55E, 0xB4F5C0),
    CIAN("Hoja cian", "MISIÓN", 0x2BCBD8, 0x00C8D7, 0xAEF4FB),
    AZUL("Hoja azul", "DROP", 0x3F6FE4, 0x4A74FF, 0xAFC4FF),
    NARANJA("Hoja naranja", "CIUDAD NUEVA", 0xF78C1F, 0xFF7A00, 0xFFCB94),
    AMARILLA("Hoja amarilla", "MERCADER", 0xFAD43C, 0xF2B800, 0xFFEC99),
    MORADA("Hoja morada", "EVENTO", 0x9C58D8, 0xA64DFF, 0xDCBAFF),
    ROSA("Hoja rosa", "PREMIOS", 0xF47AB6, 0xFF4FA3, 0xFFC6E1),
    BLANCA("Hoja blanca", "REGLAS", 0xF6F3EC, 0xFFFFFF, 0xD6D6D6);

    public static final int MAX_TITLE = 60, MAX_TEXT = 256;

    public final String name, label;
    /** Color del papel, del titulo en el chat y del texto en el chat. */
    public final int paper, title, text;

    NoticeType(String name, String label, int paper, int title, int text) {
        this.name = name;
        this.label = label;
        this.paper = paper;
        this.title = title;
        this.text = text;
    }

    public static NoticeType byId(int id) {
        NoticeType[] all = values();
        return id >= 0 && id < all.length ? all[id] : VERDE;
    }
}
