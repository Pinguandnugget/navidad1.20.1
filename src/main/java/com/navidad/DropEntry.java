package com.navidad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public record DropEntry(ItemStack stack, int min, int max, double weight) {
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.put("item", stack.save(new CompoundTag()));
        t.putInt("min", min);
        t.putInt("max", max);
        t.putDouble("weight", weight);
        return t;
    }

    public static DropEntry load(CompoundTag t) {
        int min = Math.max(1, Math.min(640, t.getInt("min")));
        int max = Math.max(min, Math.min(640, t.getInt("max")));
        double w = t.getDouble("weight");
        return new DropEntry(ItemStack.of(t.getCompound("item")), min, max,
                Double.isFinite(w) ? Math.max(0, Math.min(10000, w)) : 0);
    }
}
