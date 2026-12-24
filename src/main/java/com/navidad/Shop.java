package com.navidad;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import net.minecraft.world.inventory.MerchantMenu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** Una tienda por jugador, para que varios puedan comerciar a la vez. */
public class Shop implements Merchant {
    public static final String TITLE = "Mercader navideño";
    private static final Set<Shop> OPEN = Collections.newSetFromMap(new WeakHashMap<>());

    private Player customer;
    private MerchantOffers offers;

    private Shop(Player customer, MerchantOffers offers) {
        this.customer = customer;
        this.offers = offers;
    }

    public static void open(ServerPlayer player) {
        MerchantOffers offers = new MerchantOffers();
        ItemStack[] t = EventData.get(player.serverLevel().getServer()).trades;
        for (int i = 0; i + 2 < t.length; i += 3) {
            ItemStack a = t[i], b = t[i + 1], out = t[i + 2];
            if (a.isEmpty()) {
                a = b;
                b = ItemStack.EMPTY;
            }
            if (a.isEmpty() || out.isEmpty()) continue;
            offers.add(new MerchantOffer(a.copy(), b.copy(), out.copy(), 9999, 0, 0.0F));
        }
        if (offers.isEmpty()) {
            player.sendSystemMessage(Component.literal("El mercader todavía no tiene nada a la venta."));
            return;
        }
        Shop shop = new Shop(player, offers);
        shop.openTradingScreen(player, Component.literal(TITLE), 1);
        OPEN.add(shop);
    }

    /** Reabre las tiendas abiertas para que muestren los tradeos nuevos. */
    public static void refresh() {
        List<ServerPlayer> buying = new ArrayList<>();
        for (Shop shop : OPEN) {
            if (shop.customer instanceof ServerPlayer p && p.containerMenu instanceof MerchantMenu) buying.add(p);
        }
        OPEN.clear();
        for (ServerPlayer p : buying) {
            p.closeContainer();
            open(p);
        }
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        customer = player;
    }

    @Override
    public Player getTradingPlayer() {
        return customer;
    }

    @Override
    public MerchantOffers getOffers() {
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers newOffers) {
        offers = newOffers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    public boolean isClientSide() {
        return false;
    }
}
