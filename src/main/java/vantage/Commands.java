package vantage;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.data.Opponent;
import vantage.data.Store;
import vantage.replay.FightExport;
import vantage.replay.ReplayRecorder;
import vantage.share.ShareLinks;

/** /vantage and its sub-commands. */
final class Commands {
    private Commands() {}

    private static LiteralArgumentBuilder<FabricClientCommandSource> lit(String name) { return vantage.compat.Hooks.literal(name); }

    private static <T> RequiredArgumentBuilder<FabricClientCommandSource, T> arg(String name, ArgumentType<T> type) { return vantage.compat.Hooks.argument(name, type); }

    /**
     * A sub-command only Vantage staff can use or even see. Players use everything from the menu instead; they keep
     * /vantage (opens the menu) plus the chat buttons the mod itself shows them (/vantage hub and /vantage r).
     */
    private static LiteralArgumentBuilder<FabricClientCommandSource> staff(String name) {
        return lit(name).requires(src -> isStaff());
    }

    static boolean isStaff() { return vantage.remote.Hub.isStaff(); }

    static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            var root = lit("vantage").executes(ctx -> { Vantage.requestMenu(); return 1; });

            // the buttons under a screenshot
            root.then(lit("shot").then(arg("action", StringArgumentType.word()).then(arg("name", StringArgumentType.greedyString())
                    .executes(ctx -> { vantage.tweaks.Screenshots.run(StringArgumentType.getString(ctx, "action"), StringArgumentType.getString(ctx, "name")); return 1; }))));

            root.then(staff("note")
                    .then(arg("player", StringArgumentType.word())
                            .then(arg("text", StringArgumentType.greedyString())
                                    .executes(Commands::note))));

            root.then(staff("tag")
                    .then(arg("player", StringArgumentType.word())
                            .then(arg("tag", StringArgumentType.word())
                                    .executes(Commands::tag))));

            root.then(staff("show")
                    .then(arg("player", StringArgumentType.word())
                            .executes(Commands::show)));

            root.then(staff("forget")
                    .then(arg("player", StringArgumentType.word())
                            .executes(Commands::forget)));

            // Shareable links to the stats page on GitHub Pages (docs/ in this repo)
            root.then(staff("site")
                    .executes(ctx -> {
                        say(ctx, "Stats page: " + ShareLinks.pageUrl());
                        return 1;
                    })
                    .then(arg("address", StringArgumentType.greedyString()).executes(ctx -> {
                        String u = ShareLinks.setPageUrl(StringArgumentType.getString(ctx, "address"));
                        say(ctx, "Stats page set to " + u + ". Use /overglow site default to go back.");
                        return 1;
                    })));

            // Nick hider: what your name shows as on your own screen
            root.then(staff("nick")
                    .executes(ctx -> {
                        String n = vantage.config.Prefs.Tweaks.NICK.get();
                        say(ctx, n.isBlank() ? "No nick set. /overglow nick <name>" : "Your nick: " + n + (vantage.config.Prefs.Tweaks.NICK_HIDER.on() ? "" : " (nick hider is off)"));
                        return 1;
                    })
                    .then(arg("name", StringArgumentType.greedyString()).executes(ctx -> {
                        String n = StringArgumentType.getString(ctx, "name").trim();
                        boolean off = n.equalsIgnoreCase("off");
                        vantage.config.Prefs.Tweaks.NICK.set(off ? "" : n);
                        vantage.config.Prefs.Tweaks.NICK_HIDER.set(!off);
                        vantage.config.Settings.save();
                        say(ctx, off ? "Nick hider off." : "You now show as " + n + " on your screen. /overglow nick off to undo.");
                        return 1;
                    })));
            root.then(staff("servernick")
                    .then(arg("name", StringArgumentType.greedyString()).executes(ctx -> {
                        String n = StringArgumentType.getString(ctx, "name").trim();
                        vantage.config.Prefs.Tweaks.SERVER_NICK.set(n.equalsIgnoreCase("off") ? "" : n);
                        vantage.config.Settings.save();
                        say(ctx, n.equalsIgnoreCase("off") ? "Server nick cleared." : "Server nick " + n + " is hidden too.");
                        return 1;
                    })));

