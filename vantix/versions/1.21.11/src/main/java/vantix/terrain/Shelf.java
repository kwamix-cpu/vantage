package vantix.terrain;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * The memory on the graphics card for the chunks of one region. The game gives each section buffers of its own on this
 * version, and switching between them is most of the work of drawing. Here they share a few big ones. Only for the render thread.
 */
public final class Shelf {
    private static final Long2ObjectOpenHashMap<Shelf> ALL = new Long2ObjectOpenHashMap<>();
    /** Everything starts at a multiple of this many bytes: one corner. */
    private static final int STEP = Pile.STRIDE;
    private static final int LEAST = 1 << 18, MOST = 1 << 22, LEAST_ORDER = 1 << 15, MOST_ORDER = 1 << 20;

    private final long region;
    private final List<Board> corners = new ArrayList<>(), orders = new ArrayList<>();

    private Shelf(long region) { this.region = region; }

    /** One buffer, and which parts of it are free: pairs of start and end, in order. */
    private static final class Board {
        final GpuBuffer buffer;
        final int size;
        int[] free = new int[16];
        int gaps = 1;

        Board(GpuBuffer buffer, int size) {
            this.buffer = buffer;
            this.size = size;
            free[1] = size;
        }

        /** Takes the smallest gap that's big enough. -1 when there's none. */
        int take(int bytes) {
            int best = -1, room = Integer.MAX_VALUE;
            for (int i = 0; i < gaps; i++) {
                int is = free[i * 2 + 1] - free[i * 2];
                if (is >= bytes && is < room) {
                    best = i;
                    room = is;
                }
            }
            if (best < 0) return -1;
            int at = free[best * 2];
            if (room > bytes) free[best * 2] += bytes;
            else {
                System.arraycopy(free, best * 2 + 2, free, best * 2, (gaps - best - 1) * 2);
                gaps--;
            }
            return at;
        }

        void give(int from, int to) {
            int i = 0;
            while (i < gaps && free[i * 2] < from) i++;
            boolean before = i > 0 && free[i * 2 - 1] == from, after = i < gaps && free[i * 2] == to;
            if (before && after) {
                free[i * 2 - 1] = free[i * 2 + 1];
                System.arraycopy(free, i * 2 + 2, free, i * 2, (gaps - i - 1) * 2);
                gaps--;
            } else if (before) free[i * 2 - 1] = to;
            else if (after) free[i * 2] = from;
            else {
                if (gaps * 2 == free.length) free = java.util.Arrays.copyOf(free, gaps * 4);
                System.arraycopy(free, i * 2, free, i * 2 + 2, (gaps - i) * 2);
                free[i * 2] = from;
                free[i * 2 + 1] = to;
                gaps++;
            }
        }

        boolean empty() { return gaps == 1 && free[0] == 0 && free[1] == size; }
    }

    /** Where something lies. */
    public static final class Place {
        private final Shelf shelf;
        private final List<Board> in;
        private final Board board;
        public final int at;
        private final int room;
        private boolean free;

        private Place(Shelf shelf, List<Board> in, Board board, int at, int room) {
            this.shelf = shelf;
            this.in = in;
            this.board = board;
            this.at = at;
            this.room = room;
        }

        public GpuBuffer buffer() { return board.buffer; }

        /** Puts something else there. False when it doesn't fit. */
        public boolean write(ByteBuffer data) {
            if (free || data.remaining() > room) return false;
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(board.buffer.slice(at, data.remaining()), data);
            return true;
        }

        public void free() {
            if (free) return;
            free = true;
            board.give(at, at + room);
            if (!board.empty()) return;
            board.buffer.close();
            in.remove(board);
            if (shelf.corners.isEmpty() && shelf.orders.isEmpty()) ALL.remove(shelf.region, shelf);
        }
    }

    /** Makes room for the corners of a section, or the order they're drawn in, and puts them there. */
    public static Place put(int x, int y, int z, boolean order, ByteBuffer data) {
        long region = net.minecraft.core.SectionPos.asLong(x >> 3, y >> 3, z >> 3);
        Shelf shelf = ALL.get(region);
        if (shelf == null) ALL.put(region, shelf = new Shelf(region));
        List<Board> in = order ? shelf.orders : shelf.corners;
        int bytes = Math.max(STEP, data.remaining() + STEP - 1 & -STEP);
        Board board = null;
        int at = -1;
        for (int i = 0; i < in.size() && at < 0; i++) at = (board = in.get(i)).take(bytes);
        if (at < 0) {
            int size = in.isEmpty() ? order ? LEAST_ORDER : LEAST : Math.min(in.getLast().size * 2, order ? MOST_ORDER : MOST);
            size = Math.max(size, bytes);
            board = new Board(RenderSystem.getDevice().createBuffer(() -> order ? "Vantix chunk order" : "Vantix chunk corners",
                    GpuBuffer.USAGE_COPY_DST | (order ? GpuBuffer.USAGE_INDEX : GpuBuffer.USAGE_VERTEX), size), size);
            in.add(board);
            at = board.take(bytes);
        }
        Place place = new Place(shelf, in, board, at, bytes);
        place.write(data);
        return place;
    }

    /** How much is there in all, for tests: buffers, bytes, and bytes not used. */
    public static long[] sizes() {
        long n = 0, all = 0, free = 0;
        for (Shelf s : ALL.values()) for (var in : List.of(s.corners, s.orders)) for (Board b : in) {
            n++;
            all += b.size;
            for (int i = 0; i < b.gaps; i++) free += b.free[i * 2 + 1] - b.free[i * 2];
        }
        return new long[]{n, all, free};
    }
}
