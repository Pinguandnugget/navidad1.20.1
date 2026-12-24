package com.navidad;

import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Cofre de "objetos fantasma": al hacer clic se copia lo que llevas, sin gastarlo.
 * Cada fila tiene dos tradeos: precio, precio 2 (opcional), flecha, premio.
 */
public class TradeEditor extends ChestMenu {
    public static final int PAGES = 3;
    private static final int[] COLUMNS = {0, 1, 3, 5, 6, 8};
    private final SimpleContainer grid;
    private final int page;

    private TradeEditor(int id, Inventory inv, SimpleContainer grid, int page) {
        super(MenuType.GENERIC_9x6, id, inv, grid, 6);
        this.grid = grid;
        this.page = page;
    }

    public static void open(ServerPlayer player, int page) {
        ItemStack[] trades = EventData.get(player.serverLevel().getServer()).trades;
        SimpleContainer grid = new SimpleContainer(54);
        for (int row = 0; row < 6; row++) {
            for (int c = 0; c < 9; c++) {
                if (c == 4 && row >= 4) {
                    ItemStack button = new ItemStack(row == 5 ? Items.LIME_CONCRETE : Items.RED_CONCRETE);
                    button.setHoverName(Component.literal(row == 5 ? "§a§lACEPTAR" : "§c§lCANCELAR"));
                    grid.setItem(row * 9 + c, button);
                } else if (c == 2 || c == 4 || c == 7) {
                    ItemStack pane = new ItemStack(c == 4 ? Items.BLACK_STAINED_GLASS_PANE : Items.LIME_STAINED_GLASS_PANE);
                    pane.setHoverName(Component.literal(c == 4 ? " " : "->"));
                    grid.setItem(row * 9 + c, pane);
                }
            }
            for (int k = 0; k < COLUMNS.length; k++) {
                grid.setItem(row * 9 + COLUMNS[k], trades[page * 36 + row * 6 + k].copy());
            }
        }
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new TradeEditor(id, inv, grid, page),
                Component.literal("Tradeos " + (page + 1) + "/" + PAGES)));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot < 0 || slot >= 54) {
            super.clicked(slot, button, type, player);
            return;
        }
        int column = slot % 9;
        if (player instanceof ServerPlayer sp && type == ClickType.PICKUP && (slot == 49 || slot == 40)) {
            if (slot == 49) save(sp);
            // cerrar despues de terminar de procesar el clic
            sp.server.tell(new TickTask(sp.server.getTickCount(), () -> {
                sp.closeContainer();
                Net.openMenu(sp);
            }));
            return;
        }
        if (column == 2 || column == 4 || column == 7 || type != ClickType.PICKUP) return;
        ItemStack held = getCarried();
        ItemStack now = grid.getItem(slot);
        if (!held.isEmpty()) {
            // izquierdo: copia la pila; derecho: suma de 1 en 1
            if (button == 0) grid.setItem(slot, held.copy());
            else if (ItemStack.isSameItemSameTags(held, now)) {
                ItemStack more = now.copy();
                more.setCount(Math.min(more.getMaxStackSize(), more.getCount() + 1));
                grid.setItem(slot, more);
            } else {
                grid.setItem(slot, held.copyWithCount(1));
            }
        } else if (button == 0) {
            grid.setItem(slot, ItemStack.EMPTY);
        } else {
            ItemStack less = now.copy();
            less.shrink(1);
            grid.setItem(slot, less);
        }
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != grid;
    }

    private void save(ServerPlayer sp) {
        EventData data = EventData.get(sp.server);
        for (int row = 0; row < 6; row++) {
            for (int k = 0; k < COLUMNS.length; k++) {
                data.trades[page * 36 + row * 6 + k] = grid.getItem(row * 9 + COLUMNS[k]).copy();
            }
        }
        data.setDirty();
        Shop.refresh();
        sp.sendSystemMessage(Component.literal("§aTradeos guardados: el mercader ya los tiene"));
    }
}
