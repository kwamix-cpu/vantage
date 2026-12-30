package vantage.ui;

import org.jcodec.codecs.h264.H264Decoder;
import org.jcodec.codecs.h264.H264Utils;
import org.jcodec.codecs.h264.io.model.NALUnit;
import org.jcodec.codecs.h264.io.model.NALUnitType;
import org.jcodec.codecs.h264.io.model.SeqParameterSet;
import org.jcodec.common.Codec;
import org.jcodec.common.io.FileChannelWrapper;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Packet;
import org.jcodec.common.model.Picture;
import org.jcodec.containers.mp4.boxes.CompositionOffsetsBox;
import org.jcodec.containers.mp4.boxes.NodeBox;
import org.jcodec.containers.mp4.boxes.TimeToSampleBox;
import org.jcodec.containers.mp4.demuxer.AbstractMP4DemuxerTrack;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/** The frames of an MP4 with H.264 in it, read by JCodec: plain Java, so it's the same on every computer and adds nothing that has to be installed. */
final class FilmMp4 implements Film.Source {
    /** Dots a second it can still do on an ordinary computer: 1920 x 1080 at 60. */
    private static final double MOST = 1920.0 * 1088 * 61;

    private final MP4Demuxer file;
    private final AbstractMP4DemuxerTrack track;
    private final ByteBuffer head;
    private final int cw, ch, w, h, turn;
    private final Colours colours;
    /** When each frame is shown, in order: they're stored in the order they have to be read in, which is another one. */
    private final long[] times;
    private final long end;
    private final int scale;

    private final Queue<byte[][]> spare = new ConcurrentLinkedQueue<>();
    private final TreeMap<Long, Picture> held = new TreeMap<>();
    private final Set<Long> missing = new HashSet<>();
    private H264Decoder decoder;
    private int at, broken;
    private boolean hurry;

    /** Y'CbCr to RGB, times 65536. */
    private record Colours(int from, int y, int rv, int gu, int gv, int bu) {
        static Colours of(boolean hd, boolean full) {
            double kr = hd ? 0.2126 : 0.299, kb = hd ? 0.0722 : 0.114, kg = 1 - kr - kb, s = full ? 1 : 255 / 219.0, c = full ? 1 : 255 / 224.0;
            return new Colours(full ? 0 : 16, k(s), k(2 * (1 - kr) * c), k(2 * (1 - kb) * kb / kg * c), k(2 * (1 - kr) * kr / kg * c), k(2 * (1 - kb) * c));
        }

        private static int k(double v) { return (int) Math.round(v * 65536); }
    }

