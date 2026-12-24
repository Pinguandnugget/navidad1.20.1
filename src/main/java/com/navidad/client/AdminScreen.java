package com.navidad.client;

import com.navidad.DropEntry;
import com.navidad.NavidadMod;
import com.navidad.Net;
import com.navidad.NoticeMessage;
import com.navidad.NoticeType;
import com.navidad.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminScreen extends Screen {
    private static final String[] TABS = {"evento", "jefe", "duendes", "mobs", "premios", "drops", "tradeos", "avisos"};
    private static final String[] TITLES = {"Evento", "Jefe", "Duendes", "Mobs", "Premios", "Drops", "Tradeos", "Avisos"};
    private static final int PER_PAGE = 6;
    private static String tab = "evento";
    // se conservan al cerrar el menu
    private static NoticeType noticeType = NoticeType.VERDE;
    private static String noticeTitle = "", noticeText = "";

    private static class Row {
        ItemStack stack;
        String id, min, max, weight;

        Row(ItemStack stack, int min, int max, double weight) {
            this.stack = stack;
            this.id = stack.isEmpty() ? "" : String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            this.min = String.valueOf(min);
            this.max = String.valueOf(max);
            this.weight = number(weight);
        }
    }

    private final Map<String, String> values = new HashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private int page;
    private String error = "";

    private AdminScreen(CompoundTag config) {
        super(Component.literal("Evento de Navidad"));
        CompoundTag v = config.getCompound("values");
        for (Settings.Def def : Settings.ALL) values.put(def.key(), number(v.getDouble(def.key())));
        ListTag list = config.getList("drops", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            DropEntry d = DropEntry.load(list.getCompound(i));
            rows.add(new Row(d.stack(), d.min(), d.max(), d.weight()));
        }
    }

    public static void open(CompoundTag config) {
        Minecraft.getInstance().setScreen(new AdminScreen(config));
    }

    private static String number(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private static double parse(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private List<Settings.Def> defs() {
        return Settings.ALL.stream().filter(d -> d.tab().equals(tab)).toList();
    }

    private int left() {
        return width / 2 - 155;
    }

    private void button(String text, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, 18).build());
    }

    private EditBox box(int x, int y, int w, String value, java.util.function.Consumer<String> save) {
        EditBox e = new EditBox(font, x, y, w, 16, Component.empty());
        e.setMaxLength(80);
        e.setValue(value);
        e.setResponder(save);
        return addRenderableWidget(e);
    }

    private void command(String command) {
        if (minecraft == null || minecraft.player == null) return;
        onClose();
        minecraft.player.connection.sendCommand(command);
    }

    @Override
    protected void init() {
        int x = left();
        int tabWidth = Math.min(44, (width - 4) / TABS.length);
        int tabStart = width / 2 - tabWidth * TABS.length / 2;
        for (int i = 0; i < TABS.length; i++) {
            String id = TABS[i];
            button((tab.equals(id) ? "§e" : "") + TITLES[i], tabStart + i * tabWidth, 16, tabWidth, () -> {
                tab = id;
                error = "";
                rebuildWidgets();
            });
        }

        List<Settings.Def> list = defs();
        for (int i = 0; i < list.size(); i++) {
            Settings.Def def = list.get(i);
            box(x + 220, 40 + i * 17, 70, values.get(def.key()), s -> values.put(def.key(), s));
        }

        if (tab.equals("drops")) initDrops(x);
        if (tab.equals("avisos")) initNotices(x);
        if (tab.equals("tradeos")) {
            for (int i = 1; i <= 3; i++) {
                int n = i;
                button("Editar tradeos, página " + i, x + 55, 40 + i * 22, 200, () -> {
                    if (accept()) minecraft.player.connection.sendCommand("navidad mercader editar " + n);
                });
            }
            button("Poner mercader aquí", x + 55, 136, 98, () -> command("navidad mercader poner"));
            button("Quitar cercano", x + 157, 136, 98, () -> command("navidad mercader quitar"));
        }
        if (tab.equals("duendes")) {
            button("Poner duende bueno", x, 176, 150, () -> command("navidad duende poner"));
            button("Quitar cercano", x + 160, 176, 150, () -> command("navidad duende quitar"));
        }
        if (tab.equals("evento")) {
            String[][] actions = {{"Iniciar", "iniciar"}, {"Detener", "detener"}, {"Oleada", "oleada"},
                    {"Jefe", "jefe"}, {"Show", "show"}, {"Tickets 0", "reiniciar_tickets"}};
            for (int i = 0; i < actions.length; i++) {
                String cmd = actions[i][1];
                button(actions[i][0], x + i * 52, 195, 50, () -> command("navidad " + cmd));
            }
        }

        button("§aAceptar", width / 2 - 104, height - 22, 100, () -> {
            if (accept()) onClose();
        });
        button("Cancelar", width / 2 + 4, height - 22, 100, this::onClose);
    }

    private void initDrops(int x) {
        int pages = Math.max(1, (rows.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < rows.size(); i++) {
            Row row = rows.get(page * PER_PAGE + i);
            int y = 52 + i * 19;
            box(x + 20, y, 140, row.id, s -> {
                if (s.equals(row.id)) return;
                row.id = s;
                ResourceLocation key = ResourceLocation.tryParse(s);
                row.stack = key != null && ForgeRegistries.ITEMS.containsKey(key)
                        ? new ItemStack(ForgeRegistries.ITEMS.getValue(key)) : ItemStack.EMPTY;
            });
            box(x + 164, y, 28, row.min, s -> row.min = s);
            box(x + 196, y, 28, row.max, s -> row.max = s);
            box(x + 228, y, 34, row.weight, s -> row.weight = s);
            button("X", x + 294, y - 1, 16, () -> {
                rows.remove(row);
                rebuildWidgets();
            });
        }
        button("<", x, 170, 20, () -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        });
        button(">", x + 24, 170, 20, () -> {
            page = Math.min(pages - 1, page + 1);
            rebuildWidgets();
        });
        button("+ Objeto en mano", x + 70, 170, 120, () -> {
            ItemStack held = minecraft.player.getMainHandItem();
            if (!held.isEmpty()) addRow(held.copyWithCount(1));
        });
        button("+ Fila vacía", x + 196, 170, 114, () -> addRow(ItemStack.EMPTY));
    }

    private void initNotices(int x) {
        for (NoticeType type : NoticeType.values()) {
            button("", x + 2 + type.ordinal() * 34, 51, 32, () -> noticeType = type);
        }
        field(x, 100, NoticeType.MAX_TITLE, noticeTitle, s -> noticeTitle = s);
        field(x, 130, NoticeType.MAX_TEXT, noticeText, s -> noticeText = s);
        button("Vista previa (solo yo)", x, 194, 150, () -> {
            if (!noticeReady()) return;
            onClose();
            NoticeHud.add(noticeType, noticeTitle, noticeText);
        });
        button("§eEnviar a todos", x + 160, 194, 150, () -> {
            if (!noticeReady()) return;
            onClose();
            Net.sendNotice(noticeType, noticeTitle, noticeText);
        });
    }

    private void field(int x, int y, int max, String value, java.util.function.Consumer<String> save) {
        EditBox e = new EditBox(font, x, y, 310, 16, Component.empty());
        e.setMaxLength(max);
        e.setValue(value);
        e.setResponder(save);
        addRenderableWidget(e);
    }

    private boolean noticeReady() {
        if (noticeTitle.isBlank() && noticeText.isBlank()) {
            error = "Escribe un título o un texto";
            return false;
        }
        error = "";
        return true;
    }

    /** Colores elegibles y como quedara el mensaje en el chat. */
    private void renderNotices(GuiGraphics g, int x) {
        ResourceLocation icons = new ResourceLocation(NavidadMod.ID, "textures/gui/aviso/iconos.png");
        for (NoticeType type : NoticeType.values()) {
            int bx = x + 2 + type.ordinal() * 34;
            if (type == noticeType) g.fill(bx - 1, 50, bx + 33, 70, 0xFFFFFFFF);
            g.fill(bx + 1, 52, bx + 31, 68, 0xFF000000 | type.paper);
            g.blit(icons, bx + 8, 52, type.ordinal() * 16, 0, 16, 16, 144, 16);
        }
        g.drawString(font, "Color de la hoja", x, 40, 0xAAAAAA);
        g.drawCenteredString(font, noticeType.name + ": " + noticeType.label, width / 2, 75, noticeType.title);
        g.drawString(font, "Título", x, 89, 0xAAAAAA);
        g.drawString(font, "Texto (usa | para saltar de línea)", x, 120, 0xAAAAAA);
        g.fill(x, 150, x + 310, 191, 0x90000000);
        var lines = font.split(NoticeMessage.build(noticeType, noticeTitle, noticeText), 302);
        for (int i = 0; i < Math.min(4, lines.size()); i++) {
            g.drawString(font, lines.get(i), x + 4, 152 + i * 10, 0xFFFFFF);
        }
    }

    private void addRow(ItemStack stack) {
        if (rows.size() >= 48) return;
        rows.add(new Row(stack, 1, 1, 5));
        page = (rows.size() - 1) / PER_PAGE;
        rebuildWidgets();
    }

    /** Envia todo al servidor. Devuelve false si hay algo mal escrito. */
    private boolean accept() {
        CompoundTag config = new CompoundTag();
        CompoundTag v = new CompoundTag();
        for (Settings.Def def : Settings.ALL) {
            double n = parse(values.get(def.key()), Double.NaN);
            if (Double.isNaN(n)) {
                error = "Número no válido: " + def.label();
                return false;
            }
            v.putDouble(def.key(), n);
        }
        config.put("values", v);
        ListTag list = new ListTag();
        for (Row row : rows) {
            if (row.stack.isEmpty()) {
                error = "Objeto no válido en Drops: " + row.id;
                return false;
            }
            int min = (int) parse(row.min, 1);
            list.add(new DropEntry(row.stack, min, (int) parse(row.max, min), parse(row.weight, 0)).save());
        }
        config.put("drops", list);
        Net.save(config);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int x = left();
        g.drawCenteredString(font, title, width / 2, 4, 0xFFD84D);
        List<Settings.Def> list = defs();
        for (int i = 0; i < list.size(); i++) {
            g.drawString(font, list.get(i).label(), x, 44 + i * 17, 0xFFFFFF);
        }
        if (tab.equals("drops")) {
            g.drawString(font, "Objeto (id)", x + 20, 41, 0xAAAAAA);
            g.drawString(font, "Mín", x + 164, 41, 0xAAAAAA);
            g.drawString(font, "Máx", x + 196, 41, 0xAAAAAA);
            g.drawString(font, "Peso", x + 228, 41, 0xAAAAAA);
            g.drawString(font, "%", x + 270, 41, 0xAAAAAA);
            double total = parse(values.get("peso_mobs"), 0);
            for (Row row : rows) total += parse(row.weight, 0);
            for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < rows.size(); i++) {
                Row row = rows.get(page * PER_PAGE + i);
                g.renderItem(row.stack, x, 52 + i * 19);
                double pct = total > 0 ? parse(row.weight, 0) * 100 / total : 0;
                g.drawString(font, String.format(Locale.ROOT, "%.1f", pct), x + 266, 56 + i * 19, 0x55FF55);
            }
            double mob = total > 0 ? parse(values.get("peso_mobs"), 0) * 100 / total : 0;
            g.drawCenteredString(font, String.format(Locale.ROOT, "Sale un mob: %.1f%% (peso en Premios)", mob),
                    width / 2, 194, 0xFF8888);
        }
        if (tab.equals("tradeos")) {
            g.drawCenteredString(font, "Precio + precio 2 (opcional) -> premio", width / 2, 42, 0xAAAAAA);
        }
        if (!error.isEmpty()) g.drawCenteredString(font, error, width / 2, height - 34, 0xFF5555);
        super.render(g, mouseX, mouseY, partial);
        if (tab.equals("avisos")) renderNotices(g, x);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
