package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.ui.Notifications;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.libc.LibCStdlib;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Music player with a playlist. Put .ogg or .wav files into .minecraft/nebula/music. OGG is decoded with the
 * Vorbis decoder that ships with Minecraft (LWJGL STB), playback uses the Java sound API. mp3 is not supported.
 */
public final class Music extends HudModule {
    public final Setting.Num volume = add(new Setting.Num("Volume", 0.6, 0.0, 1.0, 0.05));
    private final Setting.Bool shuffle = add(new Setting.Bool("Shuffle", false));
    private final Setting.Bool repeat = add(new Setting.Bool("Repeat Playlist", true));
    private final Setting.Num rows = add(new Setting.Num("Playlist Rows", 4, 0, 8, 1));
    private final Setting.Action prev = add(new Setting.Action("Previous track", "Prev", () -> I.skip(-1)));
    private final Setting.Action pause = add(new Setting.Action("Play / Pause", "Play", () -> I.paused = !I.paused));
    private final Setting.Action next = add(new Setting.Action("Next track", "Next", () -> I.skip(1)));
    private final Setting.Action reload = add(new Setting.Action("Rescan music folder", "Scan", () -> I.scan()));

    private static Music I;
    private volatile List<File> files = new ArrayList<>();
    private volatile int index;
    private volatile boolean paused, running;
    private volatile int skipReq;
    private volatile long pos, total;
    private volatile String status = "";
    private Thread thread;
    private File dir;
    private final Random rnd = new Random();

    public Music() {
        super("Music", "Playlist player: put .ogg/.wav files into .minecraft/nebula/music", 3);
        I = this;
        keyLabel = "Toggle key";
    }

    private void skip(int d) {
        skipReq = d;
    }

    private void scan() {
        try {
            if (dir == null) dir = FabricLoader.getInstance().getGameDir().resolve("nebula").resolve("music").toFile();
            Files.createDirectories(dir.toPath());
            File[] f = dir.listFiles((d, n) -> {
                String l = n.toLowerCase(Locale.ROOT);
                return l.endsWith(".ogg") || l.endsWith(".wav");
            });
            List<File> l = new ArrayList<>();
            if (f != null) {
                Arrays.sort(f);
                l.addAll(Arrays.asList(f));
            }
            files = l;
            if (index >= l.size()) index = 0;
            status = l.isEmpty() ? "Add .ogg/.wav files to nebula/music" : "";
        } catch (Throwable t) {
            status = "Folder error";
        }
    }

