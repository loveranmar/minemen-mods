package dev.mmcmods.lefthandfireball;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.util.ResourceLocation;

/**
 * Purely visual Render wrapper for EntityFireball. Starts the projectile at the
 * exact 3D position of the player's left hand, scales it naturally as it leaves
 * the hand, and smoothly converges it onto its true server trajectory.
 */
public class LeftHandFireballRenderer extends Render<EntityFireball> {

    private final Render<EntityFireball> delegate;
    private final FireballVisualTracker tracker;

    public LeftHandFireballRenderer(RenderManager renderManager, Render<EntityFireball> delegate, FireballVisualTracker tracker) {
        super(renderManager);
        this.delegate = delegate;
        this.tracker = tracker;
    }

    @Override
    public void doRender(EntityFireball entity, double x, double y, double z, float entityYaw, float partialTicks) {
        LeftHandFireballConfig cfg = LeftHandFireballMod.config;
        if (cfg == null || !cfg.enabled) {
            delegate.doRender(entity, x, y, z, entityYaw, partialTicks);
            return;
        }

        FireballVisualTracker.TrackInfo info = tracker.getOrClassify(entity);
        if (!info.tracked) {
            delegate.doRender(entity, x, y, z, entityYaw, partialTicks);
            return;
        }

        // Smoothly interpolated distance traveled since spawn (144+ FPS smooth)
        double ix = entity.prevPosX + (entity.posX - entity.prevPosX) * partialTicks;
        double iy = entity.prevPosY + (entity.posY - entity.prevPosY) * partialTicks;
        double iz = entity.prevPosZ + (entity.posZ - entity.prevPosZ) * partialTicks;
        double dx = ix - info.spawnX;
        double dy = iy - info.spawnY;
        double dz = iz - info.spawnZ;
        double distTraveled = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double weight = 1.0;
        if (cfg.convergeToPath && cfg.convergeDistance > 0.1f) {
            double p = Math.max(0.0, Math.min(1.0, distTraveled / (double) cfg.convergeDistance));
            // Smooth linear-to-ease decay so the left-hand arc is clearly visible then lands dead-on
            weight = 1.0 - p;
        }

        double ox = info.startOffX * weight;
        double oy = info.startOffY * weight;
        double oz = info.startOffZ * weight;

        if (cfg.scaleFromHand && distTraveled < 2.5) {
            float handScale = (float) (0.45 + 0.55 * (distTraveled / 2.5));
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + ox, y + oy, z + oz);
            GlStateManager.scale(handScale, handScale, handScale);
            delegate.doRender(entity, 0.0, 0.0, 0.0, entityYaw, partialTicks);
            GlStateManager.popMatrix();
        } else {
            delegate.doRender(entity, x + ox, y + oy, z + oz, entityYaw, partialTicks);
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFireball entity) {
        return TextureMap.locationBlocksTexture;
    }
}