    FilmMp4(Path from) throws Exception {
        var channel = FileChannel.open(from);
        boolean fine = false;
        try {
            file = MP4Demuxer.createMP4Demuxer(new FileChannelWrapper(channel));
            track = (AbstractMP4DemuxerTrack) file.getVideoTrack();
            if (track == null) throw new IllegalArgumentException("There's no video in that file.");
            String kind = track.getFourcc();
            if (kind != null && (kind.startsWith("hev") || kind.startsWith("hvc")))
                throw new IllegalArgumentException("That video is H.265 (HEVC). Save it as H.264, or add the Flashback mod to play it.");
            var meta = track.getMeta();
            if (meta.getCodec() != Codec.H264) throw new IllegalArgumentException("Overglow can't play that kind of MP4. Save it with H.264.");
            head = meta.getCodecPrivate();
            SeqParameterSet sps = null;
            for (ByteBuffer nal : H264Utils.splitFrame(head.duplicate())) {
                if (NALUnit.read(nal).type != NALUnitType.SPS) continue;
                H264Utils.unescapeNAL(nal);
                sps = SeqParameterSet.read(nal);
                break;
            }
            if (sps == null) throw new IllegalStateException("no picture size in it");
            if (sps.chromaFormatIdc != ColorSpace.YUV420J && sps.chromaFormatIdc != ColorSpace.YUV420 || sps.bitDepthLumaMinus8 != 0 || sps.bitDepthChromaMinus8 != 0)
                throw new IllegalArgumentException("Overglow can't play that kind of H.264. Save it as normal 8-bit video.");
            cw = sps.picWidthInMbsMinus1 + 1 << 4;
            ch = SeqParameterSet.getPicHeightInMbs(sps) << 4;
            w = sps.frameCroppingFlag ? cw - 2 * (sps.frameCropLeftOffset + sps.frameCropRightOffset) : cw;
            h = sps.frameCroppingFlag ? ch - 2 * (sps.frameCropTopOffset + sps.frameCropBottomOffset) : ch;
            if (sps.frameCroppingFlag && (sps.frameCropLeftOffset | sps.frameCropTopOffset) != 0) throw new IllegalStateException("cut off at the top left");
            var o = meta.getOrientation();
            turn = o == null ? 0 : o.ordinal();
            var vui = sps.vuiParams;
            boolean told = vui != null && vui.videoSignalTypePresentFlag && vui.colourDescriptionPresentFlag && vui.matrixCoefficients != 2;
            colours = Colours.of(told ? vui.matrixCoefficients == 1 : h >= 720, vui != null && vui.videoSignalTypePresentFlag && vui.videoFullRangeFlag);

            var table = new String[]{"mdia", "minf", "stbl", "stts"};
            var steps = NodeBox.findFirstPath(track.getBox(), TimeToSampleBox.class, table).getEntries();
            var moved = NodeBox.findFirstPath(track.getBox(), CompositionOffsetsBox.class, new String[]{"mdia", "minf", "stbl", "ctts"});
            int n = 0;
            for (var s : steps) n += s.getSampleCount();
            if (n == 0) throw new IllegalStateException("no frames in it");
            times = new long[n];
            long t = 0;
            int i = 0;
            for (var s : steps) for (int j = 0; j < s.getSampleCount(); j++, t += s.getSampleDuration()) times[i++] = t;
            if (moved != null) {
                i = 0;
                for (var m : moved.getEntries()) for (int j = 0; j < m.getCount() && i < n; j++) times[i++] += m.getOffset();
            }
            // JCodec may count from another moment than the tables in the file do: the first frame tells how far off
            Packet one = ((org.jcodec.common.DemuxerTrack) track).nextFrame();
            if (one == null) throw new IllegalStateException("no frames in it");
            long off = one.getPts() - times[0];
            for (i = 0; i < n; i++) times[i] += off;
            track.gotoFrame(0);
            Arrays.sort(times);
            scale = (int) track.getTimescale();
            end = times[0] + t;
            if ((double) w * h * n / (t / (double) scale) > MOST)
                throw new IllegalArgumentException("That video is too heavy (" + w + " x " + h + ", " + Math.round(n / (t / (double) scale)) + " FPS). Save it as 1920 x 1080 with 30 or 60 FPS.");
            decoder = decoder();
            fine = true;
        } finally {
            if (!fine) channel.close();
        }
    }

    private H264Decoder decoder() { return H264Decoder.createH264DecoderFromCodecPrivate(head.duplicate()); }

    @Override public int w() { return turn % 2 == 0 ? w : h; }

    @Override public int h() { return turn % 2 == 0 ? h : w; }

    @Override public long length() { return us(end); }

    private long us(long t) { return (t - times[0]) * 1_000_000 / scale; }

    @Override public void hurry() { hurry = true; }

    @Override public Film.Shot next() throws Exception {
        while (true) {
            while (at < times.length && missing.remove(times[at])) at++;
            if (!held.isEmpty() && (at >= times.length || held.firstKey() <= times[at] || held.size() > 16)) return shot(held.pollFirstEntry());
            Packet p = ((org.jcodec.common.DemuxerTrack) track).nextFrame();
            if (p == null) return held.isEmpty() ? null : shot(held.pollFirstEntry());
            if (hurry && unused(p.getData())) { missing.add(p.getPts()); continue; }
            byte[][] to = spare.poll();
            if (to == null) to = new byte[][]{new byte[cw * ch], new byte[cw * ch / 4], new byte[cw * ch / 4]};
            try {
                Picture pic = decoder.decodeFrame(p.getData(), to);
                if (pic == null) throw new IllegalStateException("no picture");
                held.put(p.getPts(), pic);
                broken = 0;
            } catch (RuntimeException e) {
                missing.add(p.getPts());
                if (++broken > 30) throw e;
            }
        }
    }

