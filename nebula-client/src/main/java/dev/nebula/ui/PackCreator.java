package dev.nebula.ui;

import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Pixel editor for 16x16 block / item textures that exports a ready resource pack zip. */
public final class PackCreator extends Screen {
    private static final float VW = 580f, VH = 350f;
    private static final int N = 16;
    private static final String[][] TEX = {
            {"Dirt", "block/dirt"}, {"Stone", "block/stone"}, {"Cobblestone", "block/cobblestone"}, {"Oak Planks", "block/oak_planks"},
            {"Sand", "block/sand"}, {"Glass", "block/glass"}, {"Obsidian", "block/obsidian"}, {"Netherrack", "block/netherrack"},
            {"Gold Block", "block/gold_block"}, {"Iron Block", "block/iron_block"}, {"Diamond Block", "block/diamond_block"},
            {"Diamond Ore", "block/diamond_ore"}, {"Bricks", "block/bricks"},
            {"Diamond Sword", "item/diamond_sword"}, {"Netherite Sword", "item/netherite_sword"}, {"Diamond Pickaxe", "item/diamond_pickaxe"},
            {"Diamond Axe", "item/diamond_axe"}, {"Diamond", "item/diamond"}, {"Emerald", "item/emerald"}, {"Stick", "item/stick"},
            {"Apple", "item/apple"}, {"Golden Apple", "item/golden_apple"}, {"Ender Pearl", "item/ender_pearl"},
            {"Totem of Undying", "item/totem_of_undying"}, {"Arrow", "item/arrow"}};
    private static final String[] TOOLS = {"Pencil", "Eraser", "Fill", "Picker"};

    // survive closing / reopening the screen
    private static final Map<String, int[]> PICS = new LinkedHashMap<>();
    private static int sel, tool;
    private static float hue = 0.75f, sat = 0.7f, val = 1f;
    private static boolean mirror;
    private static final int[] RECENT = new int[8];
    private static String msg = "";

    private final Screen parent;
    private final Anim open = new Anim(0, 10f);
    private final Anim[] hv = new Anim[40];
    private boolean prevL;
    private int drag; // 1 canvas, 2 sv, 3 hue
    private float scroll;
    private int mx, my;
    private float fx;
    private boolean cl, down;

    public PackCreator(Screen parent) {
        super(Text.literal("Texture Pack Creator"));
        this.parent = parent;
        open.set(1);
        for (int i = 0; i < hv.length; i++) hv[i] = new Anim(0, 16f);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        scroll = Math.max(0, Math.min(TEX.length - 12, scroll - (float) v));
        return true;
    }

    private static int[] pic() {
        return PICS.computeIfAbsent(TEX[sel][1], k -> new int[N * N]);
    }

    private static int cur() {
        return 0xFF000000 | (Color.HSBtoRGB(hue, sat, val) & 0xFFFFFF);
    }

