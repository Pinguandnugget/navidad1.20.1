package com.navidad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Estado del evento; sobrevive a reinicios del servidor. */
public class EventData extends SavedData {
    public static final int IDLE = 0, RUNNING = 1, BOSS = 2, SHOW = 3;

    public int phase = IDLE;
    public int elapsed;
    public int showTicks;
    public int wave;
    public BlockPos center = BlockPos.ZERO;
    public boolean givenN, givenZ;
    public int timeN, timeZ;
    /** Valores del menu de administrador. */
    private final Map<String, Double> values = new HashMap<>();
    public final List<DropEntry> drops = defaultDrops();

    public double get(String key) {
        Double v = values.get(key);
        if (v != null) return v;
        for (Settings.Def def : Settings.ALL) if (def.key().equals(key)) return def.value();
        throw new IllegalArgumentException(key);
    }

    public int getInt(String key) {
        return (int) Math.round(get(key));
    }

    private static List<DropEntry> defaultDrops() {
        List<DropEntry> list = new ArrayList<>();
        list.add(new DropEntry(new ItemStack(Items.GOLD_INGOT), 3, 8, 7.5));
        list.add(new DropEntry(new ItemStack(Items.IRON_INGOT), 4, 10, 7.5));
        list.add(new DropEntry(new ItemStack(Items.EMERALD), 2, 6, 7.5));
        list.add(new DropEntry(new ItemStack(Items.COPPER_INGOT), 6, 16, 7.5));
        list.add(new DropEntry(new ItemStack(Items.DIAMOND), 1, 3, 20));
        list.add(new DropEntry(new ItemStack(Items.NETHERITE_SCRAP), 1, 1, 10));
        return list;
    }

    /** Lo que se envia al menu. */
    public CompoundTag configTag() {
        CompoundTag t = new CompoundTag();
        CompoundTag v = new CompoundTag();
        for (Settings.Def def : Settings.ALL) v.putDouble(def.key(), get(def.key()));
        t.put("values", v);
        ListTag list = new ListTag();
        for (DropEntry d : drops) list.add(d.save());
        t.put("drops", list);
        return t;
    }

    public void applyConfig(CompoundTag t) {
        CompoundTag v = t.getCompound("values");
        for (Settings.Def def : Settings.ALL) {
            if (v.contains(def.key())) values.put(def.key(), def.clamp(v.getDouble(def.key())));
        }
        if (t.contains("drops")) {
            drops.clear();
            ListTag list = t.getList("drops", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(48, list.size()); i++) {
                DropEntry d = DropEntry.load(list.getCompound(i));
                if (!d.stack().isEmpty()) drops.add(d);
            }
        }
        setDirty();
    }
    /** 36 tradeos por 3 casillas (precio, precio 2, premio). */
    public final ItemStack[] trades = new ItemStack[108];

    public EventData() {
        java.util.Arrays.fill(trades, ItemStack.EMPTY);
    }

    public static EventData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(EventData::load, EventData::new, NavidadMod.ID);
    }

    public static EventData load(CompoundTag t) {
        EventData d = new EventData();
        d.phase = t.getInt("phase");
        d.elapsed = t.getInt("elapsed");
        d.showTicks = t.getInt("showTicks");
        d.wave = t.getInt("wave");
        d.center = BlockPos.of(t.getLong("center"));
        d.givenN = t.getBoolean("givenN");
        d.givenZ = t.getBoolean("givenZ");
        d.timeN = t.getInt("timeN");
        d.timeZ = t.getInt("timeZ");
        if (t.contains("config")) d.applyConfig(t.getCompound("config"));
        ListTag list = t.getList("trades", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            int slot = e.getInt("i");
            if (slot >= 0 && slot < d.trades.length) d.trades[slot] = ItemStack.of(e.getCompound("item"));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("phase", phase);
        t.putInt("elapsed", elapsed);
        t.putInt("showTicks", showTicks);
        t.putInt("wave", wave);
        t.putLong("center", center.asLong());
        t.putBoolean("givenN", givenN);
        t.putBoolean("givenZ", givenZ);
        t.putInt("timeN", timeN);
        t.putInt("timeZ", timeZ);
        t.put("config", configTag());
        ListTag list = new ListTag();
        for (int i = 0; i < trades.length; i++) {
            if (trades[i].isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("i", i);
            e.put("item", trades[i].save(new CompoundTag()));
            list.add(e);
        }
        t.put("trades", list);
        return t;
    }
}
