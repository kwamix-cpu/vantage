package vantix.ui.pages;

import vantix.config.Looks;
import vantix.config.Prefs;
import vantix.perf.Fullscreen;
import vantix.perf.VideoOptions;
import vantix.ui.Layout;
import vantix.ui.MenuScreen;
import vantix.ui.Page;
import vantix.ui.Theme;
import vantix.ui.Widget;
import vantix.ui.Widgets;

/** One part of the video settings, in cards by what they change. */
final class VideoPage extends Page {
    enum Kind {
        GENERAL("Screen", Theme.Icon.HUD, VideoOptions.Part.GENERAL), QUALITY("Quality", Theme.Icon.STAR, VideoOptions.Part.QUALITY),
        DETAILS("Details", Theme.Icon.LIST, VideoOptions.Part.DETAILS), PERFORMANCE("Performance", Theme.Icon.SIGNAL, VideoOptions.Part.PERFORMANCE);

        final String title;
        final Theme.Icon icon;
        final VideoOptions.Part part;

        Kind(String title, Theme.Icon icon, VideoOptions.Part part) {
            this.title = title;
            this.icon = icon;
            this.part = part;
        }
    }

    /** Sections longer than this open on a page of their own. */
    private static final int LONG = 20;

    private final Kind kind;

    VideoPage(Kind kind) { this.kind = kind; }

    @Override public String title() { return kind.title; }

    @Override public Theme.Icon icon() { return kind.icon; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        if (VideoOptions.there()) {
            VideoOptions.refresh();
            for (VideoOptions.Section section : VideoOptions.sections()) {
                if (section.part() != kind.part) continue;
                Layout to = shorter(c);
                to.card(section.title());
                if (section.settings().size() > LONG && !searching)
                    to.add(new Widgets.ActionRow(section.settings().size() + " settings", "", "Open", false, () -> s.open(new SectionPage(section.title()))));
                else for (VideoOptions.Setting o : section.settings()) to.add(row(s, o));
                to.end();
            }
        }
        if (kind == Kind.GENERAL && !VideoOptions.there()) {
            c[0].card("Screen");
            if (!Fullscreen.HANDLED_ELSEWHERE) c[0].add(row(s, Fullscreen.setting()));
            c[0].add(row(s, Fullscreen.pause()));
            c[0].end();
        }
        if (kind == Kind.GENERAL) {
            Layout to = shorter(c);
            to.card("Text");
            Rows.options(to, Prefs.Video.TEXT_SHADOW);
            to.end();
        }
        l.join(c);
    }

    private static Layout shorter(Layout[] c) { return c[0].y() <= c[1].y() ? c[0] : c[1]; }

    private static Widget row(MenuScreen s, VideoOptions.Setting o) {
        return switch (o) {
            // others can come and go with it
            case VideoOptions.Toggle t -> new Widgets.SwitchRow(t.name(), t.about(), t::on, () -> { t.set(!t.on()); s.requestRebuild(); });
            case VideoOptions.Choice ch -> new Widgets.CycleRow(ch.name(), ch.about(), ch::text, by -> { ch.step(by); s.requestRebuild(); });
            case VideoOptions.Number n -> new Widgets.NumberRow(n.name(), n.about(), n::share, n::text, n::show, n::use);
            // others only show while it's on
            case VideoOptions.Saved(vantix.config.BoolOption b) when b == Looks.Fog.BY_PLACE || b == Looks.Fog.BLINDING_ON ->
                    new Widgets.SwitchRow(b.label, b.description, b::on, () -> { b.set(!b.on()); s.requestRebuild(); });
            case VideoOptions.Saved saved -> Widgets.option(saved.option());
            case VideoOptions.Own own -> new Widgets.CycleRow(own.name(), own.about(), own.text(), by -> { own.step().accept(by); s.requestRebuild(); });
            case VideoOptions.Link link -> new Widgets.ActionRow(link.name(), "", "Open", false, () -> link.open().accept(s));
        };
    }

    /** One long section, such as every kind of particle. */
    private static final class SectionPage extends Page {
        private final String title;

        SectionPage(String title) { this.title = title; }

        @Override public String title() { return title; }

        @Override public Theme.Icon icon() { return Theme.Icon.LIST; }

        @Override public void build(MenuScreen s, Layout l) {
            Layout[] c = l.columns();
            VideoOptions.refresh();
            for (VideoOptions.Section section : VideoOptions.sections()) {
                if (!section.title().equals(title)) continue;
                var all = section.settings();
                for (int i = 0, half = (all.size() + 1) / 2; i < 2; i++) {
                    c[i].card(i == 0 ? title : "");
                    for (VideoOptions.Setting o : all.subList(i * half, i == 0 ? half : all.size())) c[i].add(row(s, o));
                    c[i].end();
                }
            }
            l.join(c);
        }
    }
}
