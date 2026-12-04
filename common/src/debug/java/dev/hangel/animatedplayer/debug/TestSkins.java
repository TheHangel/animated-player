package dev.hangel.animatedplayer.debug;

import com.mojang.authlib.GameProfile;
import dev.hangel.animatedplayer.AnimatedPlayer;
import dev.hangel.animatedplayer.client.SkinInfo;
import java.awt.image.BufferedImage;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Debug-only skins and client-side players wearing them. The generated skins colour every cube face differently
 * (right side red, front green, left side blue, back yellow, top white, bottom magenta) with a brightness gradient
 * along U, the second layer as a lighter checkerboard, so wrong or mirrored UVs are obvious on screenshots.
 */
final class TestSkins {
    private static final int RED = 0xFF3030;
    private static final int GREEN = 0x30C030;
    private static final int BLUE = 0x3060FF;
    private static final int YELLOW = 0xF0E020;
    private static final int WHITE = 0xF0F0F0;
    private static final int MAGENTA = 0xD030D0;

    private TestSkins() {
    }

    static ResourceLocation generate(String name, boolean slim) {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        int arm = slim ? 3 : 4;
        cube(img, 0, 0, 8, 8, 8, false);
        cube(img, 32, 0, 8, 8, 8, true);
        cube(img, 16, 16, 8, 12, 4, false);
        cube(img, 16, 32, 8, 12, 4, true);
        cube(img, 40, 16, arm, 12, 4, false);
        cube(img, 40, 32, arm, 12, 4, true);
        cube(img, 32, 48, arm, 12, 4, false);
        cube(img, 48, 48, arm, 12, 4, true);
        cube(img, 0, 16, 4, 12, 4, false);
        cube(img, 0, 32, 4, 12, 4, true);
        cube(img, 16, 48, 4, 12, 4, false);
        cube(img, 0, 48, 4, 12, 4, true);
        // Eyes on the face so the head orientation is readable.
        img.setRGB(10, 12, 0xFF000000);
        img.setRGB(13, 12, 0xFF000000);
        ResourceLocation location = new ResourceLocation(AnimatedPlayer.MODID, "debug/" + name);
        Minecraft.getMinecraft().getTextureManager().loadTexture(location, new DynamicTexture(img));
        SkinInfo.register(location, img);
        return location;
    }

    /** Cape texture: red front, yellow back, so its orientation is readable. */
    static ResourceLocation generateCape(String name) {
        BufferedImage img = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        face(img, 1, 1, 10, 16, RED, false);
        face(img, 12, 1, 10, 16, YELLOW, false);
        face(img, 0, 1, 1, 16, BLUE, false);
        face(img, 11, 1, 1, 16, BLUE, false);
        face(img, 1, 0, 10, 1, WHITE, false);
        face(img, 11, 0, 10, 1, WHITE, false);
        ResourceLocation location = new ResourceLocation(AnimatedPlayer.MODID, "debug/" + name);
        Minecraft.getMinecraft().getTextureManager().loadTexture(location, new DynamicTexture(img));
        return location;
    }

    private static void cube(BufferedImage img, int ox, int oy, int w, int h, int d, boolean overlay) {
        face(img, ox, oy + d, d, h, RED, overlay);
        face(img, ox + d, oy + d, w, h, GREEN, overlay);
        face(img, ox + d + w, oy + d, d, h, BLUE, overlay);
        face(img, ox + d + w + d, oy + d, w, h, YELLOW, overlay);
        face(img, ox + d, oy, w, d, WHITE, overlay);
        face(img, ox + d + w, oy, w, d, MAGENTA, overlay);
    }

    private static void face(BufferedImage img, int x0, int y0, int w, int h, int rgb, boolean overlay) {
        for (int x = 0; x < w; x++) {
            float shade = overlay ? 1.0F : 0.35F + 0.65F * x / Math.max(1, w - 1);
            for (int y = 0; y < h; y++) {
                if (overlay && (x + y) % 2 == 1) {
                    continue;
                }
                int r = (int) (((rgb >> 16) & 0xFF) * shade);
                int g = (int) (((rgb >> 8) & 0xFF) * shade);
                int b = (int) ((rgb & 0xFF) * shade);
                if (overlay) {
                    r = (r + 255) / 2;
                    g = (g + 255) / 2;
                    b = (b + 255) / 2;
                }
                img.setRGB(x0 + x, y0 + y, 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
        if (!overlay) {
            img.setRGB(x0, y0, 0xFF000000);
        }
    }

    /** A player only this client knows about, wearing the given skin. */
    static final class FakePlayer extends EntityOtherPlayerMP {
        private final ResourceLocation skin;
        private final ResourceLocation cape;
        private final boolean slim;

        FakePlayer(World world, String name, ResourceLocation skin, ResourceLocation cape, boolean slim) {
            super(world, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
            this.skin = skin;
            this.cape = cape;
            this.slim = slim;
            // Every skin part shown (hat, jacket, sleeves, pants, cape).
            this.dataManager.set(EntityPlayer.PLAYER_MODEL_FLAG, (byte) 0x7F);
        }

        @Override
        public ResourceLocation getLocationSkin() {
            return this.skin;
        }

        @Override
        public ResourceLocation getLocationCape() {
            return this.cape;
        }

        @Override
        public boolean hasPlayerInfo() {
            return true;
        }

        @Override
        public boolean hasSkin() {
            return true;
        }

        @Override
        public String getSkinType() {
            return this.slim ? "slim" : "default";
        }

        void giveParrots() {
            NBTTagCompound left = new NBTTagCompound();
            left.setString("id", "minecraft:parrot");
            left.setInteger("Variant", 0);
            NBTTagCompound right = left.copy();
            right.setInteger("Variant", 3);
            this.setLeftShoulderEntity(left);
            this.setRightShoulderEntity(right);
        }
    }
}
