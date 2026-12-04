package dev.hangel.animatedplayer.compat;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Where the model's vertices go: quads with position, texture, color and normal, drawn with the texture, light map
 * and overlay the vanilla entity renderer has set up (overlay and light arguments are kept for the shared code).
 */
public final class VertexConsumer {
    private static final VertexConsumer INSTANCE = new VertexConsumer();
    private BufferBuilder buffer;
    private boolean colored;

    private VertexConsumer() {
    }

    /**
     * Starts a batch of quads; {@link #end} draws them. Without {@code colored}, the vertex colors are not sent and
     * the GL color applies (enchantment glint, translucency of invisible players).
     */
    public static VertexConsumer begin(boolean colored) {
        INSTANCE.buffer = Tessellator.getInstance().getBuffer();
        INSTANCE.colored = colored;
        INSTANCE.buffer.begin(GL11.GL_QUADS, colored ? DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL : DefaultVertexFormats.POSITION_TEX_NORMAL);
        return INSTANCE;
    }

    public static void end() {
        Tessellator.getInstance().draw();
        INSTANCE.buffer = null;
    }

    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v,
                       int overlay, int light, float nx, float ny, float nz) {
        this.buffer.pos(x, y, z).tex(u, v);
        if (this.colored) {
            this.buffer.color(red, green, blue, alpha);
        }
        this.buffer.normal(nx, ny, nz).endVertex();
    }
}
