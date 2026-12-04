package dev.hangel.animatedplayer.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import dev.hangel.animatedplayer.AnimatedPlayer;
import dev.hangel.animatedplayer.client.model.ModelBox;

/**
 * What the mod needs to know about a skin, read on the CPU when the skin is loaded (1.7.10 read the downloaded image;
 * the first port read the texture back from the GPU instead, which stalls rendering and is gone in later versions).
 * <ul>
 * <li>the face features drawn in the hidden area (x 24..31, y 0..3): eyes, eyebrows, mouth;</li>
 * <li>which pixels are opaque, so transparent voxels of the 3D layers are skipped.</li>
 * </ul>
 */
public final class SkinInfo implements ModelBox.SkinPixels {
    private static final Map<ResourceLocation, SkinInfo> CACHE = new HashMap<>();

    public final boolean eyes1;
    public final boolean eyes2;
    public final boolean eyes3;
    public final boolean eyebrows;
    public final boolean mouth;
    private final long[] opaqueRows = new long[64];
    /** Pixels the skin's author painted: non-transparent in the image as authored (64 rows; 32 for old skins). */
    private final long[] paintedRows;

    private SkinInfo(FaceFeatures face, BufferedImage image) {
        this.eyes1 = face.eyes1;
        this.eyes2 = face.eyes2;
        this.eyes3 = face.eyes3;
        this.eyebrows = face.eyebrows;
        this.mouth = face.mouth;
        this.paintedRows = face.painted;
        int height = Math.min(64, image.getHeight());
        int width = Math.min(64, image.getWidth());
        for (int y = 0; y < height; y++) {
            long row = 0L;
            for (int x = 0; x < width; x++) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    row |= 1L << x;
                }
            }
            this.opaqueRows[y] = row;
        }
    }

    public static SkinInfo of(FaceFeatures face, BufferedImage finalImage) {
        return new SkinInfo(face, finalImage);
    }

    @Override
    public boolean isPainted(int pixel) {
        int y = pixel >> 6;
        return y < 64 && (this.paintedRows[y] >>> (pixel & 63) & 1L) != 0;
    }

    @Override
    public boolean isOpaque(int pixel) {
        int y = pixel >> 6;
        return y < 64 && (this.opaqueRows[y] >>> (pixel & 63) & 1L) != 0;
    }

    /** Info for a skin texture, or null while it is not loaded yet. */
    public static SkinInfo get(ResourceLocation location) {
        SkinInfo cached = CACHE.get(location);
        if (cached != null) {
            return cached;
        }
        ITextureObject texture = Minecraft.getMinecraft().getTextureManager().getTexture(location);
        SkinInfo info = null;
        if (texture instanceof ThreadDownloadImageData) {
            // Downloaded skin: read the downloaded file from the game's skin cache (once it is there).
            info = readCacheFile(location, ObfuscationReflectionHelper.getPrivateValue(ThreadDownloadImageData.class,
                    (ThreadDownloadImageData) texture, "field_152434_e"));
        } else if (texture == null || texture instanceof SimpleTexture) {
            // Resource skins (default skins, the mod's copies of them), loaded or not yet drawn.
            info = readResource(location);
        }
        if (info != null) {
            CACHE.put(location, info);
        }
        return info;
    }

    private static final java.util.Set<ResourceLocation> LOGGED = new java.util.HashSet<>();

    private static SkinInfo readCacheFile(ResourceLocation location, File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        try (InputStream stream = new FileInputStream(file)) {
            BufferedImage raw = TextureUtil.readBufferedImage(stream);
            if (LOGGED.add(location)) {
                AnimatedPlayer.LOGGER.info("Skin {} read from the skin cache ({})", location, file);
            }
            FaceFeatures face = FaceFeatures.read(raw);
            if (raw.getHeight() == 32) {
                // Old 64x32 skin: same layout as the game makes of it.
                return new SkinInfo(face, toModernLayout(raw));
            }
            return new SkinInfo(face, raw);
        } catch (IOException | IllegalArgumentException e) {
            if (LOGGED.add(location)) {
                AnimatedPlayer.LOGGER.warn("Cannot read skin {} from {}", location, file, e);
            }
            return null;
        }
    }

    /** A 64x32 skin in the 64x64 layout, as HttpTexture#processLegacySkin makes it (left limbs mirrored). */
    private static BufferedImage toModernLayout(BufferedImage legacy) {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        image.getGraphics().drawImage(legacy, 0, 0, null);
        copyRect(image, 4, 16, 16, 32, 4, 4, true, false);
        copyRect(image, 8, 16, 16, 32, 4, 4, true, false);
        copyRect(image, 0, 20, 24, 32, 4, 12, true, false);
        copyRect(image, 4, 20, 16, 32, 4, 12, true, false);
        copyRect(image, 8, 20, 8, 32, 4, 12, true, false);
        copyRect(image, 12, 20, 16, 32, 4, 12, true, false);
        copyRect(image, 44, 16, -8, 32, 4, 4, true, false);
        copyRect(image, 48, 16, -8, 32, 4, 4, true, false);
        copyRect(image, 40, 20, 0, 32, 4, 12, true, false);
        copyRect(image, 44, 20, -8, 32, 4, 12, true, false);
        copyRect(image, 48, 20, -16, 32, 4, 12, true, false);
        copyRect(image, 52, 20, -8, 32, 4, 12, true, false);
        return image;
    }

    /** NativeImage#copyRect of later versions: (x, y, w, h) copied to (x + dx, y + dy), mirrored as asked. */
    private static void copyRect(BufferedImage image, int x, int y, int dx, int dy, int w, int h, boolean mirrorX, boolean mirrorY) {
        for (int i = 0; i < h; i++) {
            for (int k = 0; k < w; k++) {
                int sx = mirrorX ? w - 1 - k : k;
                int sy = mirrorY ? h - 1 - i : i;
                image.setRGB(x + dx + k, y + dy + i, image.getRGB(x + sx, y + sy));
            }
        }
    }

    /** Default skins (Steve, Alex...) and resource pack skins are plain resources. */
    private static SkinInfo readResource(ResourceLocation location) {
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location);
             InputStream stream = resource.getInputStream()) {
            BufferedImage image = TextureUtil.readBufferedImage(stream);
            return new SkinInfo(FaceFeatures.read(image), image);
        } catch (IOException e) {
            // Missing (a resource pack removed it) or unreadable.
            return null;
        }
    }

    /** A skin made in memory (dynamic texture): its info, given with the image. */
    public static void register(ResourceLocation location, BufferedImage image) {
        CACHE.put(location, new SkinInfo(FaceFeatures.read(image), image));
    }

    public static void clearCache() {
        CACHE.clear();
    }


    /**
     * The mod's face convention. Only pixels actually painted count: the game makes the whole head area of
     * downloaded skins opaque, which turned erased (transparent but coloured) pixels into "eyes" before.
     * Must be read on the image as downloaded, before that processing.
     */
    public static final class FaceFeatures {
        private final boolean eyes1;
        private final boolean eyes2;
        private final boolean eyes3;
        private final boolean eyebrows;
        private final boolean mouth;
        private final long[] painted;

        public FaceFeatures(boolean eyes1, boolean eyes2, boolean eyes3, boolean eyebrows, boolean mouth, long[] painted) {
            this.eyes1 = eyes1;
            this.eyes2 = eyes2;
            this.eyes3 = eyes3;
            this.eyebrows = eyebrows;
            this.mouth = mouth;
            this.painted = painted;
        }

        public boolean eyes1() {
            return this.eyes1;
        }

        public boolean eyes2() {
            return this.eyes2;
        }

        public boolean eyes3() {
            return this.eyes3;
        }

        public boolean eyebrows() {
            return this.eyebrows;
        }

        public boolean mouth() {
            return this.mouth;
        }

        public long[] painted() {
            return this.painted;
        }

        public static final FaceFeatures NONE = new FaceFeatures(false, false, false, false, false, new long[64]);

        public static FaceFeatures read(BufferedImage img) {
            if (img.getWidth() < 64 || img.getHeight() < 32) {
                return NONE;
            }
            long[] painted = new long[64];
            for (int y = 0; y < Math.min(64, img.getHeight()); y++) {
                for (int x = 0; x < 64; x++) {
                    if ((img.getRGB(x, y) >>> 24) != 0) {
                        painted[y] |= 1L << x;
                    }
                }
            }
            return new FaceFeatures(eyes(img, 0), eyes(img, 1), eyes(img, 2), eyebrows(img), mouth(img), painted);
        }

        /** As 1.7.10, which saw the pixels made opaque: no transparent, black or white pixel. */
        private static boolean isSuitableColor(int abgr) {
            if ((abgr >>> 24) == 0) {
                return false;
            }
            int rgb = abgr & 0xFFFFFF;
            return rgb != 0 && rgb != 0xFFFFFF;
        }

        private static boolean eyes(BufferedImage img, int row) {
            for (int x = 0; x < 5; x++) {
                if (isSuitableColor(img.getRGB(x + 27, row))) {
                    return true;
                }
            }
            return false;
        }

        private static boolean eyebrows(BufferedImage img) {
            for (int x = 0; x < 3; x++) {
                if (isSuitableColor(img.getRGB(x + 24, 0))) {
                    return true;
                }
            }
            return false;
        }

        private static boolean mouth(BufferedImage img) {
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 2; x++) {
                    if (isSuitableColor(img.getRGB(x + 24, y + 1))) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
