package dev.hangel.animatedplayer.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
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
    private static final Map<Identifier, SkinInfo> CACHE = new HashMap<>();

    public final boolean eyes1;
    public final boolean eyes2;
    public final boolean eyes3;
    public final boolean eyebrows;
    public final boolean mouth;
    private final long[] opaqueRows = new long[64];
    /** Pixels the skin's author painted: non-transparent in the image as authored (64 rows; 32 for old skins). */
    private final long[] paintedRows;

    private SkinInfo(FaceFeatures face, NativeImage image) {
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
                if ((image.getPixel(x, y) >>> 24) != 0) {
                    row |= 1L << x;
                }
            }
            this.opaqueRows[y] = row;
        }
    }

    public static SkinInfo of(FaceFeatures face, NativeImage finalImage) {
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

    /** Downloaded skins, read by MixinSkinTextureDownloader (download thread). */
    private static final Map<Identifier, SkinInfo> DOWNLOADED = new java.util.concurrent.ConcurrentHashMap<>();

    public static void register(Identifier location, SkinInfo info) {
        DOWNLOADED.put(location, info);
        CACHE.remove(location);
    }

    /**
     * Skin-sized images uploaded as textures, by texture id (see MixinTextureResources): skins made in memory,
     * whose pixels cannot be read back from the texture any more.
     */
    private static final Map<Identifier, SkinInfo> UPLOADED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Called for every image uploaded as a texture, labelled with its texture id (render thread). */
    public static void onImageUploaded(java.util.function.Supplier<String> label, NativeImage image) {
        if (image.getWidth() != 64 || image.getHeight() != 64 && image.getHeight() != 32) {
            return;
        }
        Identifier location = Identifier.tryParse(label.get());
        if (location == null || DOWNLOADED.containsKey(location)) {
            return;
        }
        UPLOADED.put(location, new SkinInfo(FaceFeatures.read(image), image));
        CACHE.remove(location);
    }

    /** Info for a skin texture, or null while it is not loaded yet. */
    public static SkinInfo get(Identifier location) {
        SkinInfo cached = CACHE.get(location);
        if (cached != null) {
            return cached;
        }
        SkinInfo info = DOWNLOADED.get(location);
        if (info == null) {
            // A skin made in memory (another mod's, or one that was not downloaded through the game).
            info = UPLOADED.get(location);
        }
        if (info == null) {
            // Resource skins (default skins, the mod's copies of them), loaded or not yet drawn.
            info = readResource(location);
        }
        if (info != null) {
            CACHE.put(location, info);
        }
        return info;
    }

    /** Default skins (Steve, Alex...) and resource pack skins are plain resources. */
    private static SkinInfo readResource(Identifier location) {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream stream = resource.get().open(); NativeImage image = NativeImage.read(stream)) {
            return new SkinInfo(FaceFeatures.read(image), image);
        } catch (IOException e) {
            AnimatedPlayer.LOGGER.warn("Cannot read skin {}", location, e);
            return null;
        }
    }

    public static void clearCache() {
        CACHE.clear();
    }


    /**
     * The mod's face convention. Only pixels actually painted count: the game makes the whole head area of
     * downloaded skins opaque, which turned erased (transparent but coloured) pixels into "eyes" before.
     * Must be read on the image as downloaded, before that processing.
     */
    public record FaceFeatures(boolean eyes1, boolean eyes2, boolean eyes3, boolean eyebrows, boolean mouth, long[] painted) {
        public static final FaceFeatures NONE = new FaceFeatures(false, false, false, false, false, new long[64]);

        public static FaceFeatures read(NativeImage img) {
            if (img.getWidth() < 64 || img.getHeight() < 32) {
                return NONE;
            }
            long[] painted = new long[64];
            for (int y = 0; y < Math.min(64, img.getHeight()); y++) {
                for (int x = 0; x < 64; x++) {
                    if ((img.getPixel(x, y) >>> 24) != 0) {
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

        private static boolean eyes(NativeImage img, int row) {
            for (int x = 0; x < 5; x++) {
                if (isSuitableColor(img.getPixel(x + 27, row))) {
                    return true;
                }
            }
            return false;
        }

        private static boolean eyebrows(NativeImage img) {
            for (int x = 0; x < 3; x++) {
                if (isSuitableColor(img.getPixel(x + 24, 0))) {
                    return true;
                }
            }
            return false;
        }

        private static boolean mouth(NativeImage img) {
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 2; x++) {
                    if (isSuitableColor(img.getPixel(x + 24, y + 1))) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
