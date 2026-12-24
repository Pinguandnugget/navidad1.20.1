package com.navidad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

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
    // configuracion
    public int durationMin = 210;
    public int intervalMin = 6;
    public int giftsPerWave = 12;
    public int radius = 30;
    public boolean bossMobs = true;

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
        d.durationMin = t.getInt("duration");
        d.intervalMin = t.getInt("interval");
        d.giftsPerWave = t.getInt("gifts");
        d.radius = t.getInt("radius");
        d.bossMobs = t.getBoolean("bossMobs");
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
        t.putInt("duration", durationMin);
        t.putInt("interval", intervalMin);
        t.putInt("gifts", giftsPerWave);
        t.putInt("radius", radius);
        t.putBoolean("bossMobs", bossMobs);
        return t;
    }
}