            root.then(staff("checkin").executes(ctx -> {
                say(ctx, vantage.badge.Presence.status());
                return 1;
            }));

            root.then(staff("link")
                    .executes(ctx -> {
                        FightRecord last = Store.latest();
                        if (last == null) { say(ctx, "No fights yet."); return 0; }
                        return ShareLinks.share(ShareLinks.fight(last), "Fight") ? 1 : 0;
                    })
                    .then(lit("stats").executes(ctx ->
                            ShareLinks.share(ShareLinks.stats(false), "Stats") ? 1 : 0))
                    .then(lit("session").executes(ctx ->
                            ShareLinks.share(ShareLinks.stats(true), "Session stats") ? 1 : 0)));

            root.then(staff("coach").executes(ctx -> {
                FightRecord last = null;
                for (FightRecord f : Store.fights()) if (f.has3d() && (last == null || f.start > last.start)) last = f;
                if (last == null) { say(ctx, "No 3D replays yet. Fight someone first."); return 0; }
                Vantage.requestReplay(last, true);
                return 1;
            }));

            root.then(staff("replay").executes(ctx -> {
                FightRecord last = null;
                for (FightRecord f : Store.fights()) if (f.has3d()) { last = f; break; }
                if (last == null) { say(ctx, "No 3D replays yet. Fight someone first."); return 0; }
                Vantage.requestReplay(last);
                return 1;
            }));

            root.then(staff("ffmpeg")
                    .executes(ctx -> {
                        ReplayRecorder.forgetSearch();
                        ReplayRecorder.findFfmpegAsync(f -> say(ctx, f != null ? "Using ffmpeg: " + f : "ffmpeg not found. Run /overglow ffmpeg <full path to ffmpeg.exe>"));
                        return 1;
                    })
                    .then(arg("path", StringArgumentType.greedyString()).executes(ctx -> {
                        Prefs.Replay.FFMPEG.set(StringArgumentType.getString(ctx, "path").replace("\"", "").trim());
                        Settings.save();
                        ReplayRecorder.forgetSearch();
                        ReplayRecorder.findFfmpegAsync(f -> say(ctx, f != null ? "Using ffmpeg: " + f : "That path didn't work. Check it points at ffmpeg.exe."));
                        return 1;
                    })));

            root.then(staff("videos").executes(ctx -> {
                try {
                    java.nio.file.Files.createDirectories(ReplayRecorder.videosDir());
                } catch (Exception ignored) {
                }
                FightExport.open(ReplayRecorder.videosDir());
                return 1;
            }));

            root.then(staff("update").executes(ctx -> {
                var st = vantage.remote.Updater.state();
                if (st == vantage.remote.Updater.State.READY) { say(ctx, vantage.remote.Updater.status() + "."); return 1; }
                say(ctx, "Checking for a new Overglow... (now: " + vantage.Vantage.VERSION + ")");
                vantage.remote.Updater.take();
                return 1;
            }));

            // staff only: the MOD MODE line above your name, for every Vantage player
            root.then(staff("modmode").executes(ctx -> {
                if (!vantage.badge.Roles.isStaff(vantage.badge.Roles.mine())) { say(ctx, "Mod Mode is for Overglow staff."); return 0; }
                boolean on = !vantage.config.Prefs.Updates.MOD_MODE.on();
                vantage.remote.ModMode.set(on);
                say(ctx, on ? "Mod Mode on: Overglow players see MOD MODE above your name." : "Mod Mode off.");
                return 1;
            }));

            root.then(staff("hud").executes(ctx -> { Vantage.requestEditor(); return 1; }));

