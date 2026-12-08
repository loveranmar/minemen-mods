package dev.mmcmods.enemyrespawn;

import cc.polyfrost.oneconfig.config.annotations.Exclude;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.hud.BasicHud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Centered two-line HUD matching the exact screenshot style:
 *   Phase 1 (3.0s Respawning):
 *     §c<enemy> DIED!
 *     §eRespawning in §d<X.X>§e...
 *   Phase 2 (3.0s Spawn Protection):
 *     §a<enemy> RESPAWNED!
 *     §eSpawn Prot: §d<X.X>§e...
 * Inside the HUD Editor (example mode), loops live through both phases so you
 * can preview and position it at the same time.
 */
public class EnemyRespawnHud extends BasicHud {

    @Exclude
    private static final transient float LINE_STEP = 11f;
    @Exclude
    private static final transient float ENTRY_GAP = 4f;

    public EnemyRespawnHud() {
        super(true, 100f, 30f, 1.2f, false, false, 0f, 0f, 0f, new OneColor(0, 0, 0, 120), false, 0f, new OneColor(0, 0, 0));
    }

    private List<String[]> buildEntries(boolean example) {
        List<String[]> out = new ArrayList<String[]>();
        EnemyRespawnTracker tracker = EnemyRespawnTimerMod.tracker;

        if (example) {
            long respawnMs = (tracker != null) ? tracker.getRespawnDurationMs() : 3000L;
            long spawnProtMs = (tracker != null) ? tracker.getSpawnProtDurationMs() : 3000L;
            long cycle = respawnMs + spawnProtMs;
            if (cycle <= 0L) cycle = 3000L;
            long elapsed = System.currentTimeMillis() % cycle;
            if (elapsed < respawnMs) {
                double rem = (respawnMs - elapsed) / 1000.0;
                out.add(new String[] {
                        "\u00a7cilymayo DIED!",
                        "\u00a7eRespawning in \u00a7d" + String.format(Locale.US, "%.1f", rem) + "\u00a7e..."
                });
            } else {
                double rem = (cycle - elapsed) / 1000.0;
                out.add(new String[] {
                        "\u00a7ailymayo RESPAWNED!",
                        "\u00a7eSpawn Prot: \u00a7d" + String.format(Locale.US, "%.1f", rem) + "\u00a7e..."
                });
            }
            return out;
        }

        if (tracker == null) return out;

        long now = System.currentTimeMillis();
        long respawnMs = tracker.getRespawnDurationMs();
        long spawnProtMs = tracker.getSpawnProtDurationMs();

        List<EnemyRespawnTracker.EnemyState> states = tracker.getActiveStates();
        for (EnemyRespawnTracker.EnemyState st : states) {
            long elapsed = now - st.deathTimeMs;
            if (elapsed < 0L) elapsed = 0L;

            if (elapsed < respawnMs) {
                double rem = (respawnMs - elapsed) / 1000.0;
                if (rem < 0.0) rem = 0.0;
                out.add(new String[] {
                        "\u00a7c" + st.name + " DIED!",
                        "\u00a7eRespawning in \u00a7d" + String.format(Locale.US, "%.1f", rem) + "\u00a7e..."
                });
            } else if (spawnProtMs > 0L && elapsed < respawnMs + spawnProtMs) {
                double rem = (respawnMs + spawnProtMs - elapsed) / 1000.0;
                if (rem < 0.0) rem = 0.0;
                out.add(new String[] {
                        "\u00a7a" + st.name + " RESPAWNED!",
                        "\u00a7eSpawn Prot: \u00a7d" + String.format(Locale.US, "%.1f", rem) + "\u00a7e..."
                });
            }
        }
        return out;
    }

    private static float getStringWidth(String s) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return 80f;
        return mc.fontRendererObj.getStringWidth(s);
    }

    private float computeBaseWidth(List<String[]> entries) {
        float maxW = 0f;
        for (String[] pair : entries) {
            for (String line : pair) {
                float w = getStringWidth(line);
                if (w > maxW) maxW = w;
            }
        }
        return maxW > 0f ? maxW : 90f;
    }

    private float computeBaseHeight(List<String[]> entries) {
        if (entries.isEmpty()) return LINE_STEP + 9f;
        int n = entries.size();
        return n * (LINE_STEP + 9f) + (n - 1) * ENTRY_GAP;
    }

    @Override
    protected void draw(UMatrixStack matrices, float x, float y, float scale, boolean example) {
        List<String[]> entries = buildEntries(example);
        if (entries.isEmpty()) return;

        float boxW = computeBaseWidth(entries) * scale;
        float curY = y;

        for (int i = 0; i < entries.size(); i++) {
            String[] pair = entries.get(i);
            for (int j = 0; j < pair.length; j++) {
                String line = pair[j];
                float lineW = getStringWidth(line) * scale;
                float drawX = x + (boxW - lineW) * 0.5f;
                TextRenderer.drawScaledString(line, drawX, curY, 0xFFFFFFFF, TextRenderer.TextType.SHADOW, scale);
                curY += (j == 0 ? LINE_STEP : 9f) * scale;
            }
            if (i < entries.size() - 1) {
                curY += ENTRY_GAP * scale;
            }
        }
    }

    @Override
    protected float getWidth(float scale, boolean example) {
        return computeBaseWidth(buildEntries(example)) * scale;
    }

    @Override
    protected float getHeight(float scale, boolean example) {
        return computeBaseHeight(buildEntries(example)) * scale;
    }

    @Override
    protected boolean shouldShow() {
        return super.shouldShow()
                && EnemyRespawnTimerMod.tracker != null
                && EnemyRespawnTimerMod.tracker.hasActiveDisplay();
    }
}
