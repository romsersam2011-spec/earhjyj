package dev.astrix;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Эффекты убийства с копией жертвы. Копия существует только у тебя. */
public final class Ghost {
    private static final int LIFE = 60;
    private static LivingEntity body;
    private static ClientWorld world;
    private static Vec3d start;
    private static int age, style, nextId = -1000;
    private static float yaw;

    /** Копия игрока: берёт скин оригинала из списка игроков. */
    private static final class Copy extends OtherClientPlayerEntity {
        private final PlayerListEntry skin;
        Copy(ClientWorld w, PlayerListEntry skin) {
            super(w, new GameProfile(UUID.randomUUID(), "ghost"));
            this.skin = skin;
        }
        protected PlayerListEntry getPlayerListEntry() { return skin; }
        public boolean isModelPartVisible(PlayerModelPart part) { return true; }
        public boolean shouldRenderName() { return false; }
    }

    public static void start(MinecraftClient mc, LivingEntity src, int kind) {
        remove();
        LivingEntity copy = null;
        if (src instanceof AbstractClientPlayerEntity p) {
            var net = mc.getNetworkHandler();
            copy = new Copy(mc.world, net == null ? null : net.getPlayerListEntry(p.getUuid()));
        } else if (src.getType().create(mc.world, SpawnReason.LOAD) instanceof LivingEntity l) {
            var data = src.getDataTracker().getChangedEntries(); // цвет овцы, детёныш и прочий вид
            if (data != null) l.getDataTracker().writeUpdatedEntries(data);
            copy = l;
        }
        if (copy == null) return;
        for (var slot : EquipmentSlot.values()) copy.equipStack(slot, src.getEquippedStack(slot).copy());
        copy.setId(nextId--);
        copy.setHealth(1);
        copy.deathTime = 0;
        copy.hurtTime = 0;
        copy.setPose(EntityPose.STANDING);
        copy.setInvisible(false);
        copy.setCustomNameVisible(false);
        copy.setNoGravity(true);
        copy.setSilent(true);
        copy.noClip = true;
        start = new Vec3d(src.getX(), src.getY(), src.getZ());
        yaw = src.getBodyYaw();
        copy.refreshPositionAndAngles(start.x, start.y, start.z, yaw, 0);
        copy.setBodyYaw(yaw);
        copy.setHeadYaw(yaw);
        mc.world.addEntity(copy);
        src.setInvisible(true);
        body = copy;
        world = mc.world;
        style = kind;
        age = 0;
    }

    private static void remove() {
        if (body != null) world.removeEntity(body.getId(), Entity.RemovalReason.DISCARDED);
        body = null;
    }

    public static void tick(MinecraftClient mc) {
        if (body == null) return;
        if (mc.world != world || ++age > LIFE) { remove(); return; }
        double t = age / (double) LIFE, y = start.y, h = body.getHeight();
        float turn = yaw;
        switch (style) {
            case 0 -> { y += t * t * 9; turn += age * 4; }              // вознесение
            case 1 -> y -= (h + .2) * Math.min(1, t * 1.3);             // пески
            case 2 -> y -= age < 24 ? 0 : (age - 24) * .18;             // растение
            case 3 -> {                                                 // нокаут
                y += age < 20 ? Math.sin(age / 20.0 * Math.PI) * 2.2 : 0;
                if (age < 20) turn += age * 36;
                else body.deathTime = Math.min(20, age - 19);
            }
            default -> { y += t * 1.6; turn += age * age * .8f; }       // воронка
        }
        body.setPosition(start.x, y, start.z);
        body.setYaw(turn);
        body.setBodyYaw(turn);
        body.setHeadYaw(turn);
        if (style == 4 && age > 48) body.setInvisible(true);
    }

