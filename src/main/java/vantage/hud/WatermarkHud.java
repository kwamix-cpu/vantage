package vantage.hud;

import vantage.ui.Theme;

/** The word Vantage in a corner of the screen. From Vantage Client; off until you turn it on. */
public final class WatermarkHud extends InfoLine {
    // 1.3.14
    final vantage.config.ChoiceOption words = own(new vantage.config.ChoiceOption("hud.watermark.words", "Text", "What it says", 0, "Vantage", "Vantage Client", "VANTAGE", "vantage"));
    final vantage.config.BoolOption version = own(new vantage.config.BoolOption("hud.watermark.version", "Version", "Also show the version you have", false));
    final vantage.config.BoolOption player = own(new vantage.config.BoolOption("hud.watermark.player", "Your name", "Also show your player name", false));
    final vantage.config.BoolOption fps = own(new vantage.config.BoolOption("hud.watermark.fps", "FPS", "Also show your frames per second", false));
    final vantage.config.BoolOption time = own(new vantage.config.BoolOption("hud.watermark.time", "Time", "Also show the time", false));
    final vantage.config.BoolOption logo = own(new vantage.config.BoolOption("hud.watermark.logo", "Logo", "The Vantage logo in front", true));

    WatermarkHud() { super("watermark", "Watermark", "Shows the Vantage name on screen", 0, 6, 6); }

    @Override public Theme.Icon icon() { return Theme.Icon.HOME; }

    @Override String label() { return ""; }

    @Override String template() { return line(true); }

    private String line(boolean sample) {
        StringBuilder sb = new StringBuilder(words.text());
        if (version.on()) sb.append(' ').append(VERSION);
        if (player.on()) sb.append(" · ").append(vantage.ui.You.name());
        if (fps.on()) sb.append(" · ").append(sample ? 888 : vantage.compat.Mc.fps()).append(" FPS");
        if (time.on()) sb.append(" · ").append(sample ? "00:00" : java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        return sb.toString();
    }

    private static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("vantage")
            .map(m -> m.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse("");

    private int logoRoom() { return logo.on() ? 12 : 0; }

    @Override public int width(net.minecraft.client.gui.Font f) { return super.width(f) + logoRoom(); }

    /** The text drawn by the line itself starts after the logo. */
    @Override int inset() { return logoRoom(); }

    @Override public void draw(vantage.compat.Gfx g, net.minecraft.client.gui.Font f, boolean p) {
        super.draw(g, f, p);
        if (logo.on()) vantage.ui.Logo.draw(g, 6, 3, 8, 1f);
    }

    @Override String value(boolean p) { return line(false); }
}