    /** Whether no other frame is made from this one, so it can be left out. */
    private static boolean unused(ByteBuffer data) {
        ByteBuffer d = data.duplicate();
        for (int zeros = 0; d.hasRemaining(); ) {
            int b = d.get() & 255;
            if (b == 1 && zeros >= 2 && d.hasRemaining()) {
                int nal = d.get() & 255, kind = nal & 31;
                if (kind == 1 || kind == 5) return (nal >> 5 & 3) == 0;
                zeros = 0;
            } else zeros = b == 0 ? zeros + 1 : 0;
        }
        return false;
    }

    private Film.Shot shot(Map.Entry<Long, Picture> e) {
        if (at < times.length && e.getKey() >= times[at]) at++;
        Picture p = e.getValue();
        long shown = us(e.getKey());
        return new Film.Shot() {
            @Override public long at() { return shown; }

            @Override public void paint(int[] to) {
                if (turn == 0) colour(p, to);
                else {
                    int[] flat = new int[w * h];
                    colour(p, flat);
                    turn(flat, to);
                }
                spare.add(p.getData());
            }
        };
    }

    private void turn(int[] from, int[] to) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = turn == 1 ? x * h + h - 1 - y : turn == 2 ? (h - 1 - y) * w + w - 1 - x : (w - 1 - x) * h + y;
            to[i] = from[y * w + x];
        }
    }

    /** The colours are stored at half the size: they're blended between, or edges get steps. JCodec keeps every number 128 lower. */
    private void colour(Picture p, int[] to) {
        byte[] ys = p.getPlaneData(0), us = p.getPlaneData(1), vs = p.getPlaneData(2);
        int half = cw / 2, hw = (w + 1) / 2, hh = ch / 2, ky = colours.y, rv = colours.rv, gu = colours.gu, gv = colours.gv, bu = colours.bu, lift = 128 - colours.from;
        int[] u = new int[hw + 1], v = new int[hw + 1];
        for (int y = 0; y < h; y++) {
            int a = (y >> 1) * half, b = Math.max(0, Math.min(hh - 1, (y & 1) == 0 ? (y >> 1) - 1 : (y >> 1) + 1)) * half;
            for (int x = 0; x < hw; x++) {
                u[x] = 3 * us[a + x] + us[b + x];
                v[x] = 3 * vs[a + x] + vs[b + x];
            }
            u[hw] = u[hw - 1];
            v[hw] = v[hw - 1];
            int row = y * cw, out = y * w;
            for (int x = 0; x < w; x++) {
                int c = x >> 1, d = c + (x & 1), cu = u[c] + u[d], cv = v[c] + v[d];   // 8 times too big
                int l = (ys[row + x] + lift) * ky + 32768;
                int r = l + (rv >> 3) * cv >> 16, g = l - (gu >> 3) * cu - (gv >> 3) * cv >> 16, bl = l + (bu >> 3) * cu >> 16;
                if ((r | g | bl) >> 8 != 0) {
                    r = r < 0 ? 0 : Math.min(r, 255);
                    g = g < 0 ? 0 : Math.min(g, 255);
                    bl = bl < 0 ? 0 : Math.min(bl, 255);
                }
                to[out + x] = 0xFF000000 | bl << 16 | g << 8 | r;
            }
        }
    }

    @Override public void rewind() throws Exception {
        for (Picture p : held.values()) spare.add(p.getData());
        held.clear();
        missing.clear();
        at = 0;
        track.gotoFrame(0);
        decoder = decoder();
    }

    @Override public void close() {
        try {
            file.close();
        } catch (java.io.IOException e) {
            vantage.Vantage.LOG.debug("couldn't close the background", e);
        }
    }
}
