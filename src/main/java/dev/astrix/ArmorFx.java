package dev.astrix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Свечение вокруг надетой брони (видно от третьего лица). */
public final class ArmorFx {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static final double[] HEIGHT = {.15, .6, 1.15, 1.8};

    /** Цвет по материалу детали. */
    private static int material(ItemStack s) {
        String id = s.getItem().toString();
        if (id.contains("netherite")) return 0xFFB06CFF;
        if (id.contains("diamond")) return 0xFF5CF2FF;
        if (id.contains("gold")) return 0xFFFFD84D;
        if (id.contains("iron") || id.contains("chainmail")) return 0xFFF2F4FF;
        if (id.contains("copper")) return 0xFFFF9A62;
        if (s.isOf(Items.TURTLE_HELMET)) return 0xFF5CFF8A;
        return 0xFFD9A066;
    }

    public static void render(MinecraftClient mc) {
        if (!Config.on("Armor Effects") || mc.options.getPerspective().isFirstPerson() || mc.player.isInvisible()) return;
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        Vec3d feet = mc.player.getLerpedPos(delta);
        double t = (System.currentTimeMillis() % 3_600_000) / 1000.0;
        int style = Config.opt(Module.AURA_STYLE);
        double scale = mc.player.getHeight() / 1.8;
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = mc.player.getEquippedStack(SLOTS[i]);
            if (stack.isEmpty()) continue;
            int color = Config.opt(Module.AURA_COLOR) == 0 ? material(stack) : Config.color(Module.AURA_COLOR);
            int rgb = color & 0xFFFFFF;
            double y = HEIGHT[i] * scale;
            if (style == 0) { // кольца со шлейфом
                double spin = t * 2.5 * (i % 2 == 0 ? 1 : -1) + i;
                for (int k = 0; k < 28; k++) {
                    int alpha = 255 - k * 9;
                    double a = spin - k * .11 * (i % 2 == 0 ? 1 : -1), b = a - .11 * (i % 2 == 0 ? 1 : -1);
                    for (int side = 0; side < 2; side++) {
                        GizmoDrawing.line(feet.add(Math.cos(a + side * Math.PI) * .55, y + Math.sin(a) * .06, Math.sin(a + side * Math.PI) * .55),
                                feet.add(Math.cos(b + side * Math.PI) * .55, y + Math.sin(b) * .06, Math.sin(b + side * Math.PI) * .55),
                                alpha << 24 | rgb, 4f);
                    }
                }
            } else if (style == 1) { // искры поднимаются вверх
                for (int k = 0; k < 16; k++) {
                    double life = (t * .7 + k / 16.0 + i * .13) % 1, a = k * 2.4 + i + t * .4;
                    int alpha = (int) (255 * Math.sin(life * Math.PI));
                    Vec3d p = feet.add(Math.cos(a) * .45, y - .2 + life * .55, Math.sin(a) * .45);
                    GizmoDrawing.point(p, alpha << 24 | rgb, (float) (3 + 5 * (1 - life)));
                    if (k % 4 == 0) {
                        GizmoDrawing.line(p.add(0, -.06, 0), p.add(0, .06, 0), alpha << 24 | 0xFFFFFF, 2f);
                        GizmoDrawing.line(p.add(-.06, 0, 0), p.add(.06, 0, 0), alpha << 24 | 0xFFFFFF, 2f);
                    }
                }
            } else { // языки пламени
                for (int k = 0; k < 14; k++) {
                    double a = k * Math.PI / 7 + i * .4, wave = .5 + .5 * Math.sin(t * 9 + k * 1.7 + i);
                    Vec3d base = feet.add(Math.cos(a) * .42, y - .15, Math.sin(a) * .42);
                    Vec3d mid = base.add(Math.cos(a) * .06, .18 + wave * .1, Math.sin(a) * .06);
                    GizmoDrawing.line(base, mid, 0xD0000000 | rgb, 7f);
                    GizmoDrawing.line(mid, mid.add(0, .08 + wave * .18, 0), 0x70000000 | rgb, 3f);
                }
            }
        }
    }
}
