package dev.mmcmods.lefthandfireball;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Anchors thrown fireballs visually to the exact 3D position of the player's
 * left hand (mirror of the right hand in 1st person, left arm in 3rd person)
 * and smoothly guides them onto their true server trajectory.
 */
public class FireballVisualTracker {

    public static final class TrackInfo {
        public final boolean tracked;
        public final long spawnTimeMs;
        public final double spawnX;
        public final double spawnY;
        public final double spawnZ;
        // Exact 3D vector from the server's fireball spawn point back to the player's left hand
        public final double startOffX;
        public final double startOffY;
        public final double startOffZ;

        public TrackInfo(boolean tracked, long spawnTimeMs,
                         double spawnX, double spawnY, double spawnZ,
                         double startOffX, double startOffY, double startOffZ) {
            this.tracked = tracked;
            this.spawnTimeMs = spawnTimeMs;
            this.spawnX = spawnX;
            this.spawnY = spawnY;
            this.spawnZ = spawnZ;
            this.startOffX = startOffX;
            this.startOffY = startOffY;
            this.startOffZ = startOffZ;
        }
    }

    private final Map<Integer, TrackInfo> tracked = new HashMap<Integer, TrackInfo>();

    private long lastFireballClickMs = 0L;
    private long lastHeldFireballMs = 0L;
    private float lastThrowYaw = 0f;
    private float lastThrowPitch = 0f;
    private double lastThrowEyeX = 0.0;
    private double lastThrowEyeY = 0.0;
    private double lastThrowEyeZ = 0.0;

    private int cleanupTicker = 0;

    @SuppressWarnings("unchecked")
    public void ensureRenderersInstalled() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;
        RenderManager rm = mc.getRenderManager();
        if (rm == null || rm.entityRenderMap == null) return;

