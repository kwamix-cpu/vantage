package vantage.combat;

import vantage.config.Prefs;
import vantage.data.FightRecord;
import vantage.data.Opponent;
import vantage.data.Store;
import vantage.hud.HudEvents;
import vantage.replay.Arena;
import vantage.replay.ReplayActor;
import vantage.replay.ReplayItems;
import vantage.replay.Track;
import vantage.replay.WorldTape;
import vantage.ui.Theme;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import vantage.compat.Mc;

/**
 * Live fight state: opens a fight on your first hit on a player, keeps KWAMSTER-style stats
 * (accuracy, reach, combo, streak, tiers, taken, advantage), reads the opponent's movement for the
 * stoplight, records the replay, and decides WIN / LOSS / ENDED.
 */
public final class FightTracker {
    private static long idleEndMs() { return Prefs.Combat.FIGHT_END.i() * 1000L; }
    private static long comboTimeoutMs() { return Prefs.Combat.COMBO_TIMEOUT.i(); }

    public enum Direction { FORWARD, IDLE, BACKWARD }

    public static Opponent opponent;
    public static long start;
    public static long lastActivity;
    public static long lastHitAt;

    public static int hits, swings, misses, crits, sprints, threeBlock, taken;
    public static int resetsOk, resetsTried, overReach;
    public static final int[] aim = new int[4];
    public static final int[] heat = new int[40], reachHist = new int[5];
    public static final int[] angleHits = new int[3], angleSwings = new int[3];
    private static final short[] DOTS = new short[600];
    private static int dotN;
    public static double missReachSum, missReachMax;
    public static int missReachN;
    public static long intervalSum;
    public static int intervalN;
    private static long prevHitForInterval;
    public static int combo, bestCombo, streak, bestStreak;
    public static double reachSum, reachMax, damageTaken;
    /** Estimated damage you dealt (DamageEstimate), the hits it was worked out for, and their attack charge (% summed). */
    public static double damageDealt;
    public static int dmgHits, chargeSum;
    /** Sweep hits: charged sword hits from the ground without sprinting or a crit (1.3.3-beta.18). */
    public static int sweeps;
    /** Crosshair tracking (1.3.4-beta.4): ticks you were squared up to them in range, and how many of those your crosshair was on their hitbox. */
    public static int trackTicks, trackOn;
    // the opponent's reach on hits they landed on you (OppReach)
    public static int oppReachN, oppLongHits, oppReachSkipped;
    public static double oppReachSum, oppReachMax;
    private static double prevOppY = Double.NaN;
    public static Direction direction = Direction.IDLE;

    private static float lastHealth = -1;
    private static volatile boolean disconnectPending;

    // jump resets: timings of this fight's attempts (see JumpResets)
    private static int[] resetMs = new int[16];
    private static int resetN;
    public static JumpResets.Attempt lastReset;

    // stoplight: opponent position history (one entry per tick)
    private static final double[] histX = new double[6], histZ = new double[6];
    private static int histN;

    // replay recording
    private static Player targetEntity;
    private static Track track;
    private static double originX, originY, originZ;
    private static String dimension;
    private static Track.Snap lastOpp;
    private static boolean youSwungThisTick;
    private static boolean prevOppSwinging;
    private static int prevOppSwingTime, prevOppHurt, prevYouHurt;
    private static String[] gearYou, gearOpp;
    private static Object[] liveYou, liveOpp;
    private static WorldTape tape;

    // other players near the fight: slot in the track, and their swing / hurt state last tick
    private static final java.util.Map<java.util.UUID, int[]> extraSlots = new java.util.HashMap<>(); // {slot, swinging, swingTime, hurt}

    private FightTracker() {}

    // who hurt you last, from the server's damage packet (see LivingEntityMixin)
    private static volatile long hurtSignalAt;
    private static volatile Object hurtBy;           // the entity, or null for fall, fire, poison...
    private static volatile boolean hurtHookWorks;

    /** The server says you were hurt, by this entity (a projectile's shooter counts as them), or null. */
    public static void onHurtBy(net.minecraft.world.entity.Entity by) {
        hurtBy = by;
        hurtSignalAt = System.currentTimeMillis();
        hurtHookWorks = true;
    }

    /**
     * A real player you can fight: not you, not a mob, not a replay actor, not a spectator, and not a server
     * NPC (NPC plugins use version 2 UUIDs, or leave them off the player list).
     */
    public static boolean isRealPlayer(net.minecraft.world.entity.Entity e) {
        if (!(e instanceof Player p)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player || p instanceof ReplayActor || p.isSpectator()) return false;
        java.util.UUID id = p.getUUID();
        if (id == null || id.version() == 2) return false;
        var conn = mc.getConnection();
        return conn == null || conn.getPlayerInfo(id) != null;
    }

    /**
     * Whether the health you just lost came from the player you're fighting. With the damage packet's source:
     * only them. Without it (older hook missing): only when they're within 6 blocks.
     */
    private static boolean hurtByOpponent(Player opp, Minecraft mc, long now) {
        if (hurtHookWorks && now - hurtSignalAt <= 1000) {
            Object by = hurtBy;
            return by != null && (by == opp || (opp != null && by instanceof Player p && p.getUUID().equals(opp.getUUID())));
        }
        return opp != null && opp.distanceTo(mc.player) <= 6.0F;
    }

    public static boolean active() { return opponent != null; }

    public static long elapsed() { return opponent == null ? 0 : System.currentTimeMillis() - start; }

    public static double reachAvg() { return hits == 0 ? 0 : reachSum / hits; }

    public static double missReachAvg() { return missReachN == 0 ? 0 : missReachSum / missReachN; }

    public static int intervalAvg() { return intervalN == 0 ? 0 : (int) (intervalSum / intervalN); }

    public static Player target() { return targetEntity; }

    /** -1 (them) .. +1 (you), from hits dealt vs hits taken. */
    public static double advantage() {
        int total = hits + taken;
        return total == 0 ? 0 : (hits - taken) / (double) total;
    }

    public static boolean comboLive() {
        return opponent != null && combo >= 2 && System.currentTimeMillis() - lastHitAt <= comboTimeoutMs();
    }

    // ------------------------------------------------------------------ events

    /** You hit another player. ms: see {@link RangeTime}. */
    public static void onHit(Player target, HitQuality q, double reach, int ms, int zone, long sentNs) {
        counted = false;
        if (!isRealPlayer(target) || justDied(target)) return;
        counted = true;
        long now = System.currentTimeMillis();
        Opponent o = Store.opponentFor(target);

        if (opponent != null && (opponent != o || now - lastActivity > idleEndMs())) end(FightRecord.ENDED);
        if (opponent == null) begin(o, target, now);

        targetEntity = target;
        hits++;
        swings++;
        reachSum += reach;
        reachMax = Math.max(reachMax, reach);
        if (q.crit()) crits++;
        if (q.sprint()) sprints++;
        if (q.threeBlock()) threeBlock++;
        Taps.onHit();
        if (zone >= 0 && zone < 4) aim[zone]++;
        if (prevHitForInterval > 0) {
            long gap = now - prevHitForInterval;
            if (gap <= 1500) { intervalSum += gap; intervalN++; }
        }
        prevHitForInterval = now;
        if (now - lastHitAt > comboTimeoutMs()) combo = 0;
        combo++;
        bestCombo = Math.max(bestCombo, combo);
        streak++;
        bestStreak = Math.max(bestStreak, streak);
        lastHitAt = now;
        judge.youHurtThem(now);
        startedByThem = false;
        lastActivity = now;

        o.hitsDealt++;
        o.lastSeen = now;
        Track tr = track;
        int ev = tr != null ? tr.event((int) (now - start), 0, q.ordinal(), reach) : -1;
        // the server's answer comes up to 1.5 s later; it's written into the recording (and the saved
        // fight, if it has ended by then) so the replay can show ghost hits
        double[] dmg = hitDamage = new double[2];
        long fight = start;
        HitReg.onHit(target, sentNs, result -> {
            if (tr != null) tr.setReg(ev, result);
            // a hit the server didn't take did no damage (it can still say later that it did)
            double counts = result == HitReg.REG_OK ? dmg[0] : 0;
            if (opponent != null && start == fight) damageDealt = Math.max(0, damageDealt + counts - dmg[1]);
            dmg[1] = counts;
            if (result == HitReg.REG_OK) vantage.hud.HudEvents.real(q, reach, ms);
        });
        Store.touch();
    }

