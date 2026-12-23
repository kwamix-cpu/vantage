package vantix.hud;

import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** One part of the F3 screen. Its lines are worked out four times a second and shown again in between. */
public final class KeptEntry implements DebugScreenEntry {
    private static final long KEEP = 250_000_000L;
    private static final Map<DebugScreenEntry, KeptEntry> ENTRIES = new IdentityHashMap<>();

    private final DebugScreenEntry entry;
    private final List<Consumer<DebugScreenDisplayer>> lines = new ArrayList<>();
    private long madeAt;
    /** Only to be compared: which chunks and world the lines are about. */
    private int about;

    private KeptEntry(DebugScreenEntry entry) { this.entry = entry; }

    /** Only the game's own parts, as another mod's may do more than write lines. The frame rate and where you are stay as they are. */
    public static DebugScreenEntry of(DebugScreenEntry entry) {
        String name = entry.getClass().getName();
        if (!name.startsWith("net.minecraft.") || name.endsWith("Fps") || name.endsWith("Position") || name.endsWith("PlayerSpeed")) return entry;
        return ENTRIES.computeIfAbsent(entry, KeptEntry::new);
    }

    @Override
    public void display(DebugScreenDisplayer screen, @Nullable Level level, @Nullable LevelChunk mine, @Nullable LevelChunk servers) {
        long now = System.nanoTime();
        int here = (System.identityHashCode(level) * 31 + System.identityHashCode(mine)) * 31 + System.identityHashCode(servers);
        if (madeAt == 0 || now - madeAt >= KEEP || here != about) {
            lines.clear();
            entry.display(new Writer(lines), level, mine, servers);
            madeAt = now;
            about = here;
        }
        for (var line : lines) line.accept(screen);
    }

    private record Writer(List<Consumer<DebugScreenDisplayer>> lines) implements DebugScreenDisplayer {
        @Override public void addPriorityLine(String line) { lines.add(s -> s.addPriorityLine(line)); }

        @Override public void addLine(String line) { lines.add(s -> s.addLine(line)); }

        @Override
        public void addToGroup(Identifier group, Collection<String> all) {
            List<String> copy = List.copyOf(all);
            lines.add(s -> s.addToGroup(group, copy));
        }

        @Override public void addToGroup(Identifier group, String line) { lines.add(s -> s.addToGroup(group, line)); }
    }
}