    private static Vec3d around(double radius, double angle, double y) {
        return start.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    private static void line(Vec3d a, Vec3d b, int color, float width) { GizmoDrawing.line(a, b, color, width); }

    public static void render(MinecraftClient mc) {
        if (body == null || mc.world != world) return;
        float now = age + mc.getRenderTickCounter().getTickProgress(false);
        double t = Math.min(1, now / LIFE), h = body.getHeight();
        switch (style) {
            case 0 -> { // крылья, нимб и искры
                Vec3d at = new Vec3d(body.getX(), body.getY() + h * .7, body.getZ());
                double a = Math.toRadians(body.getBodyYaw()), flap = Math.sin(now * .5) * .35;
                Vec3d side = new Vec3d(Math.cos(a), 0, Math.sin(a));
                for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 7; i++) {
                    Vec3d tip = at.add(side.multiply(s * (.6 + i * .16))).add(0, .6 - i * .13 + flap, 0);
                    line(at, tip, 0xE0FFFFFF, 7f);
                    line(tip, tip.add(0, -.45, 0), 0xB0FFF6D0, 5f);
                }
                for (int i = 0; i < 24; i++) {
                    double b = i * Math.PI / 12;
                    Vec3d p = at.add(Math.cos(b) * .35, h * .55, Math.sin(b) * .35);
                    GizmoDrawing.point(p, 0xFFFFE066, 5f);
                    GizmoDrawing.point(around(.9, b + now * .1, (i * .13 + now * .04) % 3), 0xFFFFFFFF, 4f);
                }
            }
            case 1 -> { // песчаная воронка
                for (int i = 0; i < 90; i++) {
                    double r = .15 + (i % 30) / 24.0, b = i * 2.4 + now * .25 / r;
                    double jump = Math.abs(Math.sin(now * .3 + i)) * .5 * (1 - t);
                    GizmoDrawing.point(around(r, b, .05 + jump), i % 3 == 0 ? 0xFFB89B62 : 0xFFE3CC8F, 7f);
                }
            }
            case 2 -> { // пасть растения: зубастые лепестки смыкаются
                double grow = Math.min(1, now / 10), shut = Math.min(1, Math.max(0, (now - 16) / 8));
                double sink = Math.max(0, now - 30) * .12;
                for (int i = 0; i < 12; i++) {
                    double b = i * Math.PI / 6;
                    Vec3d root = around(.3, b, -sink);
                    Vec3d mid = around(1.0 - shut * .35, b, h * .6 * grow - sink);
                    Vec3d tip = around(.95 - shut * .9, b, (h + .2) * grow - sink);
                    line(root, mid, 0xFF2F7D32, 14f);
                    line(mid, tip, 0xFF8E2444, 11f);
                    line(tip, around(.7 - shut * .7, b + .2, (h - .05) * grow - sink), 0xFFFFFFFF, 4f);
                }
            }
            case 3 -> { // звёздочки над головой и пыль
                for (int i = 0; i < 5; i++)
                    GizmoDrawing.point(around(.6, i * 1.256 + now * .3, age < 20 ? h + .5 : .7), 0xFFFFE14D, 10f);
                if (now > 20 && now < 32) for (int i = 0; i < 24; i++)
                    GizmoDrawing.point(around((now - 20) * .12, i * .2618, .1), 0xC0D8D0C0, 8f);
            }
            default -> { // тёмная воронка
                Vec3d core = start.add(0, h * .5 + 1.6 * t, 0);
                GizmoDrawing.point(core, 0xFF05000A, (float) (10 + 50 * Math.sin(Math.PI * t)));
                for (int i = 0; i < 80; i++) {
                    double r = 1.8 * ((i / 80.0 - now * .025) % 1 + 1) % 1.8, b = i * .7 + now * .35;
                    Vec3d p = core.add(Math.cos(b) * r, Math.sin(b * 1.7) * r * .25, Math.sin(b) * r);
                    line(p, p.lerp(core, .15), i % 2 == 0 ? 0xFF9B5CFF : 0xFF4B1D8F, 3f);
                }
            }
        }
    }
}
