package com.navidad;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pone regalos dentro de las casas de las aldeas de CTOV cuando un jugador se acerca. */
public final class GiftHouses {
    /** Etiqueta de los regalos de casa: la lluvia del evento no los borra ni los cuenta. */
    public static final String TAG = "nav_casa";
    private static final int RADIUS = 8; // chunks

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 40 != 0) return;
        ServerLevel level = event.getServer().overworld();
        if (level.players().isEmpty()) return;
        Done done = level.getDataStorage().computeIfAbsent(Done::load, Done::new, "navidad_casas");
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(center.x + x, center.z + z);
                    if (chunk == null) continue;
                    for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
                        ResourceLocation id = registry.getKey(e.getKey());
                        if (id == null || !id.getNamespace().equals("ctov") || !id.getPath().contains("village")) continue;
                        if (!e.getValue().isValid()) continue;
                        for (StructurePiece piece : e.getValue().getPieces()) visit(level, done, piece);
                    }
                }
            }
        }
    }

    private static void visit(ServerLevel level, Done done, StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece pool)) return;
        String element = pool.getElement().toString();
        if (!element.contains("ctov:village/") || !element.contains("/house/")) return;
        BoundingBox box = piece.getBoundingBox();
        long key = box.getCenter().asLong();
        if (done.houses.contains(key) || !loaded(level, box)) return;

        done.houses.add(key);
        done.setDirty();
        if (level.random.nextFloat() * 100 >= EventData.get(level.getServer()).get("casa_prob")) return;
        place(level, box);
    }

    private static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                BlockPos p = new BlockPos(x << 4, box.minY(), z << 4);
                if (!level.isPositionEntityTicking(p) || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
            }
        }
        return true;
    }

    /** Busca suelo firme y con techo, en la planta mas baja que tenga sitio. */
    private static void place(ServerLevel level, BoundingBox box) {
        GiftEntity gift = NavidadMod.GIFT.get().create(level);
        if (gift == null) return;
        gift.setVariant(level.random.nextInt(6));
        for (int y = box.minY(); y <= box.maxY(); y++) {
            List<BlockPos> free = new ArrayList<>();
            for (int x = box.minX() + 1; x < box.maxX(); x++) {
                for (int z = box.minZ() + 1; z < box.maxZ(); z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
                    if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                    if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= y + 2) continue; // a la intemperie
                    gift.setPos(x + 0.5, y, z + 0.5);
                    if (level.noCollision(gift)) free.add(p);
                }
            }
            if (free.isEmpty()) continue;
            BlockPos p = free.get(level.random.nextInt(free.size()));
            gift.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            gift.addTag(TAG);
            level.addFreshEntity(gift);
            return;
        }
    }

    /** Casas ya revisadas, para que un regalo abierto no vuelva a salir. */
    private static final class Done extends SavedData {
        final Set<Long> houses = new HashSet<>();

        static Done load(CompoundTag t) {
            Done d = new Done();
            for (long l : t.getLongArray("casas")) d.houses.add(l);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putLongArray("casas", houses.stream().mapToLong(Long::longValue).toArray());
            return t;
        }
    }

    private GiftHouses() {
    }
}
