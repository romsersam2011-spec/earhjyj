package dev.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Летающий спутник: неоновый дракон, дрон или НЛО. */
public final class Pet {
    private static Vec3d pos;
    private static final Vec3d[] TAIL = new Vec3d[30];
    private static long last, step;

    private static void line(Vec3d a, Vec3d b, int color, float width) { GizmoDrawing.line(a, b, color, width); }

    private static void circle(Vec3d c, double r, double y, int color, float width) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = a + Math.PI / 12;
            line(c.add(Math.cos(a) * r, y, Math.sin(a) * r), c.add(Math.cos(b) * r, y, Math.sin(b) * r), color, width);
        }
    }

    public static void render(MinecraftClient mc) {
        if (!Config.on("Companion")) { pos = null; return; }
        long now = System.currentTimeMillis();
        double t = (now % 3_600_000) / 1000.0;
        Vec3d owner = mc.player.getLerpedPos(mc.getRenderTickCounter().getTickProgress(false));
        Vec3d goal = owner.add(Math.cos(t * .9) * 1.6, 1.9 + Math.sin(t * 2.3) * .25, Math.sin(t * .9) * 1.6);
        if (pos == null || pos.squaredDistanceTo(goal) > 100) {
            pos = goal;
            java.util.Arrays.fill(TAIL, goal);
        }
        double move = 1 - Math.exp(-Math.min(100, now - last) / 250.0); // плавно догоняет
        last = now;
        pos = pos.lerp(goal, move);
        if (now - step > 30) {
            step = now;
            System.arraycopy(TAIL, 0, TAIL, 1, TAIL.length - 1);
            TAIL[0] = pos;
        }
        int color = Config.color(Module.PET_COLOR), rgb = color & 0xFFFFFF;
        switch (Config.opt(Module.PET_STYLE)) {
            case 0 -> { // дракон: извивающееся тело, рога и глаза
                Vec3d prev = pos;
                for (int i = 1; i < TAIL.length; i++) {
                    Vec3d p = TAIL[i].add(0, Math.sin(t * 8 - i * .5) * .08, 0);
                    int alpha = 255 - i * 7;
                    line(prev, p, alpha << 24 | rgb, 16f - i * .48f);
                    if (i % 4 == 0) line(p, p.add(0, .2 - i * .004, 0), alpha << 24 | 0xFFFFFF, 3f);
                    prev = p;
                }
                Vec3d head = pos.subtract(TAIL[4]);
                Vec3d f = head.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : head.normalize();
                Vec3d side = new Vec3d(-f.z, 0, f.x).normalize().multiply(.11);
                for (int s = -1; s <= 1; s += 2) {
                    GizmoDrawing.point(pos.add(f.multiply(.08)).add(side.multiply(s)).add(0, .06, 0), 0xFFFFFFFF, 6f);
                    line(pos.add(0, .08, 0), pos.subtract(f.multiply(.25)).add(side.multiply(s * 2)).add(0, .35, 0), color, 4f);
                    line(pos, pos.add(f.multiply(.35)).add(side.multiply(s * 1.5)).add(0, -.05, 0), color, 2f);
                }
            }
            case 1 -> { // дрон: корпус, четыре винта и луч
                circle(pos, .16, 0, color, 6f);
                circle(pos, .1, .07, 0xFFFFFFFF, 3f);
                for (int i = 0; i < 4; i++) {
                    double a = Math.PI / 4 + i * Math.PI / 2;
                    Vec3d arm = pos.add(Math.cos(a) * .38, .06, Math.sin(a) * .38);
                    line(pos, arm, 0xFF777788, 5f);
                    Vec3d blade = new Vec3d(Math.cos(t * 40 + i), 0, Math.sin(t * 40 + i)).multiply(.16);
                    line(arm.subtract(blade), arm.add(blade), 0xC0FFFFFF, 3f);
                }
                GizmoDrawing.point(pos.add(0, -.06, 0), color, 10f);
                line(pos.add(0, -.1, 0), pos.add(0, -.9, 0), 0x40000000 | rgb, 8f);
            }
            default -> { // НЛО: тарелка с куполом и огнями
                circle(pos, .45, 0, color, 7f);
                circle(pos, .3, -.06, 0xFF8888A0, 5f);
                circle(pos, .2, .1, 0xC0BFF6FF, 5f);
                circle(pos, .1, .18, 0xC0BFF6FF, 4f);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4 + t * 2;
                    GizmoDrawing.point(pos.add(Math.cos(a) * .45, 0, Math.sin(a) * .45),
                            (i + (int) (t * 4)) % 2 == 0 ? 0xFFFFFFFF : 0xFFFFE14D, 6f);
                }
                for (int i = 1; i <= 4; i++) circle(pos, .08 + i * .08, -.1 - ((t * .8 + i * .25) % 1), 0x60000000 | rgb, 2f);
            }
        }
    }
}