    /** The hit just counted by {@link #onHit} was a sweep hit. */
    public static void addSweep() { if (opponent != null && counted) sweeps++; }

    /** Whether {@link #onHit} counted the last hit (not on someone who just died): the rest about it only counts then. */
    private static boolean counted;

    /** The last hit's damage, and how much of it is in {@link #damageDealt} now. */
    private static double[] hitDamage = new double[2];

    /** The estimated damage of the hit just counted by {@link #onHit}, and how charged it was. */
    public static void addDamage(double dmg, float charge) {
        if (opponent == null || !counted || dmg < 0) return;
        damageDealt += dmg;
        hitDamage[0] = hitDamage[1] = dmg;
        dmgHits++;
        chargeSum += Math.round(Math.max(0, Math.min(1, charge)) * 100);
    }

    /**
     * A player you hurt without a melee hit (a crystal or anchor you set off, your arrow or rod, a spear jab): starts
     * a fight with them like a first hit does, or keeps the current one going. Returns whether you're now fighting them.
     */
    public static boolean engage(Player target) {
        if (!isRealPlayer(target) || justDied(target)) return false;
        long now = System.currentTimeMillis();
        Opponent o = Store.opponentFor(target);
        if (opponent != null && opponent != o) {
            if (now - lastActivity <= idleEndMs()) return false;   // busy with someone else
            end(FightRecord.ENDED);
        }
        if (opponent != null && now - lastActivity > idleEndMs()) end(FightRecord.ENDED);
        if (opponent == null) begin(o, target, now);
        targetEntity = target;
        lastActivity = now;
        judge.youHurtThem(now);
        startedByThem = false;
        o.lastSeen = now;
        return true;
    }

    /** A swing at the player you're fighting: its spot on their silhouette, and the angle you saw their box at. */
    public static void noteDot(net.minecraft.world.entity.Entity target, float u, float v, boolean hit, float viewAngle) {
        if (opponent == null || target != targetEntity) return;
        int b = viewAngle < 12 ? 0 : viewAngle < 30 ? 1 : 2;
        angleSwings[b]++;
        if (hit) angleHits[b]++;
        if (dotN + 3 <= DOTS.length) {
            DOTS[dotN++] = (short) Math.max(-500, Math.min(500, Math.round(u * 100)));
            DOTS[dotN++] = (short) Math.max(-300, Math.min(400, Math.round(v * 100)));
            DOTS[dotN++] = (short) (hit ? 1 : 0);
        }
    }

    /** Where a hit landed on their hitbox (cell 0..39, or -1) and its distance, for the heatmap and spread. */
    public static void noteHit(int cell, double reach) {
        if (opponent == null || !counted) return;
        if (cell >= 0 && cell < heat.length) heat[cell]++;
        reachHist[reach < 2.0 ? 0 : reach < 2.5 ? 1 : reach < 2.8 ? 2 : reach < 3.0 ? 3 : 4]++;
    }

    /** An Attack click that hit nothing, during a fight. */
    public static void onMiss(double reach) {
        if (opponent == null) return;
        long now = System.currentTimeMillis();
        if (now - lastActivity > idleEndMs()) return;
        swings++;
        misses++;
        streak = 0;
        HitReg.onMiss();
        if (reach >= 0) {
            missReachSum += reach;
            missReachN++;
            missReachMax = Math.max(missReachMax, reach);
            if (reach > 3.0) overReach++;
        }
        if (track != null) track.event((int) (now - start), 2, 0, Math.max(0, reach));
    }

    /** Every attempt's timing in chat, in or out of a fight (counted in stats only during one). */
    private static void resetChat(Minecraft mc, JumpResets.Attempt a) {
        if (!Prefs.Combat.RESET_CHAT.on() || mc.player == null) return;
        String word = a.result() == JumpResets.Result.OK ? "\u00a7aJump reset"
                : a.result() == JumpResets.Result.EARLY ? "\u00a7cToo early" : "\u00a7cToo late";
        vantage.compat.Mc.chat(Component.literal("\u00a75[Overglow] " + word + " \u00a7f"
                + (a.deltaMs() > 0 ? "+" : "") + a.deltaMs() + " ms"));
    }

    /** A finished jump reset attempt during a fight. */
    private static void onReset(JumpResets.Attempt a, long now) {
        resetsTried++;
        boolean ok = a.result() == JumpResets.Result.OK;
        if (ok) resetsOk++;
        if (resetN == resetMs.length) resetMs = java.util.Arrays.copyOf(resetMs, resetN * 2);
        resetMs[resetN++] = a.deltaMs();
        lastReset = a;
        lastActivity = now;
        HudEvents.reset(a);
        // kind 3 = reset ok, 4 = missed; the "reach" slot carries the timing in ms for the viewers
        if (track != null) track.event((int) (now - start), ok ? 3 : 4, a.result().ordinal(), a.deltaMs());
    }

    /** The opponent's reach on one of their hits is known (or couldn't be judged). */
    private static void oppReachDone(int event, double reach, int why) {
        if (track == null) return;
        int how = track.tier(event) & (Track.T_CRIT | Track.T_SPRINT);
        if (reach < 0) {
            oppReachSkipped++;
            track.update(event, how | why, 0);
            return;
        }
        boolean isLong = reach > OppReach.LONG;
        oppReachN++;
        oppReachSum += reach;
        oppReachMax = Math.max(oppReachMax, reach);
        if (isLong) oppLongHits++;
        track.update(event, how | Track.T_MEASURED | (isLong ? Track.T_LONG : 0), reach);
    }

    public static double oppReachAvg() { return oppReachN == 0 ? 0 : oppReachSum / oppReachN; }

    /** DISCONNECT fires on a network thread: only set a flag there; the next tick closes the fight. */
    public static void markDisconnect() { disconnectPending = true; }