            // ---- the Vantage team: reports, feedback, replies, shared replays, the leaderboard
            root.then(staff("report")
                    .then(arg("player", StringArgumentType.word())
                            .then(arg("text", StringArgumentType.greedyString()).executes(ctx -> {
                                vantage.remote.Hub.report("cheat", StringArgumentType.getString(ctx, "player"), StringArgumentType.getString(ctx, "text"), Commands::tell);
                                say(ctx, "Sending your report...");
                                return 1;
                            }))));
            root.then(staff("bug").then(arg("text", StringArgumentType.greedyString()).executes(ctx -> {
                vantage.remote.Hub.report("bug", null, StringArgumentType.getString(ctx, "text"), Commands::tell);
                say(ctx, "Sending your bug report...");
                return 1;
            })));
            root.then(staff("feedback").then(arg("text", StringArgumentType.greedyString()).executes(ctx -> {
                vantage.remote.Hub.report("feedback", null, StringArgumentType.getString(ctx, "text"), Commands::tell);
                say(ctx, "Sending your feedback...");
                return 1;
            })));
            root.then(lit("r").then(arg("text", StringArgumentType.greedyString()).executes(ctx -> {
                vantage.remote.Hub.reply(StringArgumentType.getString(ctx, "text"), Commands::tell);
                return 1;
            })));
            root.then(staff("sharereplay")
                    .executes(ctx -> shareReplay(ctx, null))
                    .then(arg("note", StringArgumentType.greedyString()).executes(ctx -> shareReplay(ctx, StringArgumentType.getString(ctx, "note")))));
            root.then(staff("board").executes(ctx -> {
                vantage.remote.Hub.call("/board", null, null, r -> {
                    if (r.has("error")) { tell("Couldn't load the leaderboard: " + r.get("error").getAsString()); return; }
                    if (!(r.get("rows") instanceof com.google.gson.JsonArray rows)) { tell("The leaderboard is hidden right now."); return; }
                    String season = r.get("season") instanceof com.google.gson.JsonObject so && so.has("name") ? so.get("name").getAsString() : "Leaderboard";
                    tell("\u00a7l" + season + "\u00a7r (top 10, open /overglow for all):");
                    int i = 0;
                    for (var e : rows) {
                        if (++i > 10) break;
                        var o = e.getAsJsonObject();
                        tell("#" + i + " " + o.get("n").getAsString() + " \u00a77" + o.get("pts").getAsLong() + " pts, " + o.get("w").getAsLong() + "W " + o.get("l").getAsLong() + "L");
                    }
                    if (rows.isEmpty()) tell("Nobody has points yet.");
                });
                return 1;
            }));
            root.then(staff("signin").executes(ctx -> {
                vantage.remote.Hub.signInAndTell();
                say(ctx, "Signing in again with your Minecraft account... (" + vantage.remote.Hub.status() + ")");
                return 1;
            }));
            // answers to messages from the Vantage team (clicked in chat)
            root.then(lit("hub")
                    .then(lit("undo").executes(ctx -> { say(ctx, vantage.remote.Hub.command("undo", "")); return 1; }))
                    .then(lit("stop").executes(ctx -> { say(ctx, vantage.remote.Hub.command("stop", "")); return 1; }))
                    .then(arg("what", StringArgumentType.word()).then(arg("id", StringArgumentType.word()).executes(ctx -> {
                        say(ctx, vantage.remote.Hub.command(StringArgumentType.getString(ctx, "what"), StringArgumentType.getString(ctx, "id")));
                        return 1;
                    }))));

            // your party's and your clan's chat
            root.then(lit("p").then(arg("text", StringArgumentType.greedyString()).executes(ctx -> { vantage.remote.Community.send(false, StringArgumentType.getString(ctx, "text")); return 1; })));
            root.then(lit("c").then(arg("text", StringArgumentType.greedyString()).executes(ctx -> { vantage.remote.Community.send(true, StringArgumentType.getString(ctx, "text")); return 1; })));

