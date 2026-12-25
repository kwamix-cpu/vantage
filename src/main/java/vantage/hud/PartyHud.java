package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.compat.Gfx;
import vantage.config.BoolOption;
import vantage.remote.Community;
import vantage.ui.Theme;

import java.util.ArrayList;
import java.util.List;

/** Your party with everyone's health, for members in sight of you (1.3.15-beta.4). Only shows while you're in one. */
public final class PartyHud extends HudModule {
    final BoolOption self = own(new BoolOption("hud.party.self", "Show yourself", "Your own health in the list too", false));
    final BoolOption away = own(new BoolOption("hud.party.away", "Show members far away", "Also list members who aren't near you", true));

    private record Row(String name, float health, float max) {}

    PartyHud() { super("party", "Party", "Your party and their health", true, 0, 6, 60, true, 0); }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    private List<Row> rows(boolean preview) {
        if (preview) return List.of(new Row("Alex", 20, 20), new Row("Steve", 11, 20), new Row("Sunny", -1, 20));
        List<Row> out = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        for (Community.Member m : Community.party()) {
            if (mc.player != null && m.id().equals(mc.player.getUUID()) && !self.on()) continue;
            var p = mc.level == null ? null : mc.level.getPlayerByUUID(m.id());
            if (p == null && !away.on()) continue;
            out.add(new Row(m.name(), p == null ? -1 : p.getHealth(), p == null ? 20 : p.getMaxHealth()));
        }
        return out;
    }

    @Override public int width(Font f) { return 96; }

    @Override public int height(Font f) { return 6 + 16 * Math.max(1, rows(inMenu()).size()); }

    @Override public boolean active() { return !Community.party().isEmpty() && !rows(false).isEmpty(); }

    @Override public void draw(Gfx g, Font f, boolean p) {
        List<Row> rows = rows(p);
        panel(g, 96, 6 + 16 * Math.max(1, rows.size()), false);
        int y = 4;
        for (Row r : rows) {
            boolean near = r.health >= 0;
            text(g, f, Theme.fit(f, r.name, 62), 5, y, near ? highlight() : dimCol());
            right(g, f, near ? String.valueOf((int) Math.ceil(r.health)) : "-", 91, y, labelCol());
            float share = near ? Math.max(0, Math.min(1, r.health / r.max)) : 0;
            g.fill(5, y + 10, 91, y + 12, 0x40FFFFFF);
            if (share > 0) g.fill(5, y + 10, 5 + Math.round(86 * share), y + 12, share > 0.5f ? Theme.GOOD : share > 0.25f ? Theme.WARN : Theme.BAD);
            y += 16;
        }
    }
}