    /** Called every client tick. */
    public static void tick(Minecraft mc) {
        HitReg.tick(mc);
        try {
            KitStats.tick(mc);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("kit stats failed", t);
        }
        if (disconnectPending || mc.player == null) signs(mc);
        if (disconnectPending) { disconnectPending = false; end(FightRecord.ENDED); }
        if (mc.player == null) { lastHealth = -1; JumpResets.tick(null); return; }
        long now = System.currentTimeMillis();
        // absorption hearts count too: a hit that only takes your gap hearts is still damage taken (1.3.3-beta.17)
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        Player opp = targetEntity != null && !targetEntity.isRemoved() ? targetEntity : null;

        if (opponent != null) {
            try {
                OppReach.tick(mc.player, opp, FightTracker::oppReachDone);
            } catch (Throwable t) {
                vantage.Vantage.LOG.debug("opponent reach tracking failed", t);
            }
        }

        // only health the opponent took counts: mobs, fall, fire and poison during a fight are left out
        if (opponent != null && lastHealth >= 0 && health < lastHealth && hurtByOpponent(opp, mc, now)) {
            lastHurtAt = now;
            damageTaken += lastHealth - health;
            taken++;
            combo = 0;
            Taps.onTaken();
            lastActivity = now;
            if (track != null) {
                // was it them, in melee range? Then note how they hit, and measure their reach
                boolean byOpp = opp != null && opp.distanceTo(mc.player) <= 6.0F;
                int how = 0;
                if (byOpp) {
                    if (!opp.onGround() && !Double.isNaN(prevOppY) && opp.getY() - prevOppY < -0.01) how |= Track.T_CRIT;
                    if (opp.isSprinting()) how |= Track.T_SPRINT;
                }
                int ev = track.event((int) (now - start), 1, how, 0);
                if (byOpp) {
                    try {
                        OppReach.start(mc.player, opp, ev);
                    } catch (Throwable t) {
                        vantage.Vantage.LOG.debug("opponent reach start failed", t);
                    }
                }
            }
        }
        // after the killing hit is counted, so the last hit shows in the fight's numbers
        signs(mc);
        lastHealth = health;
        hpAt = (hpAt + 1) % MY_HP.length;
        MY_HP[hpAt] = health;
        THEIR_HP[hpAt] = opp != null && opp.getHealth() > 0 ? opp.getHealth() : -1;
        prevOppY = opp != null ? opp.getY() : Double.NaN;
        if (opp != null) {
            float oh = opp.getHealth();
            oppHp = oh;
            if (oh > 0 && !Float.isNaN(oh)) {
                oppSeenAlive = true;
                oppHpMin = Math.min(oppHpMin, oh);
                oppHpMax = Math.max(oppHpMax, oh);
            }
        }

        JumpResets.Attempt a = JumpResets.tick(mc.player);
        if (a != null) {
            resetChat(mc, a);
            if (opponent != null) onReset(a, now);
        }

        if (opponent == null) return;

        updateDirection(mc);
        Taps.tick(mc, opp);
        trackAim(mc, opp);
        sample(mc, now);

        FightJudge.Verdict v = look(mc, now);
        if (v != FightJudge.Verdict.NONE) {
            boolean youDied = mc.player.isDeadOrDying();
            String killer = v == FightJudge.Verdict.OVER && youDied && now - judge.lastOtherHurtYou() <= FightJudge.CREDIT_MS ? judge.otherWhoHurtYou() : null;
            end(result(v));
            if (killer != null) lostTo(mc, killer, now);
            return;
        }
        if (pendingVerdict != FightJudge.Verdict.NONE && now - pendingAt >= CONFIRM_MS) {
            // a teleport or vanish only ends the fight if they don't turn up again near you (1.3.6-beta.1)
            FightJudge.Verdict g = pendingVerdict;
            pendingVerdict = FightJudge.Verdict.NONE;
            if (!stillFighting(mc)) { endingWeak = true; end(result(g)); return; }
        }
        if (now - lastActivity > idleEndMs()) end(FightRecord.ENDED);
    }

    // ------------------------------------------------------------------ who won

    /*
     * The rule (KwamiX): killing the player you're in combat with is a WIN, dying to them is a LOSS, and neither is
     * Ended. Rewritten in 1.3.14-beta.3. FightJudge decides who a death belongs to and KillText reads messages; this
     * part collects the signs:
     *  - deaths: health at 0, the server's death event, the death screen packet, a respawn packet
     *  - who hurt whom last, from the server's damage events (a third player's kill isn't yours)
     *  - every line since the last tick from chat, the action bar and titles, not just the newest one
     *  - someone leaving, which is never a kill
     * Fights filed in the last seconds stay on RECENT, so a late kill message or death still sets their result, also
     * when you're already fighting someone else.
     */

    private static FightJudge judge = new FightJudge();

    /** A fight filed a moment ago whose result may still come in. */
    private record Filed(FightRecord record, FightJudge judge, java.util.UUID uuid, long at) {}

    private static final java.util.ArrayDeque<Filed> RECENT = new java.util.ArrayDeque<>();
    private static final long RECENT_MS = 15000;

    /** Signs from the network thread or the game's packet handling, taken in order on the next tick. */
    private sealed interface Sign {
        record Line(String text) implements Sign {}
        record Death(java.util.UUID who) implements Sign {}
        /** The death screen packet: you died, with the death message. */
        record DeathScreen(String text) implements Sign {}
        /** You were put in a world after dying (not a portal, not another server). */
        record Respawn() implements Sign {}
        /** You were sent to another server or a new world. */
        record NewWorld() implements Sign {}
    }

    private static final java.util.concurrent.ConcurrentLinkedQueue<Sign> SIGNS = new java.util.concurrent.ConcurrentLinkedQueue<>();

    /**
     * A weak sign (1.3.6-beta.1): someone teleported or vanished, with no death, message or spectator mode to back it
     * up. A pearl, a wind charge or running out of sight looks the same, so it waits {@link #CONFIRM_MS} for a better
     * sign and is dropped if the opponent is still alive and near you.
     */
    private static boolean endingWeak;
    private static FightJudge.Verdict pendingVerdict = FightJudge.Verdict.NONE;
    private static long pendingAt;
    static final long CONFIRM_MS = 2500;

    /** Your health and theirs over the last second: a server that hides a death heals you as it moves you. */
    private static final float[] MY_HP = new float[20], THEIR_HP = new float[20];
    private static int hpAt;
    /** When either of you was last moved a long way at once, or they dropped out of sight. */
    private static long youMovedAt, theyMovedAt;

    /**
     * One of you was healed, respawned or made a spectator, which is how a server hides a death (1.3.14-beta.17). At the
     * end of a duel it often happens to both, winner too, so this waits a moment to see if the other one gets the same.
     */
    private static FightJudge.Verdict claim = FightJudge.Verdict.NONE;
    private static boolean claimYou;
    private static long claimAt;
    private static float claimMine, claimTheirs;
    static final long CLAIM_MS = 300;

    private static void claim(FightJudge.Verdict v, boolean you, long now, float mine) {
        claim = v;
        claimYou = you;
        claimAt = now;
        claimMine = mine;
        claimTheirs = shownHp();
    }

    private static float lowest(float[] hp) {
        float min = Float.MAX_VALUE;
        for (float v : hp) if (v >= 0) min = Math.min(min, v);
        return min == Float.MAX_VALUE ? -1 : min;
    }

    private static double prevYouX = Double.NaN, prevYouZ, prevOppX = Double.NaN, prevOppZ;
    private static long lastHurtAt;
    private static float oppHp = -1, oppHpMin, oppHpMax;
    /** Their health has been seen above 0 this fight: a server that hides health (always 0) can't read as a kill. */
    private static boolean oppSeenAlive;
    /** When the opponent dropped out of your world, 0 while they're there. */
    private static long oppGoneAt;
    private static double oppGoneDist;
    /** You were hit first and haven't hit back: only a loss is worth saving. */
    private static boolean startedByThem;

