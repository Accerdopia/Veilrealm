package com.veilrealms.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.item.VeilMapItem;
import com.veilrealms.map.MapMarks;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
 * Remembers all land its player saw while carrying a Veil Map, one picture for 256 x 256 blocks, and the places on it.
 * It lies in the folder of the world, or for a server in the folder of the game.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class ExploredMap {
    static final int TILE = 256;
    private static final int REACH = 10, CAVE_REACH = 5, KEPT = 96, SAVE_EVERY = 600, AGAIN = 400, CAVE_AGAIN = 60;
    private static final Logger LOG = LogUtils.getLogger();

    static final class Tile {
        private final int[] ink;
        private final int x, z;
        /** Not yet written to the disk; not yet in the picture on the screen. */
        private boolean unsaved, changed = true;
        @Nullable
        private DynamicTexture picture;
        private long used;

        Tile(int x, int z, int[] ink) {
            this.x = x;
            this.z = z;
            this.ink = ink;
        }

        /** The picture of this land, up to date. */
        ResourceLocation picture() {
            ResourceLocation id = Veilrealms.id("dynamic/explored/" + x + "_" + z);
            if (picture == null) {
                Minecraft.getInstance().getTextureManager().register(id, picture = new DynamicTexture(TILE, TILE, false));
                changed = true;
            }
            if (changed) {
                fill(picture.getPixels(), ink);
                picture.upload();
                changed = false;
            }
            return id;
        }
    }

    private static final Map<Long, Tile> TILES = new HashMap<>();
    /** Land of which there is no file. */
    private static final Set<Long> EMPTY = new HashSet<>();
    private static final Map<Long, Long> SEEN = new HashMap<>();
    /** What the disk has not finished writing. */
    private static final Map<Path, int[]> WRITING = new ConcurrentHashMap<>();
    private static final List<int[]> AROUND = new ArrayList<>();
    private static final List<MapMarks.Mark> PLACES = new ArrayList<>();
    private static CompletableFuture<Void> disk = CompletableFuture.completedFuture(null);
    private static boolean newPlaces;
    private static int cursor;
    private static long clock;
    @Nullable
    private static ClientLevel world;
    private static Path folder;

    static {
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) if (x * x + z * z < REACH * REACH) AROUND.add(new int[] {x, z});
        AROUND.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
    }

    static List<MapMarks.Mark> places() {
        return PLACES;
    }

    /** The land with this number, or null if nobody was there. Reads it from the disk if that is allowed now. */
    @Nullable
    static Tile tile(int x, int z, boolean read) {
        long key = ChunkPos.asLong(x, z);
        Tile tile = TILES.get(key);
        if (tile == null) {
            if (!read || folder == null || EMPTY.contains(key)) return null;
            int[] ink = read(file(x, z));
            if (ink == null) {
                EMPTY.add(key);
                return null;
            }
            TILES.put(key, tile = new Tile(x, z, ink));
        }
        tile.used = clock;
        return tile;
    }

    static boolean isKnown(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        return TILES.containsKey(key) || EMPTY.contains(key);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            leave();
            if (mc.level != null && mc.player != null) enter(mc);
        }
        if (world == null || mc.player == null || mc.isPaused()) return;
        clock++;
        if (VeilMapItem.carries(mc.player)) {
            explore(mc.player);
            if (clock % 20 == 0) learn();
        }
        if (clock % SAVE_EVERY == 0) save();
        if (TILES.size() > KEPT) forget();
    }

    private static void enter(Minecraft mc) {
        world = mc.level;
        var server = mc.getSingleplayerServer();
        var address = mc.getCurrentServer();
        Path home = server != null ? server.getWorldPath(LevelResource.ROOT).normalize().resolve("veilrealms_map")
                : mc.gameDirectory.toPath().resolve("veilrealms_maps").resolve(address == null ? "server" : address.ip.replaceAll("[^A-Za-z0-9.-]", "_"));
        folder = home.resolve(world.dimension().location().toString().replaceAll("[^A-Za-z0-9.-]", "_"));
        Path list = folder.resolve("places.txt");
        if (Files.exists(list)) try {
            for (String line : Files.readAllLines(list)) {
                String[] p = line.split(" ");
                if (p.length == 4) PLACES.add(new MapMarks.Mark(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Boolean.parseBoolean(p[3])));
            }
        } catch (IOException | NumberFormatException e) {
            LOG.warn("Cannot read {}", list, e);
        }
    }

    private static void leave() {
        if (world == null) return;
        save();
        closePictures();
        TILES.clear();
        EMPTY.clear();
        SEEN.clear();
        PLACES.clear();
        cursor = 0;
        world = null;
        folder = null;
    }

    @SubscribeEvent
    static void onLogOut(ClientPlayerNetworkEvent.LoggingOut event) {
        leave();
    }

    /** Two chunks in a tick: those not seen for the longest, beginning with the nearest. */
    private static void explore(LocalPlayer player) {
        boolean cave = world.dimensionType().hasCeiling();
        int reach = cave ? CAVE_REACH : REACH, left = cave ? 1 : 2, eye = Mth.floor(player.getEyeY());
        ChunkPos middle = player.chunkPosition();
        for (int tries = 0; tries < 48 && left > 0; tries++) {
            int[] o = AROUND.get(cursor);
            cursor = (cursor + 1) % AROUND.size();
            if (o[0] * o[0] + o[1] * o[1] >= reach * reach) {
                cursor = 0;
                continue;
            }
            int x = middle.x + o[0], z = middle.z + o[1];
            Long last = SEEN.get(ChunkPos.asLong(x, z));
            if (last != null && clock - last < (cave ? CAVE_AGAIN : AGAIN)) continue;
            LevelChunk chunk = world.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
            if (chunk == null) continue;
            SEEN.put(ChunkPos.asLong(x, z), clock);
            draw(chunk, world.getChunkSource().getChunk(x, z - 1, ChunkStatus.FULL, false), cave, eye);
            left--;
        }
        if (SEEN.size() > 4000) SEEN.clear();
    }

    private static void draw(LevelChunk chunk, @Nullable LevelChunk northern, boolean cave, int eye) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ(), tx = Math.floorDiv(x0, TILE), tz = Math.floorDiv(z0, TILE);
        Tile tile = tile(tx, tz, true);
        if (tile == null) {
            TILES.put(ChunkPos.asLong(tx, tz), tile = new Tile(tx, tz, new int[TILE * TILE]));
            EMPTY.remove(ChunkPos.asLong(tx, tz));
            tile.used = clock;
        }
        for (int i = 0; i < 16; i++) {
            int north = northern == null ? Integer.MIN_VALUE : MapInk.level(northern, x0 + i, z0 - 1, cave, eye);
            if (north == Integer.MAX_VALUE) north = Integer.MIN_VALUE;
            for (int k = 0; k < 16; k++) {
                int color = MapInk.paint(world, chunk, x0 + i, z0 + k, cave, eye, north), at = (z0 + k - tz * TILE) * TILE + x0 + i - tx * TILE;
                north = MapInk.height == Integer.MAX_VALUE ? Integer.MIN_VALUE : MapInk.height;
                // below a roof every height shows other ground: what was found stays, rock only fills what is still empty
                if (tile.ink[at] == color || cave && !MapInk.ground && tile.ink[at] != 0) continue;
                tile.ink[at] = color;
                tile.unsaved = tile.changed = true;
            }
        }
    }

    /** Keeps the places the server told about. An exact one replaces what was only guessed. */
    private static void learn() {
        MapMarks.Sync told = MapMarks.latest;
        if (told.dimension() != world.dimension()) return;
        for (MapMarks.Mark m : told.marks()) {
            MapMarks.Mark old = null;
            for (MapMarks.Mark p : PLACES) if (p.place().equals(m.place()) && Math.abs(p.x() - m.x()) < 140 && Math.abs(p.z() - m.z()) < 140) old = p;
            if (old != null && (old.equals(m) || !m.exact())) continue;
            PLACES.remove(old);
            PLACES.add(m);
            newPlaces = true;
        }
    }

    // ---------------------------------------------------------------- the disk
    private static Path file(int x, int z) {
        return folder.resolve(x + "_" + z + ".png");
    }

    private static void fill(NativeImage image, int[] ink) {
        for (int z = 0; z < TILE; z++) for (int x = 0; x < TILE; x++) image.setPixelRGBA(x, z, ink[z * TILE + x]);
    }

    @Nullable
    private static int[] read(Path file) {
        int[] still = WRITING.get(file);
        if (still != null) return still.clone();
        if (!Files.exists(file)) return null;
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
            if (image.getWidth() == TILE && image.getHeight() == TILE) return image.getPixelsRGBA();
        } catch (IOException e) {
            LOG.warn("Cannot read {}", file, e);
        }
        return null;
    }

    private static void save() {
        for (Tile t : TILES.values()) save(t);
        if (!newPlaces) return;
        newPlaces = false;
        Path list = folder.resolve("places.txt");
        List<String> lines = PLACES.stream().map(m -> m.place() + " " + m.x() + " " + m.z() + " " + m.exact()).toList();
        later(() -> replace(list, part -> Files.write(part, lines)));
    }

    private static void save(Tile t) {
        if (!t.unsaved) return;
        t.unsaved = false;
        Path file = file(t.x, t.z);
        int[] ink = t.ink.clone();
        WRITING.put(file, ink);
        later(() -> {
            try (NativeImage image = new NativeImage(TILE, TILE, false)) {
                fill(image, ink);
                replace(file, image::writeToFile);
            } finally {
                WRITING.remove(file, ink);
            }
        });
    }

    /** One after the other, away from the game. */
    private static void later(Runnable work) {
        disk = disk.thenRunAsync(work, Util.ioPool()).exceptionally(e -> {
            LOG.warn("Cannot save the map", e);
            return null;
        });
    }

    private interface Writer {
        void write(Path to) throws IOException;
    }

    /** The old file stays until the new one is complete. */
    private static void replace(Path file, Writer writer) {
        try {
            Files.createDirectories(file.getParent());
            Path part = file.resolveSibling(file.getFileName() + ".part");
            writer.write(part);
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.warn("Cannot save {}", file, e);
        }
    }

    private static void forget() {
        TILES.values().stream().sorted(Comparator.comparingLong(t -> t.used)).limit(TILES.size() - KEPT * 3 / 4).toList().forEach(t -> {
            save(t);
            close(t);
            TILES.remove(ChunkPos.asLong(t.x, t.z));
        });
    }

    private static void close(Tile t) {
        if (t.picture == null) return;
        Minecraft.getInstance().getTextureManager().release(Veilrealms.id("dynamic/explored/" + t.x + "_" + t.z));
        t.picture = null;
    }

    static void closePictures() {
        TILES.values().forEach(ExploredMap::close);
    }

    private ExploredMap() {}
}
