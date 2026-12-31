package com.xtoxray.client.tools;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//#if >=1.21.11
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
//#else
//$ import com.mojang.blaze3d.vertex.PoseStack;
//$ import com.mojang.blaze3d.vertex.VertexConsumer;
//$ import java.util.ArrayList;
//$ import java.util.List;
//$ import net.minecraft.client.Camera;
//$ import net.minecraft.client.gui.Font;
//$ import net.minecraft.client.renderer.MultiBufferSource;
//$ import net.minecraft.client.renderer.RenderType;
//$ import org.joml.Matrix4f;
//$ import org.joml.Quaternionf;
//#endif

/** Lines, boxes and texts in the world that are visible through walls. From 1.21.11 on the game can do this itself (gizmos). */
public final class WorldDraw {
    private WorldDraw() {
    }

    /** What is drawn until this is closed stays visible until the next call. */
    public interface Collection extends AutoCloseable {
        @Override
        void close();
    }

    //#if >=1.21.11
    static Collection collect(Minecraft client) {
        return client.collectPerTickGizmos()::close;
    }

    static void line(Vec3 from, Vec3 to, int color, float width) {
        Gizmos.line(from, to, color, width).setAlwaysOnTop();
    }

    static void box(AABB box, int color, float width, int fill) {
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, width, fill)).setAlwaysOnTop();
    }

    static void text(String text, Vec3 pos, int color, float scale) {
        Gizmos.billboardText(text, pos, TextGizmo.Style.forColorAndCentered(color).withScale(scale)).setAlwaysOnTop();
    }
    //#else
    //$ private record Line(Vec3 from, Vec3 to, int color, float width) {
    //$ }
    //$
    //$ private record Box(AABB box, int color) {
    //$ }
    //$
    //$ private record Text(String text, Vec3 pos, int color, float scale) {
    //$ }
    //$
    //$ private static final int FULL_LIGHT = 0xF000F0;
    //$ private static List<Line> newLines = new ArrayList<>();
    //$ private static List<Box> newBoxes = new ArrayList<>();
    //$ private static List<Text> newTexts = new ArrayList<>();
    //$ private static List<Line> lines = List.of();
    //$ private static List<Box> boxes = List.of();
    //$ private static List<Text> texts = List.of();
    //$
    //$ static Collection collect(Minecraft client) {
    //$     newLines = new ArrayList<>();
    //$     newBoxes = new ArrayList<>();
    //$     newTexts = new ArrayList<>();
    //$     return () -> {
    //$         lines = newLines;
    //$         boxes = newBoxes;
    //$         texts = newTexts;
    //$     };
    //$ }
    //$
    //$ public static void clear() {
    //$     lines = List.of();
    //$     boxes = List.of();
    //$     texts = List.of();
    //$ }
    //$
    //$ static void line(Vec3 from, Vec3 to, int color, float width) {
    //$     newLines.add(new Line(from, to, color, width));
    //$ }
    //$
    //$ static void box(AABB box, int color, float width, int fill) {
    //$     if (fill >>> 24 != 0) newBoxes.add(new Box(box, fill));
    //$     double[] x = {box.minX, box.maxX}, y = {box.minY, box.maxY}, z = {box.minZ, box.maxZ};
    //$     for (int a = 0; a < 2; a++) {
    //$         for (int b = 0; b < 2; b++) {
    //$             line(new Vec3(x[0], y[a], z[b]), new Vec3(x[1], y[a], z[b]), color, width);
    //$             line(new Vec3(x[a], y[0], z[b]), new Vec3(x[a], y[1], z[b]), color, width);
    //$             line(new Vec3(x[a], y[b], z[0]), new Vec3(x[a], y[b], z[1]), color, width);
    //$         }
    //$     }
    //$ }
    //$
    //$ static void text(String text, Vec3 pos, int color, float scale) {
    //$     newTexts.add(new Text(text, pos, color, scale));
    //$ }
    //$
    //$ /** Called at the end of the world rendering; everything is relative to the camera. */
    //$ public static void render(Minecraft client) {
    //$     if (client.level == null || lines.isEmpty() && boxes.isEmpty() && texts.isEmpty()) return;
    //$     Camera camera = client.gameRenderer.getMainCamera();
    //$     Vec3 eye = camera.getPosition();
    //$     PoseStack pose = new PoseStack();
    //$     pose.mulPose(camera.rotation().conjugate(new Quaternionf()));
    //$     Matrix4f matrix = pose.last().pose();
    //$     MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
    //#if <1.21.5
    //$     // Here "no depth test" only means that nobody changes it, and Sodium leaves it on.
    //$     boolean depthTest = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
    //$     com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
    //#endif
    //$     // Colored quads without a depth test, i.e. through walls. Every version has this type.
    //$     RenderType type = RenderType.textBackgroundSeeThrough();
    //$     VertexConsumer quads = buffers.getBuffer(type);
    //$     for (Box b : boxes) fill(quads, matrix, b.box().move(-eye.x, -eye.y, -eye.z), b.color());
    //$     // The size of one pixel at a distance of one block.
    //$     double pixel = 2 * Math.tan(Math.toRadians(client.options.fov().get()) / 2) / Math.max(1, client.getWindow().getHeight());
    //$     for (Line l : lines) stroke(quads, matrix, l.from().subtract(eye), l.to().subtract(eye), l.color(), l.width() * pixel / 2, new Vec3(camera.getLookVector()));
    //$     buffers.endBatch(type);
    //$     Font font = client.font;
    //$     for (Text t : texts) {
    //$         pose.pushPose();
    //$         pose.translate(t.pos().x - eye.x, t.pos().y - eye.y, t.pos().z - eye.z);
    //$         pose.mulPose(camera.rotation());
    //$         float size = t.scale() / 16;
    //$         pose.scale(size, -size, size);
    //$         font.drawInBatch(t.text(), -font.width(t.text()) / 2f, -font.lineHeight / 2f, t.color(), false, pose.last().pose(), buffers,
    //$             Font.DisplayMode.SEE_THROUGH, 0, FULL_LIGHT);
    //$         pose.popPose();
    //$     }
    //$     buffers.endBatch();
    //#if <1.21.5
    //$     if (depthTest) com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    //#endif
    //$ }
    //$
    //$ /** A line is a thin quad that faces the camera. The part behind the camera is cut off. */
    //$ private static void stroke(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, int color, double halfWidth, Vec3 look) {
    //$     double near = 0.05, da = a.dot(look), db = b.dot(look);
    //$     if (da < near && db < near) return;
    //$     if (da < near) a = a.lerp(b, (near - da) / (db - da));
    //$     else if (db < near) b = b.lerp(a, (near - db) / (da - db));
    //$     Vec3 way = b.subtract(a);
    //$     Vec3 sideA = way.cross(a).normalize().scale(halfWidth * Math.max(near, a.dot(look)));
    //$     Vec3 sideB = way.cross(b).normalize().scale(halfWidth * Math.max(near, b.dot(look)));
    //$     quad(out, matrix, color, a.add(sideA), a.subtract(sideA), b.subtract(sideB), b.add(sideB));
    //$ }
    //$
    //$ private static void fill(VertexConsumer out, Matrix4f m, AABB b, int color) {
    //$     Vec3[] c = new Vec3[8];
    //$     for (int i = 0; i < 8; i++) c[i] = new Vec3((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ);
    //$     quad(out, m, color, c[0], c[1], c[3], c[2]);
    //$     quad(out, m, color, c[4], c[5], c[7], c[6]);
    //$     quad(out, m, color, c[0], c[1], c[5], c[4]);
    //$     quad(out, m, color, c[2], c[3], c[7], c[6]);
    //$     quad(out, m, color, c[0], c[2], c[6], c[4]);
    //$     quad(out, m, color, c[1], c[3], c[7], c[5]);
    //$ }
    //$
    //$ /** Both sides, because the back of a quad is not drawn. */
    //$ private static void quad(VertexConsumer out, Matrix4f m, int color, Vec3... c) {
    //$     for (int i = 0; i < 4; i++) vertex(out, m, c[i], color);
    //$     for (int i = 3; i >= 0; i--) vertex(out, m, c[i], color);
    //$ }
    //$
    //$ private static void vertex(VertexConsumer out, Matrix4f m, Vec3 v, int color) {
    //$     out.addVertex(m, (float) v.x, (float) v.y, (float) v.z).setColor(color).setLight(FULL_LIGHT);
    //$ }
    //#endif
}
