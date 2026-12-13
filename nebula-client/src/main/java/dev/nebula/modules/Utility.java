package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Perf;
import net.minecraft.client.gui.screen.DeathScreen;

public final class Utility {
    private Utility() {}

    public static final class ToggleSprint extends Module {
        private boolean pressedByUs;

        public ToggleSprint() {
            super("Toggle Sprint", "Sprint automatically while walking forward", Category.MOVEMENT);
            defaultOn();
        }

        @Override
        public void onTick() {
            if (mc.player == null) return;
            boolean fwd = mc.options.forwardKey.isPressed();
            boolean canSprint = fwd && !mc.player.isSneaking() && !mc.player.horizontalCollision
                    && (mc.player.getHungerManager().getFoodLevel() > 6 || mc.player.getAbilities().allowFlying);
            if (canSprint) {
                mc.options.sprintKey.setPressed(true);
                pressedByUs = true;
            } else if (pressedByUs) {
                mc.options.sprintKey.setPressed(false);
                pressedByUs = false;
            }
        }

        @Override
        public void onDisable() {
            if (pressedByUs) mc.options.sprintKey.setPressed(false);
            pressedByUs = false;
        }
    }

    public static final class AutoRespawn extends Module {
        private final Setting.Num delay = add(new Setting.Num("Delay (ticks)", 10, 0, 40, 1));
        private int wait;

        public AutoRespawn() {
            super("Auto Respawn", "Respawn automatically after dying", Category.MISC);
        }

        @Override
        public void onTick() {
            if (mc.player != null && mc.currentScreen instanceof DeathScreen) {
                if (++wait > (int) delay.value) {
                    mc.player.requestRespawn();
                    wait = 0;
                }
            } else wait = 0;
        }
    }

    /**
     * FPS booster. Lowers heavy video options per preset and, in Adaptive mode, keeps tuning the view
     * distance on the fly to hold your target FPS. Everything is restored when the module is turned off.
     */
    public static final class Optimization extends Module {
        private final Setting.Mode preset = add(new Setting.Mode("Preset", 1, "Balanced", "Performance", "Extreme", "Custom"));
        private final Setting.Bool adaptive = add(new Setting.Bool("Adaptive Distance", true));
        private final Setting.Num target = add(new Setting.Num("Target FPS", 90, 30, 240, 5));
        private final Setting.Num minView = add(new Setting.Num("Min View Distance", 6, 2, 16, 1));
        private final Setting.Num view = add(new Setting.Num("Custom View Distance", 10, 2, 24, 1));
        private final Setting.Num sim = add(new Setting.Num("Custom Simulation Dist.", 6, 5, 16, 1));
        private final Setting.Bool shadows = add(new Setting.Bool("Disable Entity Shadows", true));
        private final Setting.Bool blend = add(new Setting.Bool("Reduce Biome Blend", true));
        private final Setting.Bool particles = add(new Setting.Bool("Reduce Particles", true));
        private final Setting.Bool clouds = add(new Setting.Bool("Disable Clouds", true));
        private final Setting.Bool background = add(new Setting.Bool("Limit FPS in Background", true));
        private final Setting.Bool lite = add(new Setting.Bool("Lite Client Effects", true));