        wrapRenderer(rm, EntityLargeFireball.class);
        wrapRenderer(rm, EntitySmallFireball.class);
        wrapRenderer(rm, EntityFireball.class);
    }

    @SuppressWarnings("unchecked")
    private void wrapRenderer(RenderManager rm, Class<? extends EntityFireball> clazz) {
        Render<? extends Entity> existing = rm.entityRenderMap.get(clazz);
        if (existing != null && !(existing instanceof LeftHandFireballRenderer)) {
            rm.entityRenderMap.put(clazz, new LeftHandFireballRenderer(rm, (Render<EntityFireball>) existing, this));
        }
    }

    private void recordFireballUse(EntityPlayerSP player) {
        if (player == null) return;
        ItemStack held = player.getHeldItem();
        if (held != null && held.getItem() == Items.fire_charge) {
            long now = System.currentTimeMillis();
            lastFireballClickMs = now;
            lastHeldFireballMs = now;
            lastThrowYaw = player.rotationYaw;
            lastThrowPitch = player.rotationPitch;
            lastThrowEyeX = player.posX;
            lastThrowEyeY = player.posY + player.getEyeHeight();
            lastThrowEyeZ = player.posZ;
        }
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (!event.buttonstate || event.button != 1) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.currentScreen != null) return;
        recordFireballUse(mc.thePlayer);
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR
                || event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && event.entityPlayer == mc.thePlayer) {
                recordFireballUse(mc.thePlayer);
            }
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinWorldEvent event) {
        if (event.world == null || !event.world.isRemote) return;
        if (event.entity instanceof EntityFireball) {
            getOrClassify((EntityFireball) event.entity);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ensureRenderersInstalled();

        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.thePlayer != null) {
            ItemStack held = mc.thePlayer.getHeldItem();
            if (held != null && held.getItem() == Items.fire_charge) {
                lastHeldFireballMs = System.currentTimeMillis();
            }
        }

        cleanupTicker++;
        if (cleanupTicker >= 40) {
            cleanupTicker = 0;
            long now = System.currentTimeMillis();
            Iterator<Map.Entry<Integer, TrackInfo>> it = tracked.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, TrackInfo> e = it.next();
                if (now - e.getValue().spawnTimeMs > 20000L) {
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        tracked.clear();
    }

    public TrackInfo getOrClassify(EntityFireball entity) {
        int id = entity.getEntityId();
        TrackInfo existing = tracked.get(id);
        if (existing != null) return existing;

        TrackInfo created = classify(entity);
        tracked.put(id, created);
        return created;
    }

    private TrackInfo classify(EntityFireball entity) {
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            return notTracked(now);
        }

        LeftHandFireballConfig cfg = LeftHandFireballMod.config;
        EntityPlayerSP player = mc.thePlayer;

        if (isLocalPlayerFireball(entity, player, now)) {
            boolean useClick = (now - lastFireballClickMs) <= 350L;
            float yaw = useClick ? lastThrowYaw : player.rotationYaw;
            float pitch = useClick ? lastThrowPitch : player.rotationPitch;
            double eyeX = useClick ? lastThrowEyeX : player.posX;
            double eyeY = useClick ? lastThrowEyeY : (player.posY + player.getEyeHeight());
            double eyeZ = useClick ? lastThrowEyeZ : player.posZ;

            return buildHandTrack(mc, entity, now, eyeX, eyeY, eyeZ, yaw, pitch, cfg, true);
        }

        if (cfg != null && cfg.allPlayers) {
            EntityPlayer shooter = findNearestPlayer(mc, entity);
            if (shooter != null) {
                return buildHandTrack(mc, entity, now,
                        shooter.posX, shooter.posY + shooter.getEyeHeight(), shooter.posZ,
                        shooter.rotationYaw, shooter.rotationPitch, cfg, false);
            }
        }

        return notTracked(now);
    }

    private TrackInfo buildHandTrack(Minecraft mc, EntityFireball entity, long now,
                                     double eyeX, double eyeY, double eyeZ,
                                     float yaw, float pitch,
                                     LeftHandFireballConfig cfg, boolean isLocalPlayer) {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);

        // Camera orthonormal basis in Minecraft world coordinates
        double sinY = Math.sin(yawRad);
        double cosY = Math.cos(yawRad);
        double sinP = Math.sin(pitchRad);
        double cosP = Math.cos(pitchRad);

        double fwdX = -sinY * cosP;
        double fwdY = -sinP;
        double fwdZ = cosY * cosP;

        double leftX = cosY;
        double leftZ = sinY;

        double upX = -sinY * sinP;
        double upY = cosP;
        double upZ = cosY * sinP;

        double leftAmt = (cfg != null) ? cfg.leftOffset : 0.62;
        double vertAmt = (cfg != null) ? cfg.verticalOffset : -0.38;
        double fwdAmt = (cfg != null) ? cfg.forwardOffset : 0.78;

        double handX;
        double handY;
        double handZ;

        boolean firstPerson = isLocalPlayer && mc.gameSettings.thirdPersonView == 0;
        if (firstPerson) {
            // Exact mirror of Minecraft's first-person right hand position
            handX = eyeX + leftX * leftAmt + upX * vertAmt + fwdX * fwdAmt;
            handY = eyeY + upY * vertAmt + fwdY * fwdAmt;
            handZ = eyeZ + leftZ * leftAmt + upZ * vertAmt + fwdZ * fwdAmt;
        } else {
            // 3rd-person character left hand position
            handX = eyeX + leftX * 0.42 + fwdX * 0.45;
            handY = eyeY - 0.35 + fwdY * 0.35;
            handZ = eyeZ + leftZ * 0.42 + fwdZ * 0.45;
        }

        double offX = handX - entity.posX;
        double offY = handY - entity.posY;
        double offZ = handZ - entity.posZ;

        // Clamp offset magnitude defensively in case of severe ping/teleport lag
        double len = Math.sqrt(offX * offX + offY * offY + offZ * offZ);
        if (len > 4.5) {
            double scale = 4.5 / len;
            offX *= scale;
            offY *= scale;
            offZ *= scale;
        }

        return new TrackInfo(true, now, entity.posX, entity.posY, entity.posZ, offX, offY, offZ);
    }

    private static TrackInfo notTracked(long now) {
        return new TrackInfo(false, now, 0, 0, 0, 0, 0, 0);
    }

    private boolean isLocalPlayerFireball(EntityFireball entity, EntityPlayerSP player, long now) {
        if (entity.shootingEntity == player) {
            return true;
        }

        boolean recentUse = (now - lastFireballClickMs) <= 1000L || (now - lastHeldFireballMs) <= 1000L;
        if (!recentUse) {
            return false;
        }

        double eyeX = player.posX;
        double eyeY = player.posY + player.getEyeHeight();
        double eyeZ = player.posZ;

        double distSqNow = sq(entity.posX - eyeX) + sq(entity.posY - eyeY) + sq(entity.posZ - eyeZ);
        double distSqClick = (now - lastFireballClickMs <= 1000L)
                ? (sq(entity.posX - lastThrowEyeX) + sq(entity.posY - lastThrowEyeY) + sq(entity.posZ - lastThrowEyeZ))
                : Double.MAX_VALUE;

        if (Math.min(distSqNow, distSqClick) > 6.0 * 6.0) {
            return false;
        }

        // Only reject incoming enemy fireballs flying directly toward our face
        double vx = Math.abs(entity.motionX) > 1e-4 ? entity.motionX : entity.accelerationX;
        double vy = Math.abs(entity.motionY) > 1e-4 ? entity.motionY : entity.accelerationY;
        double vz = Math.abs(entity.motionZ) > 1e-4 ? entity.motionZ : entity.accelerationZ;
        if (!Double.isNaN(vx) && !Double.isNaN(vy) && !Double.isNaN(vz)) {
            double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (speed > 1e-4) {
                Vec3 look = player.getLook(1.0f);
                double dot = (vx * look.xCoord + vy * look.yCoord + vz * look.zCoord) / speed;
                if (dot < -0.5) {
                    return false;
                }
            }
        }

        return true;
    }

    private EntityPlayer findNearestPlayer(Minecraft mc, EntityFireball entity) {
        EntityPlayer best = null;
        double bestDistSq = 5.0 * 5.0;
        for (EntityPlayer p : mc.theWorld.playerEntities) {
            double dSq = sq(entity.posX - p.posX)
                    + sq(entity.posY - (p.posY + p.getEyeHeight()))
                    + sq(entity.posZ - p.posZ);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private static double sq(double v) {
        return v * v;
    }
}
