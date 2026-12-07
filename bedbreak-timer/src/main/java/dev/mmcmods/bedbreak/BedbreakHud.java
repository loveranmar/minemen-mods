package dev.mmcmods.bedbreak;

import cc.polyfrost.oneconfig.config.annotations.Color;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.hud.BasicHud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import net.minecraft.client.Minecraft;

import java.util.Locale;

/**
 * Draggable OneConfig HUD displaying the 10:00 Fireball Fight bedbreak countdown,
 * flashing red at 5, 3, 2, 1, and then counting up from 10:00 until match end.
 * Inside the HUD Editor (example mode), smoothly previews normal -> red flash -> count-up live.
 */
public class BedbreakHud extends BasicHud {

    @Switch(name = "Show Label")
    public boolean showLabel = false;

    @Color(name = "Normal Color")
    public OneColor normalColor = new OneColor(255, 255, 255);

    @Color(name = "Warning Color (<= 5s)")
    public OneColor warningColor = new OneColor(255, 55, 55);

    @Color(name = "Flash Color")
    public OneColor flashColor = new OneColor(255, 255, 255);

    @Color(name = "Count-Up Color (10:00+)")
    public OneColor countUpColor = new OneColor(255, 170, 0);

    public BedbreakHud() {
        super(true, 10f, 10f, 1.3f, false, false, 0f, 0f, 0f, new OneColor(0, 0, 0, 120), false, 0f, new OneColor(0, 0, 0));
    }

    /** Computes an 11-second animated preview loop when editing HUD position. */
    private long getExampleCycleMs() {
        return System.currentTimeMillis() % 11000L;
    }

    private String getDisplayText(boolean example) {
        if (example) {
            long ms = getExampleCycleMs();
            if (ms < 2000L) {
                return showLabel ? "Bedbreak: 09:42" : "09:42";
            } else if (ms < 7000L) {
                int sec = 5 - (int) ((ms - 2000L) / 1000L);
                if (sec < 1) sec = 1;
                String t = String.format(Locale.US, "00:%02d", sec);
                return showLabel ? "Bedbreak: " + t : t;
            } else {
                int extra = (int) ((ms - 7000L) / 1000L);
                String t = String.format(Locale.US, "10:%02d", extra);
                return showLabel ? "Time: " + t : t;
            }
        }
        FireballMatchTracker tracker = BedbreakTimerMod.tracker;
        String time = (tracker != null) ? tracker.getFormattedTime() : "10:00";
        if (!showLabel) return time;
        if (tracker != null && tracker.isBedsBroken()) {
            return "Time: " + time;
        }
        return "Bedbreak: " + time;
    }

    private float getPreviewFlashIntensity(long ms) {
        BedbreakConfig cfg = BedbreakTimerMod.config;
        if (cfg != null && !cfg.flashEnabled) return 0f;
        // Flash at 5 (2000ms), 3 (4000ms), 2 (5000ms), 1 (6000ms), 10:00 (7000ms)
        long[] triggers = new long[] { 2000L, 4000L, 5000L, 6000L, 7000L };
        for (long tr : triggers) {
            long age = ms - tr;
            if (age >= 0L && age <= 420L) {
                float norm = 1.0f - (age / 420.0f);
                return norm * norm;
            }
        }
        return 0f;
    }

    private int getDisplayColor(boolean example, float flash) {
        int baseRgb;
        if (example) {
            long ms = getExampleCycleMs();
            if (ms < 2000L) {
                baseRgb = normalColor.getRGB();
            } else if (ms < 7000L) {
                baseRgb = warningColor.getRGB();
            } else {
                baseRgb = countUpColor.getRGB();
            }
        } else {
            FireballMatchTracker tracker = BedbreakTimerMod.tracker;
            if (tracker == null) return normalColor.getRGB();
            if (tracker.isBedsBroken()) {
                baseRgb = countUpColor.getRGB();
            } else if (tracker.isWarningRed()) {
                baseRgb = warningColor.getRGB();
            } else {
                baseRgb = normalColor.getRGB();
            }
        }

        if (flash > 0.01f) {
            return blendRgb(baseRgb, flashColor.getRGB(), flash);
        }
        return baseRgb;
    }

    private static int blendRgb(int c1, int c2, float t) {
        int a1 = (c1 >>> 24) & 0xFF;
        int r1 = (c1 >>> 16) & 0xFF;
        int g1 = (c1 >>> 8) & 0xFF;
        int b1 = c1 & 0xFF;

        int r2 = (c2 >>> 16) & 0xFF;
        int g2 = (c2 >>> 8) & 0xFF;
        int b2 = c2 & 0xFF;

        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        if (a1 == 0) a1 = 255;
        return (a1 << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    @Override
    protected void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
        String text = getDisplayText(example);
        BedbreakConfig cfg = BedbreakTimerMod.config;
        float flash = 0f;
        if (cfg == null || cfg.flashEnabled) {
            if (example) {
                flash = getPreviewFlashIntensity(getExampleCycleMs());
            } else if (BedbreakTimerMod.tracker != null) {
                flash = BedbreakTimerMod.tracker.getFlashIntensity();
            }
        }

        int rgb = getDisplayColor(example, flash);
        float drawScale = scale;
        float drawX = x;
        float drawY = y;
        if (flash > 0.01f) {
            float extra = 1.0f + 0.14f * flash;
            float baseW = getTextWidth(text) * scale;
            float baseH = 9f * scale;
            drawScale = scale * extra;
            drawX = x - (baseW * (extra - 1.0f)) * 0.5f;
            drawY = y - (baseH * (extra - 1.0f)) * 0.5f;
        }

        TextRenderer.drawScaledString(text, drawX, drawY, rgb, TextRenderer.TextType.SHADOW, drawScale);
    }

    private static float getTextWidth(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return 30f;
        return mc.fontRendererObj.getStringWidth(text);
    }

    @Override
    protected float getWidth(float scale, boolean example) {
        return getTextWidth(getDisplayText(example)) * scale;
    }

    @Override
    protected float getHeight(float scale, boolean example) {
        return 9f * scale;
    }

    @Override
    protected boolean shouldShow() {
        return super.shouldShow()
                && BedbreakTimerMod.tracker != null
                && BedbreakTimerMod.tracker.isActive();
    }
}