    @Override
    public void onEnable() {
        scan();
        paused = false;
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "Nebula-Music");
        thread.setDaemon(true);
        thread.start();
        if (files.isEmpty()) Notifications.push("Music: put .ogg/.wav into nebula/music", true);
    }

    @Override
    public void onDisable() {
        running = false;
        skipReq = 0;
    }

    private static String title(File f) {
        String n = f.getName();
        int d = n.lastIndexOf('.');
        return d > 0 ? n.substring(0, d) : n;
    }

    private int advance(int d) {
        List<File> l = files;
        if (l.isEmpty()) return 0;
        if (shuffle.value && d > 0 && l.size() > 1) {
            int n;
            do n = rnd.nextInt(l.size()); while (n == index);
            return n;
        }
        int n = index + d;
        if (n >= l.size()) n = repeat.value ? 0 : -1;
        if (n < 0 && d < 0) n = l.size() - 1;
        return n;
    }

    // ------------------------------------------------------------------ playback thread
    private void loop() {
        while (running) {
            List<File> l = files;
            if (l.isEmpty()) {
                sleep(500);
                if (System.currentTimeMillis() % 3000 < 600) scan();
                continue;
            }
            if (index >= l.size()) index = 0;
            File f = l.get(index);
            int result;
            try {
                result = play(f);
            } catch (Throwable t) {
                status = "Cannot play " + f.getName();
                sleep(1200);
                result = 1;
            }
            if (!running) break;
            int n = advance(result < 0 ? -1 : 1);
            if (n < 0) {
                paused = true;
                index = 0;
                pos = 0;
            } else index = n;
        }
        pos = 0;
        total = 0;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    /** returns -1 when the user asked for previous, +1 for next / end of track. */
    private int play(File f) throws Exception {
        byte[] pcm;
        int ch;
        float rate;
        String low = f.getName().toLowerCase(Locale.ROOT);
        if (low.endsWith(".ogg")) {
            byte[] raw = Files.readAllBytes(f.toPath());
            ByteBuffer mem = ByteBuffer.allocateDirect(raw.length);
            mem.put(raw).flip();
            IntBuffer chb = ByteBuffer.allocateDirect(4).asIntBuffer();
            IntBuffer rb = ByteBuffer.allocateDirect(4).asIntBuffer();
            ShortBuffer sb = STBVorbis.stb_vorbis_decode_memory(mem, chb, rb);
            if (sb == null) throw new IllegalStateException("decode failed");
            ch = chb.get(0);
            rate = rb.get(0);
            int n = sb.remaining();
            pcm = new byte[n * 2];
            for (int i = 0; i < n; i++) {
                short v = sb.get(i);
                pcm[i * 2] = (byte) (v & 0xFF);
                pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
            }
            LibCStdlib.free(sb);
        } else {
            AudioInputStream in = AudioSystem.getAudioInputStream(f);
            AudioFormat bf = in.getFormat();
            AudioFormat tf = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, bf.getSampleRate(), 16, bf.getChannels(),
                    bf.getChannels() * 2, bf.getSampleRate(), false);
            AudioInputStream pin = AudioSystem.getAudioInputStream(tf, in);
            pcm = pin.readAllBytes();
            ch = tf.getChannels();
            rate = tf.getSampleRate();
        }
        AudioFormat fmt = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, ch, ch * 2, rate, false);
        SourceDataLine line = AudioSystem.getSourceDataLine(fmt);
        line.open(fmt, 16384);
        line.start();
        status = "";
        total = pcm.length;
        pos = 0;
        int result = 1;
        byte[] buf = new byte[4096 * Math.max(1, ch) * 2];
        int frame = ch * 2;
        while (running && pos < total) {
            if (skipReq != 0) {
                result = skipReq;
                skipReq = 0;
                break;
            }
            if (paused) {
                line.stop();
                while (paused && running && skipReq == 0) sleep(60);
                line.start();
                continue;
            }
            int len = (int) Math.min(buf.length - buf.length % frame, total - pos);
            float vol = (float) (volume.value * volume.value);
            for (int i = 0; i + 1 < len; i += 2) {
                int s = (short) ((pcm[(int) pos + i] & 0xFF) | (pcm[(int) pos + i + 1] << 8));
                s = Math.round(s * vol);
                buf[i] = (byte) (s & 0xFF);
                buf[i + 1] = (byte) ((s >> 8) & 0xFF);
            }
            line.write(buf, 0, len);
            pos += len;
        }
        if (running && skipReq == 0 && result == 1 && pos >= total) line.drain();
        line.stop();
        line.close();
        return result;
    }

    /** Title of the track that is playing right now, or null. */
    public static String nowPlaying() {
        Music m = I;
        if (m == null || !m.enabled || !m.running || m.paused || m.files.isEmpty() || !m.status.isEmpty()) return null;
        return title(m.files.get(Math.min(m.index, m.files.size() - 1)));
    }

    // ------------------------------------------------------------------ widget
    private int rowCount() {
        return Math.min((int) rows.value, files.size());
    }

    @Override
    public int w() {
        return 196;
    }

    @Override
    public int h() {
        int r = rowCount();
        return 56 + (r > 0 ? 6 + r * 13 : 0);
    }

    @Override
    public void draw(DrawContext c, int x, int y, float a) {
        int w = w(), h = h();
        Draw.panel(c, x, y, w, h, a);
        List<File> l = files;
        boolean playing = running && !paused && !l.isEmpty() && status.isEmpty();
        String t = l.isEmpty() ? (status.isEmpty() ? "No tracks" : status) : (status.isEmpty() ? title(l.get(Math.min(index, l.size() - 1))) : status);
        if (Draw.widthF(t, 9f, true) > w - 24) {
            while (t.length() > 4 && Draw.widthF(t + "...", 9f, true) > w - 24) t = t.substring(0, t.length() - 1);
            t += "...";
        }
        Draw.textM(c, "NOW PLAYING", x + 12, y + 11, Draw.alpha(Theme.MUTED, a), 6.5f, true);
        Draw.textM(c, t, x + 12, y + 24, Draw.alpha(Theme.TEXT, a), 9f, true);
        // equalizer
        double tm = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 10; i++) {
            float amp = playing ? 0.25f + 0.75f * (float) Math.abs(Math.sin(tm * (2.2 + i * 0.37) + i * 1.9)) : 0.12f;
            float bh = 4 + 9 * amp;
            Draw.rrect(c, x + w - 12 - (10 - i) * 4f, y + 14 - bh / 2f + 4, 2.4f, bh, 1.2f, Draw.alpha(i % 2 == 0 ? Theme.accent() : Theme.accent2(), a * (0.5f + 0.5f * amp)));
        }
        float prog = total > 0 ? Math.min(1f, pos / (float) total) : 0f;
        Draw.rrect(c, x + 12, y + 36, w - 24, 3, 1.5f, Draw.alpha(Theme.TRACK, a));
        if (prog > 0.005f) Draw.rrect(c, x + 12, y + 36, Math.max(3f, (w - 24) * prog), 3, 1.5f, Draw.alpha(Theme.accent(), a));
        Draw.textM(c, paused ? "Paused" : (playing ? "Playing" : "Idle"), x + 12, y + 47, Draw.alpha(Theme.DIM, a), 6.5f, true);
        Draw.textMR(c, l.isEmpty() ? "" : (index + 1) + " / " + l.size(), x + w - 12, y + 47, Draw.alpha(Theme.DIM, a), 6.5f, true);
        int r = rowCount();
        if (r > 0) {
            int start = Math.max(0, Math.min(index - 1, l.size() - r));
            for (int i = 0; i < r; i++) {
                int ti = start + i;
                boolean cur = ti == index;
                float ry = y + 60 + i * 13;
                if (cur) Draw.rrect(c, x + 6, ry - 1, w - 12, 12, 6, Draw.alpha(Theme.accent(), 0.2f * a));
                String s = title(l.get(ti));
                while (s.length() > 4 && Draw.widthF(s, 7.5f, true) > w - 40) s = s.substring(0, s.length() - 1);
                Draw.textM(c, (ti + 1) + ".", x + 12, ry + 5, Draw.alpha(Theme.DIM, a), 7f, true);
                Draw.textM(c, s, x + 28, ry + 5, Draw.alpha(cur ? Theme.TEXT : Theme.MUTED, a), 7.5f, cur);
            }
        }
    }
}