    private boolean in(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean btn(DrawContext c, int i, String label, float x, float y, float w, float h, boolean active, float o) {
        boolean h0 = in(x, y, w, h);
        hv[i].set(h0 ? 1f : 0f);
        float v = hv[i].get();
        int top = Draw.lerp(0xFF262636, 0xFF35354D, v);
        if (active) top = Draw.lerp(top, Theme.accent(), 0.45f);
        Draw.rrectV(c, x, y, w, h, 6, Draw.alpha(top, o), Draw.alpha(Draw.lerp(0xFF14141F, 0xFF1E1E30, v), o));
        Draw.textMC(c, label, x + w / 2f, y + h / 2f, Draw.alpha(active || h0 ? Theme.TEXT : Theme.MUTED, o), 8f, true);
        return h0 && cl;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long win = mc.getWindow().getHandle();
        int sw = width, sh = height;
        float k = Math.max(0.4f, Math.min(1.6f, Math.min((sw - 20) / VW, (sh - 20) / VH)));
        float ox = (float) Math.floor((sw - VW * k) / 2f), oy = (float) Math.floor((sh - VH * k) / 2f);
        mx = Math.round((mouseX - ox) / k);
        my = Math.round((mouseY - oy) / k);
        fx = (float) ((mc.mouse.getX() / Draw.realQ() - ox) / k);
        float fy = (float) ((mc.mouse.getY() / Draw.realQ() - oy) / k);
        down = GLFW.glfwGetMouseButton(win, 0) == GLFW.GLFW_PRESS;
        cl = down && !prevL;
        prevL = down;
        if (!down) drag = 0;
        float o = open.get();

        c.fill(0, 0, sw, sh, Draw.alpha(0xFF05050C, 0.78f * o));
        Matrix3x2fStack ms = c.getMatrices();
        ms.pushMatrix();
        ms.translate(ox, oy);
        ms.scale(k, k);
        Draw.setUi(ox, oy, k);

        float y0 = (1f - o) * 14f;
        Draw.shadow(c, 0, y0, VW, VH, 14, 26, o);
        Draw.halo(c, 0, y0, VW, VH, 14, 10, Theme.accent(), 0.4f * o, 0);
        Draw.rrectV(c, 0, y0, VW, VH, 14, Draw.alpha(0xFF181824, o), Draw.alpha(0xFF0B0B12, o));
        Draw.hGrad(c, 14, y0, VW - 28, 1f, Draw.alpha(Theme.accent(), o), Draw.alpha(Theme.accent2(), o));
        ms.pushMatrix();
        ms.translate(0, y0);
        Draw.setUi(ox, oy + y0 * k, k);
        my -= Math.round(y0);

        Draw.gradTextM(c, "TEXTURE PACK CREATOR", 18, 20, Theme.accent(), Theme.accent2(), o, 11f, true);
        Draw.textM(c, "Pick a texture, paint it, press Export - you get NebulaPack.zip in your resourcepacks folder", 18, 35, Draw.alpha(Theme.MUTED, o), 7f, false);

        // ---- texture list
        int first = Math.round(scroll);
        for (int i = 0; i < 12 && first + i < TEX.length; i++) {
            int ti = first + i;
            float ry = 52 + i * 21f;
            boolean h = in(14, ry, 140, 19);
            boolean s = ti == sel;
            if (s) Draw.rrect(c, 14, ry, 140, 19, 6, Draw.alpha(Theme.accent(), 0.28f * o));
            else if (h) Draw.rrect(c, 14, ry, 140, 19, 6, Draw.alpha(0xFFFFFFFF, 0.06f * o));
            boolean edited = false;
            int[] p = PICS.get(TEX[ti][1]);
            if (p != null) for (int v : p) if ((v >>> 24) != 0) {
                edited = true;
                break;
            }
            Draw.textM(c, TEX[ti][0], 24, ry + 10, Draw.alpha(s ? Theme.TEXT : Theme.MUTED, o), 8f, s);
            if (edited) Draw.disc(c, 144, ry + 10, 2.4f, Draw.alpha(Theme.accent2(), o));
            if (h && cl) sel = ti;
        }
        Draw.textM(c, "scroll for more", 18, 312, Draw.alpha(Theme.DIM, o), 6.5f, false);

        // ---- canvas
        float cs = 15f, cx0 = 172, cy0 = 52;
        int[] px = pic();
        Draw.rrect(c, cx0 - 4, cy0 - 4, cs * N + 8, cs * N + 8, 6, Draw.alpha(0xFF0A0A12, o));
        for (int yy = 0; yy < N; yy++) {
            for (int xx = 0; xx < N; xx++) {
                int bg = ((xx + yy) & 1) == 0 ? 0xFF3A3A48 : 0xFF2E2E3A;
                Draw.fill(c, cx0 + xx * cs, cy0 + yy * cs, cs, cs, Draw.alpha(bg, o));
                int v = px[yy * N + xx];
                if ((v >>> 24) != 0) Draw.fill(c, cx0 + xx * cs, cy0 + yy * cs, cs, cs, Draw.alpha(v, o));
            }
        }
        // grid lines
        for (int i = 0; i <= N; i += 4) {
            Draw.fill(c, cx0 + i * cs - 0.5f, cy0, 1, cs * N, Draw.alpha(0xFFFFFFFF, 0.10f * o));
            Draw.fill(c, cx0, cy0 + i * cs - 0.5f, cs * N, 1, Draw.alpha(0xFFFFFFFF, 0.10f * o));
        }
        float fcx = (fx - cx0) / cs, fcy = (fy - y0 - cy0) / cs;
        int gx = (int) Math.floor(fcx), gy = (int) Math.floor(fcy);
        boolean onCanvas = gx >= 0 && gy >= 0 && gx < N && gy < N;
        if (onCanvas) {
            Draw.fill(c, cx0 + gx * cs, cy0 + gy * cs, cs, 1, Draw.alpha(0xFFFFFFFF, 0.9f * o));
            Draw.fill(c, cx0 + gx * cs, cy0 + gy * cs + cs - 1, cs, 1, Draw.alpha(0xFFFFFFFF, 0.9f * o));
            Draw.fill(c, cx0 + gx * cs, cy0 + gy * cs, 1, cs, Draw.alpha(0xFFFFFFFF, 0.9f * o));
            Draw.fill(c, cx0 + gx * cs + cs - 1, cy0 + gy * cs, 1, cs, Draw.alpha(0xFFFFFFFF, 0.9f * o));
            if (cl) drag = 1;
        }
        if (drag == 1 && onCanvas) {
            if (tool == 0 || tool == 1) {
                int col = tool == 0 ? cur() : 0;
                px[gy * N + gx] = col;
                if (mirror) px[gy * N + (N - 1 - gx)] = col;
                if (tool == 0 && cl) remember(col);
            } else if (cl && tool == 2) {
                fill(px, gx, gy, cur());
                remember(cur());
            } else if (cl && tool == 3) {
                int v = px[gy * N + gx];
                if ((v >>> 24) != 0) {
                    float[] hsb = Color.RGBtoHSB((v >> 16) & 255, (v >> 8) & 255, v & 255, null);
                    hue = hsb[0];
                    sat = hsb[1];
                    val = hsb[2];
                }
                tool = 0;
            }
        }

        // ---- right panel
        float rx = 432;
        Draw.textM(c, "TOOLS", rx, 54, Draw.alpha(Theme.DIM, o), 6.5f, true);
        for (int i = 0; i < 4; i++) {
            if (btn(c, i, TOOLS[i], rx + (i % 2) * 70, 62 + (i / 2) * 26, 66, 22, tool == i, o)) tool = i;
        }
        if (btn(c, 4, mirror ? "Mirror: ON" : "Mirror: OFF", rx, 118, 136, 20, mirror, o)) mirror = !mirror;

        Draw.textM(c, "COLOR", rx, 154, Draw.alpha(Theme.DIM, o), 6.5f, true);
        float sx = rx, sy = 162, cell = 7f;
        for (int yy = 0; yy < 12; yy++) {
            for (int xx = 0; xx < 12; xx++) {
                int col = 0xFF000000 | (Color.HSBtoRGB(hue, xx / 11f, 1f - yy / 11f) & 0xFFFFFF);
                Draw.fill(c, sx + xx * cell, sy + yy * cell, cell, cell, Draw.alpha(col, o));
            }
        }
        float mxs = sx + sat * 11 * cell + cell / 2f, mys = sy + (1f - val) * 11 * cell + cell / 2f;
        Draw.disc(c, mxs, mys, 4f, Draw.alpha(0xFFFFFFFF, o));
        Draw.disc(c, mxs, mys, 2.6f, Draw.alpha(cur(), o));
        float hx = sx + 12 * cell + 8;
        for (int yy = 0; yy < 24; yy++) {
            int col = 0xFF000000 | (Color.HSBtoRGB(yy / 24f, 1f, 1f) & 0xFFFFFF);
            Draw.fill(c, hx, sy + yy * 3.5f, 10, 3.5f, Draw.alpha(col, o));
        }
        Draw.fill(c, hx - 2, sy + hue * 24 * 3.5f - 1, 14, 2, Draw.alpha(0xFFFFFFFF, o));
        if (in(sx, sy, 12 * cell, 12 * cell) && cl) drag = 2;
        if (in(hx, sy, 10, 84) && cl) drag = 3;
        if (drag == 2) {
            sat = Math.max(0, Math.min(1, (mx - sx) / (11f * cell)));
            val = 1f - Math.max(0, Math.min(1, (my - sy) / (11f * cell)));
        } else if (drag == 3) {
            hue = Math.max(0f, Math.min(0.999f, (my - sy) / 84f));
        }
        Draw.rrect(c, rx, 252, 136, 16, 5, Draw.alpha(cur(), o));
        for (int i = 0; i < 8; i++) {
            float bx = rx + i * 17.5f;
            int rc = RECENT[i];
            Draw.rrect(c, bx, 273, 15, 15, 4, Draw.alpha(rc == 0 ? 0xFF22222E : rc, o));
            if (rc != 0 && in(bx, 273, 15, 15) && cl) {
                float[] hsb = Color.RGBtoHSB((rc >> 16) & 255, (rc >> 8) & 255, rc & 255, null);
                hue = hsb[0];
                sat = hsb[1];
                val = hsb[2];
            }
        }

        // ---- preview (3x3 tiled) next to the canvas
        float tx = 172, ty = 52 + cs * N + 14;
        Draw.textM(c, "PREVIEW", tx, ty + 4, Draw.alpha(Theme.DIM, o), 6.5f, true);
        for (int a = 0; a < 2; a++) {
            for (int b = 0; b < 2; b++) {
                for (int yy = 0; yy < N; yy++) {
                    for (int xx = 0; xx < N; xx++) {
                        int v = px[yy * N + xx];
                        if ((v >>> 24) != 0) Draw.fill(c, tx + 50 + a * N + xx, ty - 6 + b * N + yy, 1f, 1f, Draw.alpha(v, o));
                    }
                }
            }
        }

        // ---- bottom buttons
        if (btn(c, 5, "Clear", 432, 296, 66, 24, false, o)) java.util.Arrays.fill(px, 0);
        if (btn(c, 6, "Back", 502, 296, 66, 24, false, o)) close();
        if (btn(c, 7, "Export ZIP", 432, 324, 136, 22, true, o)) export();
        if (!msg.isEmpty()) Draw.textM(c, msg, 18, 336, Draw.alpha(Theme.accent2(), o), 7f, true);

        my += Math.round(y0);
        ms.popMatrix();
        ms.popMatrix();
        Draw.setUi(0, 0, 1f);
    }

    private static void remember(int col) {
        if (RECENT[0] == col) return;
        System.arraycopy(RECENT, 0, RECENT, 1, 7);
        RECENT[0] = col;
    }

    private static void fill(int[] p, int x, int y, int col) {
        int target = p[y * N + x];
        if (target == col) return;
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x, y});
        while (!q.isEmpty()) {
            int[] t = q.poll();
            if (t[0] < 0 || t[1] < 0 || t[0] >= N || t[1] >= N || p[t[1] * N + t[0]] != target) continue;
            p[t[1] * N + t[0]] = col;
            q.add(new int[]{t[0] + 1, t[1]});
            q.add(new int[]{t[0] - 1, t[1]});
            q.add(new int[]{t[0], t[1] + 1});
            q.add(new int[]{t[0], t[1] - 1});
        }
    }

    private static void export() {
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
            Files.createDirectories(dir);
            Path out = dir.resolve("NebulaPack.zip");
            int count = 0;
            try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(out))) {
                z.putNextEntry(new ZipEntry("pack.mcmeta"));
                z.write("{\"pack\":{\"description\":\"Nebula custom pack\",\"pack_format\":75}}".getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
                for (Map.Entry<String, int[]> e : PICS.entrySet()) {
                    boolean any = false;
                    for (int v : e.getValue()) if ((v >>> 24) != 0) {
                        any = true;
                        break;
                    }
                    if (!any) continue;
                    BufferedImage img = new BufferedImage(N, N, BufferedImage.TYPE_INT_ARGB);
                    for (int i = 0; i < N * N; i++) img.setRGB(i % N, i / N, e.getValue()[i]);
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    ImageIO.write(img, "png", bo);
                    z.putNextEntry(new ZipEntry("assets/minecraft/textures/" + e.getKey() + ".png"));
                    z.write(bo.toByteArray());
                    z.closeEntry();
                    count++;
                }
            }
            msg = count == 0 ? "Nothing painted yet" : "Saved " + count + " texture(s) to resourcepacks/NebulaPack.zip";
        } catch (Throwable t) {
            msg = "Export failed: " + t.getMessage();
        }
    }
}