    /** Every received packet, on the network thread (ConnectionMixin): deaths, respawns and titles. */
    public static void onPacket(Object packet) {
        if (packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket p) {
            Minecraft mc = Minecraft.getInstance();
            Player me = mc.player;
            if (me != null && me.getId() == p.playerId()) SIGNS.add(new Sign.DeathScreen(p.message().getString()));
        } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundRespawnPacket p) {
            SIGNS.add(p.dataToKeep() == 0 ? new Sign.Respawn() : new Sign.NewWorld());
        } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundLoginPacket) {
            SIGNS.add(new Sign.NewWorld());
        } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket p) {
            SIGNS.add(new Sign.Line(p.text().getString()));
        } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket p) {
            SIGNS.add(new Sign.Line(p.text().getString()));
        }
        if (SIGNS.size() > 512) SIGNS.poll();   // the game is paused or loading: keep the newest
    }

    /** A system message, from chat or the action bar. */
    public static void onChat(String text) {
        if (text != null && !text.isBlank()) SIGNS.add(new Sign.Line(text));
    }

    /** The server says this entity died (entity event 3). */
    public static void onDeathEvent(net.minecraft.world.entity.Entity e) {
        if (e instanceof Player p && !(p instanceof ReplayActor)) SIGNS.add(new Sign.Death(p.getUUID()));
    }

    /**
     * The server says a player was hurt (you or anyone else), by this entity (a projectile's shooter counts as them), or
     * null when it was the world. Keeps who hurt whom last, and starts a fight when a player hits you first.
     */
    public static void onDamage(Player victim, net.minecraft.world.entity.Entity by, String type) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || victim instanceof ReplayActor) return;
        long now = System.currentTimeMillis();
        if (victim == mc.player) {
            // crystals and anchors set off without an owner: theirs when they're fighting you up close
            if (by == null && ownerless(type) && targetEntity != null && !targetEntity.isRemoved()
                    && targetEntity.distanceTo(mc.player) <= 12) by = targetEntity;
            onHurtBy(by);
            if (!(by instanceof Player attacker) || !isRealPlayer(attacker)) return;
            boolean mine = opponent != null && isOpponent(attacker);
            if (!mine && (opponent == null || now - lastActivity > SWITCH_MS)) {
                if (opponent != null) end(FightRecord.ENDED);
                begin(Store.opponentFor(attacker), attacker, now);
                startedByThem = true;
                judge = new FightJudge();
                mine = true;
            }
            if (mine) {
                targetEntity = attacker;
                lastHurtAt = now;
                lastActivity = now;
                judge.theyHurtYou(now);
            } else judge.otherHurtYou(now, attacker.getName().getString());
            for (Filed f : RECENT) {
                if (f.uuid.equals(attacker.getUUID())) f.judge.theyHurtYou(now);
                else f.judge.otherHurtYou(now, attacker.getName().getString());
            }
            return;
        }
        if (!(by instanceof Player attacker)) return;
        boolean byYou = attacker == mc.player;
        if (opponent != null && isOpponent(victim)) {
            if (byYou) judge.youHurtThem(now);
            else if (attacker != victim) judge.otherHurtThem(now);
        }
        for (Filed f : RECENT) {
            if (!f.uuid.equals(victim.getUUID())) continue;
            if (byYou) f.judge.youHurtThem(now);
            else if (attacker != victim) f.judge.otherHurtThem(now);
        }
    }

    /** Someone else hitting you takes over the fight once your opponent has been quiet this long. */
    private static final long SWITCH_MS = 5000;

    /** Damage with no attacker that a player can still have caused. */
    private static boolean ownerless(String type) {
        return type != null && (type.contains("explosion") || type.contains("respawn_point") || type.equals("generic") || type.equals("minecraft:generic"));
    }

    private static boolean isOpponent(Player p) {
        return opponent != null && (p.getUUID().toString().equals(opponent.uuid) || p.getName().getString().equals(opponent.name));
    }

    /** Everyone on the player list, lower case. */
    private static java.util.Set<String> online(Minecraft mc) {
        java.util.Set<String> out = new java.util.HashSet<>();
        var conn = mc.getConnection();
        if (conn != null) for (var i : conn.getOnlinePlayers()) out.add(i.getProfile().name().toLowerCase(java.util.Locale.ROOT));
        return out;
    }

    private static boolean onPlayerList(Minecraft mc, String uuid) {
        try {
            var conn = mc.getConnection();
            return conn == null || uuid == null || uuid.startsWith("name:") || conn.getPlayerInfo(java.util.UUID.fromString(uuid)) != null;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static void signs(Minecraft mc) {
        try {
            readSigns(mc, System.currentTimeMillis());
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("reading a fight's result failed", t);
        }
    }

    /** Hitting a body: the fight with them was just decided and they haven't respawned. */
    private static boolean justDied(Player target) {
        if (!target.isDeadOrDying()) return false;
        for (Filed f : RECENT) if (f.uuid.equals(target.getUUID()) && f.record.result == FightRecord.WIN) return true;
        return false;
    }

    /** Takes the signs that came in since the last tick: first for the current fight, then for ones just filed. */
    private static void readSigns(Minecraft mc, long now) {
        while (!RECENT.isEmpty() && now - RECENT.peekFirst().at > RECENT_MS) RECENT.pollFirst();
        if (SIGNS.isEmpty()) return;
        if (opponent == null && RECENT.isEmpty()) { SIGNS.clear(); return; }
        String you = mc.player != null ? mc.player.getName().getString() : mc.getUser().getName();
        java.util.Set<String> online = null;
        for (Sign s; (s = SIGNS.poll()) != null; ) {
            if (online == null && (s instanceof Sign.Line || s instanceof Sign.DeathScreen)) online = online(mc);
            boolean settled = false;
            if (opponent != null) {
                FightJudge.Verdict v = judgeSign(s, judge, opponent.name, opponent.uuid, you, online, now);
                if (v != FightJudge.Verdict.NONE) {
                    settled = v != FightJudge.Verdict.OVER;
                    String killer = v == FightJudge.Verdict.OVER && youDiedBy(s, you, opponent.name, online) ? judge.otherWhoHurtYou() : null;
                    boolean theirs = killer != null && now - judge.lastOtherHurtYou() <= FightJudge.CREDIT_MS;
                    end(result(v));
                    if (theirs) settled = lostTo(mc, killer, now);
                }
            }
            if (settled) continue;
            for (var it = RECENT.descendingIterator(); it.hasNext(); ) {   // newest first: after a quick rematch it's about that one
                Filed f = it.next();
                if (f.record.result != FightRecord.ENDED && !f.record.weakEnd) continue;
                FightJudge.Verdict v = judgeSign(s, f.judge, f.record.opponent, f.uuid.toString(), you, online, now);
                if (v == FightJudge.Verdict.WIN || v == FightJudge.Verdict.LOSS) { correct(f.record, result(v)); break; }
            }
        }
    }

    private static boolean youDiedBy(Sign s, String you, String opp, java.util.Set<String> online) {
        if (s instanceof Sign.DeathScreen || s instanceof Sign.Respawn) return true;
        if (s instanceof Sign.Line l) {
            KillText.Says w = KillText.read(l.text, you, opp, online);
            return w == KillText.Says.YOU_DIED || w == KillText.Says.YOU_DIED_TO_OTHER;
        }
        return false;
    }

    /** A third player killed you while you fought someone else: that's a loss to them. */
    private static boolean lostTo(Minecraft mc, String name, long now) {
        if (mc.level == null) return false;
        for (Player p : mc.level.players()) {
            if (p == mc.player || !p.getName().getString().equals(name) || !isRealPlayer(p)) continue;
            begin(Store.opponentFor(p), p, now);
            taken = 1;
            end(FightRecord.LOSS);
            return true;
        }
        return false;
    }

    private static FightJudge.Verdict judgeSign(Sign s, FightJudge j, String name, String uuid, String you, java.util.Set<String> online, long now) {
        if (s instanceof Sign.Line l) return j.text(KillText.read(l.text, you, name, online), now);
        if (s instanceof Sign.Death d) return d.who.toString().equals(uuid) ? j.theyDied(now) : FightJudge.Verdict.NONE;
        if (s instanceof Sign.DeathScreen d) {
            KillText.Says w = KillText.read(d.text, you, name, online);
            return w == KillText.Says.THEY_KILLED_YOU || w == KillText.Says.YOU_DIED_TO_OTHER ? j.text(w, now) : j.youDied(now);
        }
        // a respawn with nothing kept is a death, but only if you were hurt: some servers send one to change your world
        if (s instanceof Sign.Respawn) return now - j.lastTheyHurtYou() <= 3000 && lowest(MY_HP) <= 8 ? j.youDied(now) : FightJudge.Verdict.NONE;
        return FightJudge.Verdict.NONE;
    }

    private static int result(FightJudge.Verdict v) {
        return v == FightJudge.Verdict.WIN ? FightRecord.WIN : v == FightJudge.Verdict.LOSS ? FightRecord.LOSS : FightRecord.ENDED;
    }

    private static void correct(FightRecord f, int r) {
        boolean open = f.result == FightRecord.ENDED;
        f.result = r;
        f.weakEnd = false;
        // bump the fights revision too, so the rank counts this result now and not on your next fight
        Store.fightChanged();
        if (open) vantage.remote.Live.fightEnded(f);
    }

    /** Is the opponent still alive, in the world and within 32 blocks of you? */
    private static boolean stillFighting(Minecraft mc) {
        if (mc.player == null || mc.level == null || opponent == null) return false;
        if (mc.player.isDeadOrDying() || mc.player.isSpectator()) return false;
        Player p = findOpponent(mc, null);
        return p != null && p.distanceTo(mc.player) < 32;
    }

    /** The opponent alive in your world, other than the object {@code not}, or null. */
    private static Player findOpponent(Minecraft mc, Player not) {
        if (mc.level == null || opponent == null) return null;
        for (Player p : mc.level.players()) {
            if (p == not || p == mc.player || p.isRemoved() || p.isSpectator() || p.isDeadOrDying()) continue;
            if (isOpponent(p)) return p;
        }
        return null;
    }

    /** What you can see this tick: NONE while the fight goes on. Guesses go to {@link #guess}. */
    private static FightJudge.Verdict look(Minecraft mc, long now) {
        Player me = mc.player, opp = targetEntity;
        if (me.isDeadOrDying() || me.getHealth() <= 0) return judge.youDied(now);

        boolean gone = opp == null || opp.isRemoved();
        // health at 0 counts even once they're gone: with instant respawn the body is removed the tick it dies
        if (opp != null && oppSeenAlive && (opp.getHealth() <= 0 || opp.isDeadOrDying())) return judge.theyDied(now);

        boolean onList = onPlayerList(mc, opponent.uuid);
        if (!onList && !judge.leftBefore(now)) judge.theyLeft(now);
        if (gone) {
            if (oppGoneAt == 0) {
                oppGoneAt = theyMovedAt = now;
                oppGoneDist = opp == null ? 999 : Math.hypot(opp.getX() - me.getX(), opp.getZ() - me.getZ());
            }
            Player back = findOpponent(mc, opp);
            if (back != null) {
                // the same player as a new entity. Close by and right after your hit, that's a respawn; from far away
                // they only came back into view
                boolean respawn = oppGoneDist < 40 && oppGoneAt - judge.lastYouHurtThem() <= 1500 && now - oppGoneAt <= 5000 && lowHealth();
                targetEntity = back;
                oppGoneAt = 0;
                prevOppX = Double.NaN;
                if (respawn && claim == FightJudge.Verdict.NONE) claim(judge.theyDied(now), false, now, lowest(MY_HP));
                oppSeenAlive = false;
                gone = false;
                opp = back;
            }
        } else oppGoneAt = 0;

        boolean youJumped = !Double.isNaN(prevYouX) && Math.hypot(me.getX() - prevYouX, me.getZ() - prevYouZ) > 16;
        prevYouX = me.getX();
        prevYouZ = me.getZ();
        boolean oppJumped = false;
        if (!gone) {
            oppJumped = !Double.isNaN(prevOppX) && Math.hypot(opp.getX() - prevOppX, opp.getZ() - prevOppZ) > 16;
            prevOppX = opp.getX();
            prevOppZ = opp.getZ();
        }

        if (youJumped) youMovedAt = now;
        if (oppJumped) theyMovedAt = now;
        float mine = lowest(MY_HP);

        // spectator mode right after a hit is how duel servers hide a death
        boolean youWatch = me.isSpectator(), theyWatch = !gone && opp.isSpectator();
        if (claim == FightJudge.Verdict.NONE) {
            if (youWatch) claim(now - judge.lastTheyHurtYou() <= 3000 ? judge.youDied(now) : FightJudge.Verdict.OVER, true, now, mine);
            else if (theyWatch) claim(now - judge.lastYouHurtThem() <= 3000 ? judge.theyDied(now) : FightJudge.Verdict.OVER, false, now, mine);
            // healed to full in the moment of a teleport: a death the server caught
            else if (youJumped && mine >= 0 && mine <= 8 && lastHealth >= mine + 8 && now - judge.lastTheyHurtYou() <= 1500) claim(judge.youDied(now), true, now, mine);
            else if (oppJumped && lowHealth() && shownHp() >= 0 && oppHp - shownHp() >= 8 && now - judge.lastYouHurtThem() <= 1500) claim(judge.theyDied(now), false, now, mine);
        }
        if (claim != FightJudge.Verdict.NONE) {
            boolean both = claimYou ? theyWatch || theyMovedAt >= claimAt - CLAIM_MS : youWatch || youMovedAt >= claimAt - CLAIM_MS;
            if (!both && now - claimAt < CLAIM_MS) return FightJudge.Verdict.NONE;
            endingWeak = true;   // a message that comes later knows better
            return both ? orOver(judge.roundReset(claimAt, claimMine, claimTheirs)) : claim;
        }

        // the rest are guesses, which wait to be confirmed: a pearl or running off looks the same. Both of you moved
        // within a second (not always the same tick) is a round that ended
        if ((youJumped || oppJumped || oppGoneAt == now) && Math.abs(youMovedAt - theyMovedAt) <= 1000) guess(judge.roundReset(now, mine, shownHp()), now);
        else if (gone && !onList) guess(FightJudge.Verdict.OVER, now);
        return FightJudge.Verdict.NONE;
    }

    private static FightJudge.Verdict orOver(FightJudge.Verdict v) { return v == FightJudge.Verdict.NONE ? FightJudge.Verdict.OVER : v; }

    private static void guess(FightJudge.Verdict v, long now) {
        if (v == FightJudge.Verdict.NONE || pendingVerdict != FightJudge.Verdict.NONE) return;
        pendingVerdict = v;
        pendingAt = now;
    }

    /** Their lowest health in the last second, or -1 when the server hides it (it never changes while you hit them). */
    private static float shownHp() {
        return !oppSeenAlive || hits > 1 && oppHpMin == oppHpMax ? -1 : lowest(THEIR_HP);
    }

    private static boolean lowHealth() {
        float hp = shownHp();
        return hp < 0 || hp <= 10;
    }

    /** Reads a kill or result message on its own: WIN, LOSS, or ENDED if it's not about this fight. */
    public static int readChat(String raw, String you, String opp) {
        return switch (KillText.read(raw, you, opp)) {
            case YOU_KILLED_THEM, THEY_DIED, YOU_WON -> FightRecord.WIN;
            case THEY_KILLED_YOU, YOU_DIED, YOU_LOST -> FightRecord.LOSS;
            default -> FightRecord.ENDED;
        };
    }

    // ------------------------------------------------------------------ internals

    private static void begin(Opponent o, Player target, long now) {
        opponent = o;
        start = now;
        hits = swings = misses = crits = sprints = threeBlock = taken = 0;
        resetsOk = resetsTried = overReach = 0;
        trackTicks = trackOn = 0;
        HitReg.resetFight();
        prevYouX = Double.NaN;
        prevOppX = Double.NaN;
        pendingVerdict = claim = FightJudge.Verdict.NONE;
        judge = new FightJudge();
        startedByThem = false;
        lastHurtAt = 0;
        oppHp = -1;
        youMovedAt = 0;
        theyMovedAt = -100000;
        java.util.Arrays.fill(MY_HP, -1);
        java.util.Arrays.fill(THEIR_HP, -1);
        oppHpMin = Float.MAX_VALUE;
        oppHpMax = 0;
        oppSeenAlive = false;
        oppGoneAt = 0;
        java.util.Arrays.fill(aim, 0);
        java.util.Arrays.fill(heat, 0);
        java.util.Arrays.fill(angleHits, 0);
        java.util.Arrays.fill(angleSwings, 0);
        dotN = 0;
        java.util.Arrays.fill(reachHist, 0);
        missReachSum = missReachMax = 0;
        missReachN = 0;
        intervalSum = 0;
        intervalN = 0;
        prevHitForInterval = 0;
        resetN = 0;
        lastReset = null;
        KitStats.reset();
        Taps.reset();

        combo = bestCombo = streak = bestStreak = 0;
        reachSum = reachMax = damageTaken = damageDealt = 0;
        dmgHits = chargeSum = sweeps = 0;
        oppReachN = oppLongHits = oppReachSkipped = 0;
        oppReachSum = oppReachMax = 0;
        prevOppY = Double.NaN;
        OppReach.reset();
        lastHitAt = 0;
        histN = 0;
        direction = Direction.IDLE;
        targetEntity = target;
        beginTrack(target);
        try {
            vantage.coach.Coach.onFightStart(target);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("coach fight start failed", t);
        }
        remind(o);
        vantage.session.SessionRecorder.marker(vantage.session.SessionInfo.M_FIGHT, "Fight vs " + o.name);
    }

    /** Opponent's own speed toward (+) or away from (-) you over the last 5 ticks. */
    private static void updateDirection(Minecraft mc) {
        if (targetEntity == null || targetEntity.isRemoved() || mc.player == null) return;
        System.arraycopy(histX, 0, histX, 1, histX.length - 1);
        System.arraycopy(histZ, 0, histZ, 1, histZ.length - 1);
        histX[0] = targetEntity.getX();
        histZ[0] = targetEntity.getZ();
        histN = Math.min(histN + 1, histX.length);
        if (histN < histX.length) return;

        double mx = histX[0] - histX[5], mz = histZ[0] - histZ[5];          // their movement over 0.25 s
        double tx = mc.player.getX() - histX[0], tz = mc.player.getZ() - histZ[0]; // them -> you
        double len = Math.sqrt(tx * tx + tz * tz);
        if (len < 1e-3) return;
        double speed = (mx * tx + mz * tz) / len / 0.25;                     // blocks per second toward you
        double th = Prefs.Combat.STOPLIGHT.i() / 10.0;
        direction = speed > th ? Direction.FORWARD : speed < -th ? Direction.BACKWARD : Direction.IDLE;
    }

    /** Any Attack click by you (hit or miss), for the swing animation in the 3D replay. */
    public static void noteSwing() { youSwungThisTick = true; }

    private static void beginTrack(Player target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        originX = mc.player.getX();
        originY = mc.player.getY();
        originZ = mc.player.getZ();
        try {
            dimension = Mc.dimension(mc.level);
        } catch (Throwable t) {
            dimension = "unknown";
        }
        lastOpp = snap(target);
        prevOppSwinging = vantage.compat.Mc.swinging(target);
        prevOppSwingTime = vantage.compat.Mc.swingTime(target);
        prevOppHurt = target.hurtTime;
        prevYouHurt = mc.player.hurtTime;
        youSwungThisTick = false;
        gearYou = ReplayItems.gearIds(mc.player);
        gearOpp = ReplayItems.gearIds(target);
        liveYou = ReplayItems.gearStacks(mc.player);
        liveOpp = ReplayItems.gearStacks(target);
        track = new Track();
        extraSlots.clear();
        stopTape = false;
        lastTapeYouX = Double.NaN;
        tape = new WorldTape(mc.level, (int) Math.floor(originX), (int) Math.floor(originY), (int) Math.floor(originZ),
                Prefs.Replay.CAPTURE_CHUNKS.i(), Prefs.Replay.CAPTURE_BELOW.i(), Prefs.Replay.CAPTURE_ABOVE.i());
        tape.around(0, mc.player.getX(), mc.player.getY(), mc.player.getZ());
        tape.around(1, target.getX(), target.getY(), target.getZ());
        sample(mc, start);
    }

    /** Furthest they can be (eyes to their box) for a tick to count toward tracking: a step or two past reach. */
    private static final double TRACK_RANGE = 6.0;
    /** How far your crosshair can be from their centre before you're counted as doing something else (running, potting, placing). */
    private static final float TRACK_FACING = 60f;

    /**
     * Once a tick in a fight: is your crosshair on their hitbox? Only ticks where you're actually fighting them
     * count: they're within 6 blocks and visible, no menu is open, you aren't eating, drinking, blocking or
     * drawing a bow, and you're roughly facing them (not turned away to run, pot or place blocks).
     */
    private static void trackAim(Minecraft mc, Player opp) {
        if (opp == null || opp.isRemoved() || opp.isInvisible() || !opp.isAlive() || Mc.screen() != null) return;
        Player me = mc.player;
        if (me == null || !me.isAlive() || me.isSpectator() || me.isUsingItem()) return;
        try {
            if (Math.sqrt(opp.getBoundingBox().distanceToSqr(me.getEyePosition())) > TRACK_RANGE) return;
            boolean on = AimTrack.onBox(me, opp);
            if (!on) {
                AimTrack.Aim a = AimTrack.aim(me, opp);
                if (a == null || a.u() > 8 || Math.hypot(a.yawOff(), a.pitchOff()) > TRACK_FACING) return;
            }
            trackTicks++;
            if (on) trackOn++;
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("aim tracking failed", t);
        }
    }

    private static Track.Snap snap(Player p) {
        return new Track.Snap(p.getX() - originX, p.getY() - originY, p.getZ() - originZ,
                p.getYRot(), p.getXRot(), p.getYHeadRot(), ReplayItems.mainHandId(p));
    }

    private static void sample(Minecraft mc, long now) {
        if (track == null || mc.player == null) return;
        int flags = 0;
        if (youSwungThisTick) flags |= Track.F_YOU_SWING;
        youSwungThisTick = false;
        if (mc.player.getPose() == Pose.CROUCHING) flags |= Track.F_YOU_CROUCH;
        int youHurt = mc.player.hurtTime;
        if (youHurt > prevYouHurt) flags |= Track.F_YOU_HURT;
        prevYouHurt = youHurt;

        Player opp = targetEntity;
        if (opp != null && !opp.isRemoved()) {
            lastOpp = snap(opp);
            boolean sw = vantage.compat.Mc.swinging(opp);
            int st = vantage.compat.Mc.swingTime(opp);
            if (sw && (!prevOppSwinging || st < prevOppSwingTime)) flags |= Track.F_OPP_SWING;
            prevOppSwinging = sw;
            prevOppSwingTime = st;
            if (opp.getPose() == Pose.CROUCHING) flags |= Track.F_OPP_CROUCH;
            int oh = opp.hurtTime;
            if (oh > prevOppHurt) flags |= Track.F_OPP_HURT;
            prevOppHurt = oh;
        }
        int t = (int) (now - start);
        track.sample(t, snap(mc.player), lastOpp, flags);
        try {
            float oppHp = opp != null && !opp.isRemoved() ? opp.getHealth() : -1;
            track.health(mc.player.getHealth(), oppHp);
        } catch (Throwable ignored) {
        }
        try {
            track.hud(vantage.replay.ReplayHud.of(mc.player));
        } catch (Throwable ignored) {
        }
        sampleExtras(mc, opp);

        if (tape != null && mc.level != null) {
            try {
                if (!tape.sameLevel(mc.level)) {
                    stopTape = true;   // you changed world: keep what was recorded, stop recording
                } else if (!stopTape) {
                    follow(0, mc.player);
                    if (opp != null && !opp.isRemoved()) follow(1, opp);
                    tape.tick(t);
                }
            } catch (Throwable e) {
                vantage.Vantage.LOG.warn("Block recording stopped", e);
                stopTape = true;
            }
        }
        lastTapeYouX = mc.player.getX();
        lastTapeYouZ = mc.player.getZ();
    }

    private static boolean stopTape;
    private static double lastTapeYouX = Double.NaN, lastTapeYouZ;

    /** Records blocks around a fighter, unless they just teleported (a respawn or the end of a duel). */
    private static void follow(int slot, Player p) {
        if (!tape.near(p.getX(), p.getZ())) return;
        if (p == Minecraft.getInstance().player && !Double.isNaN(lastTapeYouX)
                && Math.hypot(p.getX() - lastTapeYouX, p.getZ() - lastTapeYouZ) > 8) {
            stopTape = true;   // you were teleported: the fight is over as far as blocks go
            return;
        }
        tape.around(slot, p.getX(), p.getY(), p.getZ());
    }

    /** Records other players within reach of the fight (teammates, third parties, spectators in survival). */
    private static void sampleExtras(Minecraft mc, Player opp) {
        if (mc.level == null) return;
        for (Player p : mc.level.players()) {
            if (p == mc.player || p == opp || p.isRemoved() || p instanceof ReplayActor || p.isSpectator()) continue;
            double d = Math.min(p.distanceTo(mc.player), opp != null ? p.distanceTo(opp) : Double.MAX_VALUE);
            int[] st = extraSlots.get(p.getUUID());
            if (Prefs.Replay.NEARBY.i() == 0 || d > Prefs.Replay.NEARBY.i()) continue;
            if (st == null) {
                int slot = track.addExtra(p.getName().getString(), p.getUUID().toString(), ReplayItems.gearIds(p));
                if (slot < 0) continue;
                st = new int[]{slot, vantage.compat.Mc.swinging(p) ? 1 : 0, vantage.compat.Mc.swingTime(p), p.hurtTime};
                extraSlots.put(p.getUUID(), st);
                ReplayActor.rememberSkin(p.getUUID().toString());
            }
            int flags = 0;
            boolean sw = vantage.compat.Mc.swinging(p);
            if (sw && (st[1] == 0 || vantage.compat.Mc.swingTime(p) < st[2])) flags |= FightRecord.Extra.X_SWING;
            st[1] = sw ? 1 : 0;
            st[2] = vantage.compat.Mc.swingTime(p);
            if (p.getPose() == Pose.CROUCHING) flags |= FightRecord.Extra.X_CROUCH;
            if (p.hurtTime > st[3]) flags |= FightRecord.Extra.X_HURT;
            st[3] = p.hurtTime;
            track.extra(st[0], snap(p), flags);
        }
    }

    public static void end() { end(FightRecord.ENDED); }

    public static void end(int result) {
        if (opponent == null) return;
        if (result == FightRecord.ENDED && startedByThem && hits == 0) {
            // someone hit you, you never hit back and nobody died: not worth a page in your fight logs
            opponent = null;
            track = null;
            tape = null;
            targetEntity = null;
            endingWeak = false;   // it was about this fight, not the next one
            return;
        }
        long endAt = result == FightRecord.ENDED ? lastActivity : System.currentTimeMillis();

        vantage.tweaks.Cues.fight(result);
        FightRecord r = new FightRecord();
        r.opponent = opponent.name;
        r.start = start;
        r.durationMs = Math.max(0, endAt - start);
        r.result = result;
        r.weakEnd = endingWeak;
        endingWeak = false;
        r.hitsDealt = hits;
        r.swings = swings;
        r.misses = misses;
        r.crits = crits;
        r.sprints = sprints;
        r.threeBlock = threeBlock;
        r.taken = taken;
        r.bestCombo = bestCombo;
        r.bestStreak = bestStreak;
        r.reachAvg = Math.round(reachAvg() * 100.0) / 100.0;
        r.reachMax = Math.round(reachMax * 100.0) / 100.0;
        r.damageTaken = damageTaken;
        r.damageDealt = Math.round(damageDealt * 10) / 10.0;
        r.dmgHits = dmgHits;
        r.chargeSum = chargeSum;
        r.sweeps = sweeps;
        r.trackTicks = trackTicks;
        r.trackOn = trackOn;
        Taps.flush();
        r.tapHits = Taps.windows;
        r.taps = Taps.taps;
        r.wTaps = Taps.wTaps;
        r.sTaps = Taps.sTaps;
        r.tapsOnTime = Taps.onTime;
        r.tapsKept = Taps.kept;
        r.crowded = Taps.crowded;
        r.resetsOk = resetsOk;
        r.regOk = HitReg.ok;
        r.regFail = HitReg.fail;
        r.regCooldown = HitReg.cooldown;
        r.regDelay = HitReg.delayAvg();
        r.resetsTried = resetsTried;
        r.resetMs = java.util.Arrays.copyOf(resetMs, resetN);
        r.intervalAvg = intervalAvg();
        r.heat = heat.clone();
        r.dots = java.util.Arrays.copyOf(DOTS, dotN);
        r.angleHits = angleHits.clone();
        r.angleSwings = angleSwings.clone();
        r.reachHist = reachHist.clone();
        r.mode = vantage.coach.ModeDetect.playing().name(); // the kit the HUD shows, even if the mode switch waits for the fight to end
        r.aim = aim.clone();
        r.missReachAvg = Math.round(missReachAvg() * 100.0) / 100.0;
        r.missReachMax = Math.round(missReachMax * 100.0) / 100.0;
        r.overReach = overReach;
        KitStats.writeTo(r);
        try {
            OppReach.flush(FightTracker::oppReachDone);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("opponent reach flush failed", t);
        }
        r.oppReachN = oppReachN;
        r.oppReachAvg = Math.round(oppReachAvg() * 100.0) / 100.0;
        r.oppReachMax = Math.round(oppReachMax * 100.0) / 100.0;
        r.oppLongHits = oppLongHits;
        if (track != null) {
            track.exportTo(r, (int) r.durationMs + 1000);
            r.dimension = dimension;
            r.originX = originX;
            r.originY = originY;
            r.originZ = originZ;
            r.pGear = gearYou;
            r.oGear = gearOpp;
            r.liveGearYou = liveYou;
            r.liveGearOpp = liveOpp;
            saveArena(r);
        }
        r.opponentUuid = opponent.uuid != null && !opponent.uuid.startsWith("name:") ? opponent.uuid : null;
        ReplayActor.rememberSkin(r.opponentUuid);
        String why = null;
        try {
            why = vantage.coach.Coach.onFightEnd(r);
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("coach review failed", t);
        }
        Store.addFight(r);
        vantage.remote.Live.fightEnded(r);
        final String coachWhy = why;
        vantage.session.SessionRecorder.marker(result == FightRecord.WIN ? vantage.session.SessionInfo.M_WIN
                : result == FightRecord.LOSS ? vantage.session.SessionInfo.M_LOSS : vantage.session.SessionInfo.M_FIGHT_END,
                (result == FightRecord.WIN ? "Won vs " : result == FightRecord.LOSS ? "Lost vs " : "Fight ended vs ") + r.opponent
                + (coachWhy != null ? " \u00b7 " + coachWhy : ""));

        opponent.fights++;
        java.util.UUID id = targetEntity != null ? targetEntity.getUUID() : null;
        if (id != null) {
            RECENT.addLast(new Filed(r, judge, id, System.currentTimeMillis()));
            if (RECENT.size() > 8) RECENT.pollFirst();
        }
        opponent.damageTaken += damageTaken;

        opponent = null;
        track = null;
        targetEntity = null;
        Store.saveIfDirty();

        HudEvents.summary(r);
        chatSummary(r);
    }

    /**
     * Saves the blocks recorded during the fight, so the 3D replay can rebuild them anywhere.
     * Building the arena copies every captured section (up to ~25 MB), so it happens on the IO
     * thread together with the write. It used to run here, on the game thread, at the moment of the
     * kill. The tape only holds plain arrays by now and is no longer touched by this class.
     */
    private static void saveArena(FightRecord r) {
        WorldTape tp = tape;
        tape = null;
        if (tp == null || !r.has3d()) return;
        String name = r.start + ".arena";
        r.arena = name;
        r.arenaJob = vantage.data.Io.submit(() -> {
            try {
                Arena a = tp.finish();
                if (a != null) a.save(name);
                return a;
            } catch (Throwable t) {
                vantage.Vantage.LOG.warn("Could not save the arena", t);
                return null;
            }
        });
    }

    private static void chatSummary(FightRecord r) {
        if (!Prefs.Combat.CHAT_SUMMARY.on() || !Prefs.Combat.chat()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String color = r.result == FightRecord.WIN ? "\u00a7a" : r.result == FightRecord.LOSS ? "\u00a7c" : "\u00a77";
        int acc = r.accuracy();
        // kits without sword fighting (Crystal) skip the sword numbers and show their own
        boolean sword = vantage.coach.Profile.swordNumbers(vantage.coach.Profile.kitOf(r));
        String line = color + "\u00a7l" + r.resultText() + " \u00a77vs \u00a7f" + r.opponent
                + (sword ? swordPart(r, acc) : "")
                + kitPart(r)
                + (r.dmgHits > 0 ? String.format(" \u00a78\u00b7 \u00a77dmg \u00a7f%.1f\u00a77/\u00a7c%.1f \u2764", r.damageDealt / 2.0, r.damageTaken / 2.0) : "")
                + " \u00a78\u00b7 \u00a77" + Theme.clock(r.durationMs);
        Mc.chat(Component.literal(line));
        // the fight's own results, graded F to S (1.3.13)
        try {
            vantage.coach.Profile.FightGrades g = vantage.coach.Profile.fightGrades(r);
            if (!g.empty() && g.overall() >= 0) {
                StringBuilder b = new StringBuilder("\u00a78\u00bb \u00a77Fight grade ").append(letterCode(g.overall()))
                        .append(vantage.coach.Profile.letter(g.overall())).append(" \u00a78\u00b7");
                for (int i = 0; i < g.skills().length && i < 8; i++)
                    b.append(i == 0 ? " " : "\u00a78, ").append("\u00a77").append(vantage.coach.Profile.SKILLS[g.skills()[i]]).append(' ')
                            .append(letterCode(g.scores()[i])).append(vantage.coach.Profile.letter(g.scores()[i]));
                Mc.chat(Component.literal(b.toString()));
            }
        } catch (Throwable t) {
            vantage.Vantage.LOG.debug("fight grades failed", t);
        }
    }

    /** Chat colour for a letter grade: F red, D gold, C yellow, B green, A bright green, S aqua. */
    private static String letterCode(int score) {
        return switch (vantage.coach.Profile.letterIndex(score)) {
            case 0 -> "\u00a7c";
            case 1 -> "\u00a76";
            case 2 -> "\u00a7e";
            case 3 -> "\u00a72";
            case 4 -> "\u00a7a";
            case 5 -> "\u00a7b";
            default -> "\u00a77";
        };
    }

    private static String swordPart(FightRecord r, int acc) {
        return " \u00a78\u00b7 \u00a7f" + (acc < 0 ? "-" : acc + "%") + " \u00a77acc"
                + " \u00a78\u00b7 \u00a7f" + String.format("%.2f", r.reachAvg) + " \u00a77reach"
                + " \u00a78\u00b7 \u00a77combo \u00a7f" + r.bestCombo
                + " \u00a78\u00b7 \u00a77resets \u00a7f" + r.resetsOk + "/" + r.resetsTried
                + " \u00a78\u00b7 \u00a77crits \u00a7f" + r.crits
                + " \u00a78\u00b7 \u00a77registered \u00a7f" + r.regOk + "/" + (r.regOk + r.regFail);
    }

    /** The kit's own numbers for this fight (pots, crystals, smashes...), or "" for sword fights. */
    private static String kitPart(FightRecord r) {
        String k = vantage.coach.Profile.kitChat(r);
        return k.isEmpty() ? "" : " \u00a78\u00b7 \u00a77" + k;
    }

    private static void remind(Opponent o) {
        if (!Prefs.Opponents.REMINDERS.on()) return;
        boolean known = o.tag != 0 || !o.note.isBlank() || o.fights > 0;
        if (!known) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        StringBuilder sb = new StringBuilder("\u00a75[Overglow] \u00a7f").append(o.name);
        if (o.tag != 0) sb.append(" \u00a78\u00b7 \u00a7f").append(o.tagName());
        int[] rec = Store.recordAgainst(o);
        if (rec[2] > 0) sb.append(" \u00a78\u00b7 \u00a7a").append(rec[0]).append("W \u00a7c").append(rec[1]).append("L");
        if (!o.note.isBlank()) sb.append(" \u00a78\u00b7 \u00a7f").append(o.note);
        Mc.chat(Component.literal(sb.toString()));
    }
}
