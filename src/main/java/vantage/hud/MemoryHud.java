package vantage.hud;

import vantage.ui.Theme;

/** How much memory the game uses. Idea from EvergreenHUD; written for Vantage. */
public final class MemoryHud extends InfoLine {
    final vantage.config.ChoiceOption format = own(new vantage.config.ChoiceOption("hud.memory.format", "Format", "How it's written", 0, "41% 1650/4096 MB", "41%", "1650/4096 MB", "1.6/4.0 GB"));
    final vantage.config.BoolOption colourBy = own(new vantage.config.BoolOption("hud.memory.colourBy", "Colour by use", "Yellow above 70%, red above 90%", false));
    // 1.3.14
    final vantage.config.IntOption warnFrom = own(new vantage.config.IntOption("hud.memory.warn", "Yellow from", "Memory use that turns it yellow", 70, 10, 95, 5, v -> v + "%"));
    final vantage.config.IntOption badFrom = own(new vantage.config.IntOption("hud.memory.bad", "Red from", "Memory use that turns it red", 90, 20, 100, 5, v -> v + "%"));
    final vantage.config.BoolOption onlyHigh = own(new vantage.config.BoolOption("hud.memory.onlyHigh", "Only when high", "Hide it until it reaches the yellow mark", false));

    private long pct;

    MemoryHud() { super("memory", "Memory", "How much memory the game is using", 0, 6, 194); stackedAt(8, -6, -6); }

    @Override public Theme.Icon icon() { return Theme.Icon.SIGNAL; }

    @Override String label() { return "Memory"; }

    /** As much as there is, so it never gets wider than this. */
    private long total;

    @Override String room(String v) {
        return switch (format.i()) {
            case 1 -> "88%";
            case 2 -> Steady.room(total + "/" + total + " MB", 1);
            case 3 -> Steady.room(String.format("%.1f/%.1f GB", total / 1024.0, total / 1024.0), 1);
            default -> Steady.room("88% " + total + "/" + total + " MB", 2);
        };
    }

    @Override int valueColor(boolean preview) {
        if (!colourBy.on()) return highlight();
        return pct >= badFrom.i() ? vantage.ui.Theme.BAD : pct >= warnFrom.i() ? vantage.ui.Theme.WARN : highlight();
    }

    @Override public boolean active() {
        if (!onlyHigh.on()) return true;
        value(false);
        return pct >= warnFrom.i();
    }

    @Override String value(boolean p) {
        Runtime r = Runtime.getRuntime();
        long max = p ? 4096 : r.maxMemory() >> 20, used = p ? 1650 : (r.totalMemory() - r.freeMemory()) >> 20;
        total = max;
        pct = max > 0 ? used * 100 / max : 0;
        return switch (format.i()) {
            case 1 -> pct + "%";
            case 2 -> used + "/" + max + " MB";
            case 3 -> String.format("%.1f/%.1f GB", used / 1024.0, max / 1024.0);
            default -> pct + "% " + used + "/" + max + " MB";
        };
    }
}
