package dev.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Линия полёта снаряда и таймер динамита. */
public final class Aim {
    private static void line(Vec3d a, Vec3d b, int color, float width) { GizmoDrawing.line(a, b, color, width); }

    public static void render(MinecraftClient mc) {
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        if (Config.on("TNT Timer")) for (var e : mc.world.getEntities()) {
            if (e instanceof TntEntity tnt && e.squaredDistanceTo(mc.player) < 64 * 64)
                number(mc, e.getLerpedPos(delta).add(0, 1.5, 0), Math.max(0, tnt.getFuse() - delta) / 20f);
        }
        if (!Config.on("Trajectory")) return;
        for (var hand : Hand.values()) {
            if (path(mc, mc.player.getStackInHand(hand), hand, delta)) break;
        }
    }

    private static boolean path(MinecraftClient mc, ItemStack s, Hand hand, float delta) {
        var p = mc.player;
        double speed, gravity = .03, offset = 0;
        boolean arrow = false;
        if (s.isOf(Items.ENDER_PEARL) || s.isOf(Items.SNOWBALL) || s.isOf(Items.EGG)) speed = 1.5;
        else if (s.isOf(Items.SPLASH_POTION) || s.isOf(Items.LINGERING_POTION)) { speed = .5; gravity = .05; offset = -20; }
        else if (s.isOf(Items.EXPERIENCE_BOTTLE)) { speed = .7; gravity = .07; offset = -20; }
        else if (s.isOf(Items.BOW) && p.isUsingItem() && p.getActiveItem() == s) {
            float f = p.getItemUseTime() / 20f;
            speed = Math.min(1, (f * f + 2 * f) / 3) * 3;
            gravity = .05;
            arrow = true;
        } else if (s.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(s)) { speed = 3.15; gravity = .05; arrow = true; }
        else if (s.isOf(Items.TRIDENT) && p.isUsingItem() && p.getActiveItem() == s) { speed = 2.5; gravity = .05; arrow = true; }
        else return false;

        double yaw = Math.toRadians(p.getYaw(delta)), pitch = Math.toRadians(p.getPitch(delta));
        Vec3d v = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch + Math.toRadians(offset)),
                Math.cos(yaw) * Math.cos(pitch)).normalize().multiply(speed);
        Vec3d own = p.getVelocity();
        v = v.add(own.x, p.isOnGround() ? 0 : own.y, own.z);
        Vec3d pos = p.getCameraPosVec(delta).add(0, -.1, 0);
        // в первом лице линия начинается чуть сбоку, иначе её не видно
        double side = hand == Hand.MAIN_HAND ? 1 : -1;
        Vec3d shift = new Vec3d(-Math.cos(yaw) * .25 * side, -.15, -Math.sin(yaw) * .25 * side);
        Vec3d shown = pos.add(shift);
        int color = Config.color(Module.AIM_COLOR);
        for (int i = 1; i <= 150; i++) {
            if (!arrow) v = v.add(0, -gravity, 0).multiply(.99);
            Vec3d next = pos.add(v);
            if (arrow) v = v.multiply(.99).add(0, -gravity, 0);
            var block = mc.world.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, p));
            Vec3d end = block.getType() == HitResult.Type.MISS ? next : block.getPos();
            boolean stop = block.getType() != HitResult.Type.MISS, target = false;
            double best = pos.squaredDistanceTo(end);
            for (var e : mc.world.getEntities()) {
                if (e == p || !(e instanceof LivingEntity l) || !l.isAlive() || e.getId() <= -1000) continue;
                var hit = e.getBoundingBox().expand(.3).raycast(pos, next);
                if (hit.isPresent() && pos.squaredDistanceTo(hit.get()) < best) {
                    best = pos.squaredDistanceTo(hit.get());
                    end = hit.get();
                    stop = target = true;
                }
            }
            Vec3d draw = end.add(shift.multiply(Math.max(0, 1 - i / 10.0)));
            line(shown, draw, color, 2.5f);
            shown = draw;
            if (stop) {
                mark(end, target ? 0xFFEF4444 : color);
                break;
            }
            pos = next;
            if (pos.y < mc.world.getBottomY()) break;
        }
        return true;
    }

    /** Кольцо и крестик в точке падения; красные, если попадёт в существо. */
    private static void mark(Vec3d at, int color) {
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10, b = a + Math.PI / 10;
            line(at.add(Math.cos(a) * .35, .03, Math.sin(a) * .35), at.add(Math.cos(b) * .35, .03, Math.sin(b) * .35), color, 3f);
        }
        line(at.add(-.15, .03, 0), at.add(.15, .03, 0), color, 3f);
        line(at.add(0, .03, -.15), at.add(0, .03, .15), color, 3f);
        GizmoDrawing.point(at, 0xFFFFFFFF, 6f);
    }

    /** Секунды над динамитом, нарисованные отрезками и повёрнутые к игроку. */
    private static void number(MinecraftClient mc, Vec3d at, float seconds) {
        String text = String.format(java.util.Locale.ROOT, "%.1f", seconds);
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        int color = seconds > 2.5f ? 0xFF22C55E : seconds > 1 ? 0xFFF59E0B : 0xFFEF4444;
        String[] digits = {"abcdef", "bc", "abged", "abgcd", "fgbc", "afgcd", "afgedc", "abc", "abcdefg", "abcdfg"};
        double x = -(text.length() - 1) * .16 - .1;
        for (char c : text.toCharArray()) {
            Vec3d o = at.add(right.multiply(x)), w = right.multiply(.2);
            if (c == '.') GizmoDrawing.point(o.add(right.multiply(.05)), color, 7f);
            else for (char seg : digits[c - '0'].toCharArray()) {
                Vec3d a = o, b = o.add(w);
                switch (seg) {
                    case 'a' -> { a = o.add(0, .36, 0); b = a.add(w); }
                    case 'b' -> { a = b.add(0, .18, 0); b = b.add(0, .36, 0); }
                    case 'c' -> { a = b; b = b.add(0, .18, 0); }
                    case 'e' -> b = o.add(0, .18, 0);
                    case 'f' -> { a = o.add(0, .18, 0); b = o.add(0, .36, 0); }
                    case 'g' -> { a = o.add(0, .18, 0); b = a.add(w); }
                    default -> { }
                }
                line(a, b, color, 4f);
            }
            x += c == '.' ? .14 : .3;
        }
    }
}