            // ---- staff: staff chat, messages, vanish
            root.then(staff("sc").then(arg("text", StringArgumentType.greedyString()).executes(ctx -> {
                if (!vantage.remote.Hub.can("chat")) { say(ctx, "Staff chat is for Overglow staff (signed in)."); return 0; }
                String t = StringArgumentType.getString(ctx, "text");
                vantage.remote.Hub.sendChat(t, err -> tell(err == null ? "\u00a7c[Staff] \u00a7fyou\u00a77: \u00a7f" + t : "Couldn't send: " + err));
                return 1;
            })));
            root.then(staff("msg").then(arg("player", StringArgumentType.word()).then(arg("text", StringArgumentType.greedyString()).executes(ctx -> {
                if (!vantage.remote.Hub.can("dm")) { say(ctx, "Messaging players is for Overglow staff whose role allows it."); return 0; }
                String who = StringArgumentType.getString(ctx, "player"), t = StringArgumentType.getString(ctx, "text");
                com.google.gson.JsonObject a = new com.google.gson.JsonObject();
                a.addProperty("player", who);
                a.addProperty("text", t);
                vantage.remote.Hub.staff("dm", a, r -> tell(r.has("error") ? "Couldn't send: " + r.get("error").getAsString() : "To " + who + ": " + t));
                return 1;
            }))));
            root.then(staff("vanish").executes(ctx -> {
                if (!vantage.badge.Roles.isStaff(vantage.badge.Roles.mine())) { say(ctx, "Vanish is for Overglow staff."); return 0; }
                boolean on = !vantage.config.Prefs.Updates.VANISH.on();
                vantage.config.Prefs.Updates.VANISH.set(on);
                vantage.config.Settings.save();
                vantage.badge.Presence.soon();
                say(ctx, on ? "Vanished: other Overglow players stop seeing you at your next check-in." : "Visible again.");
                return 1;
            }));

            var node = dispatcher.register(root);
            // the client's new name (2.0.0); /vantage keeps working for anyone used to it
            dispatcher.register(lit("overglow").executes(ctx -> { Vantage.requestMenu(); return 1; }).redirect(node));
        });
    }

    /** A message in chat later (after a server answers). */
    private static void tell(String msg) {
        vantage.compat.Mc.chat(Component.literal("\u00a75[Overglow] \u00a7f" + msg));
    }

    private static int shareReplay(CommandContext<FabricClientCommandSource> ctx, String note) {
        FightRecord last = null;
        for (FightRecord f : Store.fights()) if (f.has3d() && (last == null || f.start > last.start)) last = f;
        if (last == null) { say(ctx, "No 3D replays yet. Fight someone first."); return 0; }
        say(ctx, "Sharing your last fight (against " + last.opponent + ") with the Overglow team...");
        vantage.remote.SharedReplays.share(last, note, Commands::tell);
        return 1;
    }

    private static void say(CommandContext<FabricClientCommandSource> ctx, String msg) {
        ctx.getSource().sendFeedback(Component.literal("§5[Overglow] §f" + msg));
    }

    private static int note(CommandContext<FabricClientCommandSource> ctx) {
        Opponent o = Store.opponentNamed(StringArgumentType.getString(ctx, "player"));
        o.note = StringArgumentType.getString(ctx, "text");
        Store.save();
        say(ctx, "Note saved for " + o.name + ".");
        return 1;
    }

    private static int tag(CommandContext<FabricClientCommandSource> ctx) {
        String tag = StringArgumentType.getString(ctx, "tag");
        int idx = -1;
        for (int i = 0; i < Opponent.TAGS.length; i++) if (Opponent.TAGS[i].equalsIgnoreCase(tag)) idx = i;
        if (idx < 0) { say(ctx, "Tags: none, friend, rival, sus"); return 0; }
        Opponent o = Store.opponentNamed(StringArgumentType.getString(ctx, "player"));
        o.tag = idx;
        Store.save();
        say(ctx, o.name + " is now tagged " + Opponent.TAGS[idx] + ".");
        return 1;
    }

    private static int show(CommandContext<FabricClientCommandSource> ctx) {
        Opponent o = Store.byName(StringArgumentType.getString(ctx, "player"));
        if (o == null) { say(ctx, "Nothing saved about that player yet."); return 0; }
        int[] r = Store.recordAgainst(o);
        say(ctx, o.name + " §8|§f " + o.tagName() + " §8|§f " + r[0] + "W " + r[1] + "L §8|§f "
                + vantage.ui.Theme.count(o.hitsDealt, "hit") + " §8|§f " + (o.note == null || o.note.isBlank() ? "no note" : o.note));
        return 1;
    }

    private static int forget(CommandContext<FabricClientCommandSource> ctx) {
        Opponent o = Store.byName(StringArgumentType.getString(ctx, "player"));
        if (o == null) { say(ctx, "Nothing saved about that player."); return 0; }
        Store.forget(o);
        Store.save();
        say(ctx, "Forgot " + o.name + ".");
        return 1;
    }
}