        private boolean saved;
        private int oView, oSim, oBlend, oMax;
        private double oEnt;
        private boolean oShadow;
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void rawSet(net.minecraft.client.option.SimpleOption opt, Object v) {
            if (v != null) opt.setValue(v);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void setEnum(net.minecraft.client.option.SimpleOption opt, int ordinal) {
            Object cur = opt.getValue();
            if (!(cur instanceof Enum<?> e)) return;
            Object[] cs = e.getDeclaringClass().getEnumConstants();
            if (cs != null && ordinal >= 0 && ordinal < cs.length) opt.setValue(cs[ordinal]);
        }

        private Object oParticles;
        private Object oClouds;
        private int tick, curView, samples, lastPreset = -1;
        private long sum;
        private boolean limited;

        public Optimization() {
            super("Optimization", "More FPS: adaptive view distance, particles, clouds, shadows, biome blend", Category.MISC);
        }

        /** view, simulation, entity range %, biome blend, particles (0 all, 1 decreased, 2 minimal) */
        private int[] values() {
            return switch (preset.index) {
                case 0 -> new int[]{12, 8, 100, 2, 1};
                case 1 -> new int[]{8, 6, 75, 1, 1};
                case 2 -> new int[]{6, 5, 50, 0, 2};
                default -> new int[]{(int) view.value, (int) sim.value, 75, 1, 1};
            };
        }

        private int cap() {
            return Math.max((int) minView.value, Math.min(oView, values()[0]));
        }

        private void apply() {
            if (mc.options == null) return;
            if (!saved) {
                oView = mc.options.getViewDistance().getValue();
                oSim = mc.options.getSimulationDistance().getValue();
                oEnt = mc.options.getEntityDistanceScaling().getValue();
                oShadow = mc.options.getEntityShadows().getValue();
                oBlend = mc.options.getBiomeBlendRadius().getValue();
                oParticles = mc.options.getParticles().getValue();
                oClouds = mc.options.getCloudRenderMode().getValue();
                oMax = mc.options.getMaxFps().getValue();
                saved = true;
                curView = cap();
            }
            int[] v = values();
            if (lastPreset != preset.index) {
                lastPreset = preset.index;
                curView = cap();
            }
            int want = adaptive.value ? Math.min(curView, cap()) : cap();
            if (mc.options.getViewDistance().getValue() != want) mc.options.getViewDistance().setValue(want);
            mc.options.getSimulationDistance().setValue(Math.min(oSim, v[1]));
            mc.options.getEntityDistanceScaling().setValue(Math.min(oEnt, v[2] / 100.0));
            if (shadows.value) mc.options.getEntityShadows().setValue(false);
            if (blend.value) mc.options.getBiomeBlendRadius().setValue(Math.min(oBlend, v[3]));
            if (particles.value) {
                setEnum(mc.options.getParticles(), v[4] >= 2 ? 2 : v[4] == 1 ? 1 : 0);
            }
            if (clouds.value) setEnum(mc.options.getCloudRenderMode(), 0);
        }

        public void restore() {
            Perf.level = 0;
            if (!saved || mc.options == null) return;
            saved = false;
            lastPreset = -1;
            try {
                mc.options.getViewDistance().setValue(oView);
                mc.options.getSimulationDistance().setValue(oSim);
                mc.options.getEntityDistanceScaling().setValue(oEnt);
                mc.options.getEntityShadows().setValue(oShadow);
                mc.options.getBiomeBlendRadius().setValue(oBlend);
                rawSet(mc.options.getParticles(), oParticles);
                rawSet(mc.options.getCloudRenderMode(), oClouds);
                mc.options.getMaxFps().setValue(oMax);
            } catch (Throwable ignored) {
            }
        }

        @Override
        public void onEnable() {
            tick = 0;
            samples = 0;
            sum = 0;
            try {
                apply();
            } catch (Throwable t) {
                System.err.println("[Nebula] Optimization: " + t);
            }
        }

        @Override
        public void onDisable() {
            limited = false;
            restore();
        }

        @Override
        public void onTick() {
            tick++;
            int fps = mc.getCurrentFps();
            sum += fps;
            samples++;

            // lite effects: the client's own overlays get cheaper when the game struggles
            Perf.level = !lite.value ? 0 : fps < 40 ? 2 : fps < 65 ? 1 : 0;

            try {
                if (background.value && saved) {
                    boolean bg = !mc.isWindowFocused();
                    if (bg && !limited) {
                        mc.options.getMaxFps().setValue(20);
                        limited = true;
                    } else if (!bg && limited) {
                        mc.options.getMaxFps().setValue(oMax);
                        limited = false;
                    }
                }
                // adaptive view distance: every ~4 s compare the average FPS with the target
                if (adaptive.value && saved && tick % 80 == 0 && samples > 0 && !limited) {
                    double avg = sum / (double) samples;
                    sum = 0;
                    samples = 0;
                    double t = target.value;
                    if (avg < t * 0.5 && curView > (int) minView.value) curView = Math.max((int) minView.value, curView - 2);
                    else if (avg < t * 0.85 && curView > (int) minView.value) curView--;
                    else if (avg > t * 1.4 && curView < cap()) curView++;
                }
                if (tick % 100 == 0 || (adaptive.value && tick % 20 == 0)) apply();
            } catch (Throwable ignored) {
            }
        }
    }
}
