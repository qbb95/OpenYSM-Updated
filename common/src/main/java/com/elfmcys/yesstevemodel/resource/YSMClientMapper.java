package com.elfmcys.yesstevemodel.resource;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.audio.AudioCodec;
import com.elfmcys.yesstevemodel.audio.AudioTrackData;
import com.elfmcys.yesstevemodel.client.ClientModelInfo;
import rip.ysm.compat.oculus.ShadersTextureType;
import com.elfmcys.yesstevemodel.client.gui.custom.AbstractConfig;
import com.elfmcys.yesstevemodel.client.gui.custom.ExtraAnimationButtons;
import com.elfmcys.yesstevemodel.client.gui.custom.configs.CheckboxConfig;
import com.elfmcys.yesstevemodel.client.gui.custom.configs.RadioConfig;
import com.elfmcys.yesstevemodel.client.gui.custom.configs.RangeConfig;
import com.elfmcys.yesstevemodel.client.model.MainModelData;
import com.elfmcys.yesstevemodel.client.texture.OuterFileTexture;
import com.elfmcys.yesstevemodel.geckolib3.core.builder.Animation;
import com.elfmcys.yesstevemodel.geckolib3.core.builder.AnimationController;
import com.elfmcys.yesstevemodel.geckolib3.core.builder.AnimationState;
import com.elfmcys.yesstevemodel.geckolib3.core.builder.ILoopType;
import com.elfmcys.yesstevemodel.geckolib3.core.event.ParticleEventKeyFrame;
import com.elfmcys.yesstevemodel.geckolib3.core.keyframe.BoneAnimation;
import com.elfmcys.yesstevemodel.geckolib3.core.keyframe.bone.BoneKeyFrame;
import com.elfmcys.yesstevemodel.geckolib3.core.keyframe.bone.BoneKeyFrameProcessor;
import com.elfmcys.yesstevemodel.geckolib3.core.keyframe.bone.EasingType;
import com.elfmcys.yesstevemodel.geckolib3.core.keyframe.bone.RawBoneKeyFrame;
import com.elfmcys.yesstevemodel.geckolib3.core.keyframe.event.EventKeyFrame;
import com.elfmcys.yesstevemodel.geckolib3.core.molang.value.FloatValue;
import com.elfmcys.yesstevemodel.geckolib3.core.molang.value.IValue;
import com.elfmcys.yesstevemodel.geckolib3.file.*;
import com.elfmcys.yesstevemodel.geckolib3.resource.GeckoLibCache;
import com.elfmcys.yesstevemodel.geckolib3.util.IInterpolable;
import com.elfmcys.yesstevemodel.geckolib3.util.LinearKeyframeInterpolator;
import com.elfmcys.yesstevemodel.geckolib3.util.TicksInterpolator;
import com.elfmcys.yesstevemodel.model.format.ServerModelInfo;
import com.elfmcys.yesstevemodel.resource.models.*;
import com.elfmcys.yesstevemodel.geckolib3.geo.render.built.GeoBone;
import com.elfmcys.yesstevemodel.geckolib3.geo.render.built.GeoModel;
import com.elfmcys.yesstevemodel.resource.pojo.RawYsmModel;
import com.elfmcys.yesstevemodel.util.data.OrderedStringMap;
import com.elfmcys.yesstevemodel.util.data.StringMapPair;
import com.elfmcys.yesstevemodel.util.data.StringPair;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import org.apache.commons.lang3.tuple.Pair;
import org.gagravarr.ogg.OggFile;
import org.gagravarr.ogg.OggPacketReader;
import org.gagravarr.opus.OpusFile;
import org.gagravarr.vorbis.VorbisFile;
import org.joml.Vector3f;
import rip.ysm.imagestream.avif.AvifDecoder;
import rip.ysm.imagestream.webp.WebpDecoder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.io.IOException;
import java.util.zip.CRC32;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.IntStream;

public class YSMClientMapper {

    private interface FaceScan {
        int scan(RawYsmModel.RawFace face);
        boolean[] getResults();
    }

    public static class TranslucencyScanner implements FaceScan {
        private final BufferedImage[] images;
        private final boolean[] results;
        private final byte[][] alphaCache;
//        private int remaining;

        public static final int STATE_INVISIBLE = 0;
        public static final int STATE_OPAQUE = 1;
        public static final int STATE_TRANSLUCENT = 2;

        public TranslucencyScanner(BufferedImage[] images, int expectedCount) {
            this(images, expectedCount, new byte[images.length][]);
        }

        private TranslucencyScanner(BufferedImage[] images, int expectedCount, byte[][] alphaCache) {
            this.images = images;
            this.results = new boolean[Math.max(expectedCount, images.length)];
            this.alphaCache = alphaCache;
//            this.remaining = images.length;
//
//            for (BufferedImage image : images) {
//                if (image == null) {
//                    remaining--;
//                }
//            }
        }

//        public boolean isFinished() {
//            return remaining <= 0;
//        }

        public boolean[] getResults() {
            return results;
        }

        // 逐像素 getRGB(x,y) 每次都要走颜色模型转换，是解析期的主要 CPU 开销之一。
        // 这里按行批量取色（复用一行 int 缓冲，避免整图 int[] 造成大块瞬时分配），
        // 抽出 alpha 存成字节平面，扫描时退化成连续数组读取。
        private byte[] alphaOf(int index) {
            byte[] alpha = alphaCache[index];
            if (alpha != null) return alpha;
            BufferedImage img = images[index];
            int width = img.getWidth();
            int height = img.getHeight();
            alpha = new byte[width * height];
            int[] row = new int[width];
            var alphaRaster = img.getAlphaRaster();
            if (alphaRaster != null && alphaRaster.getSampleModel().getSampleSize(0) == 8
                    && img.getColorModel().getComponentSize(img.getColorModel().getNumColorComponents()) == 8) {
                for (int y = 0; y < height; y++) {
                    alphaRaster.getSamples(0, y, width, 1, 0, row);
                    int rowOffset = y * width;
                    for (int x = 0; x < width; x++) {
                        alpha[rowOffset + x] = (byte) row[x];
                    }
                }
            } else {
                for (int y = 0; y < height; y++) {
                    img.getRGB(0, y, width, 1, row, 0, width);
                    int rowOffset = y * width;
                    for (int x = 0; x < width; x++) {
                        alpha[rowOffset + x] = (byte) (row[x] >>> 24);
                    }
                }
            }
            alphaCache[index] = alpha;
            return alpha;
        }

        public int scan(RawYsmModel.RawFace face) {
            float minU = face.u[0], maxU = face.u[0];
            float minV = face.v[0], maxV = face.v[0];
            for (int i = 1; i < 4; i++) {
                minU = Math.min(minU, face.u[i]);
                maxU = Math.max(maxU, face.u[i]);
                minV = Math.min(minV, face.v[i]);
                maxV = Math.max(maxV, face.v[i]);
            }

            boolean hasValidImage = false;
            boolean faceHasVisiblePixel = false;
            boolean faceHasTransparentPixel = false;

            for (int i = 0; i < images.length; i++) {
                if (images[i] == null) continue;
                hasValidImage = true;

                BufferedImage img = images[i];
                if (!img.getColorModel().hasAlpha()) {
                    faceHasVisiblePixel = true;
                    continue;
                }
                int imgW = img.getWidth();
                int imgH = img.getHeight();
                byte[] alphaMap = alphaOf(i);

                int startX = (int) Math.floor(minU * imgW + 0.01f);
                int endX = (int) Math.floor(maxU * imgW - 0.01f);
                if (endX < startX) endX = startX;

                int startY = (int) Math.floor(minV * imgH + 0.01f);
                int endY = (int) Math.floor(maxV * imgH - 0.01f);
                if (endY < startY) endY = startY;

                startX = Math.max(0, Math.min(startX, imgW - 1));
                endX = Math.max(0, Math.min(endX, imgW - 1));
                startY = Math.max(0, Math.min(startY, imgH - 1));
                endY = Math.max(0, Math.min(endY, imgH - 1));

                boolean imageHasVisiblePixel = false;
                boolean imageHasTransparentPixel = false;
                boolean imageHasColoredTranslucentPixel = false;

                for (int y = startY; y <= endY; y++) {
                    int rowOffset = y * imgW;
                    for (int x = startX; x <= endX; x++) {
                        int alpha = alphaMap[rowOffset + x] & 0xFF;

                        if (alpha > 0) {
                            imageHasVisiblePixel = true;

                            if (alpha < 255) {
                                imageHasColoredTranslucentPixel = true;
                            }
                        }

                        if (alpha < 255) {
                            imageHasTransparentPixel = true;
                        }

                        if (imageHasVisiblePixel && imageHasTransparentPixel && (imageHasColoredTranslucentPixel || results[i])) {
                            break;
                        }
                    }

                    if (imageHasVisiblePixel && imageHasTransparentPixel && (imageHasColoredTranslucentPixel || results[i])) {
                        break;
                    }
                }

                if (imageHasVisiblePixel) {
                    faceHasVisiblePixel = true;

                    if (imageHasTransparentPixel) {
                        faceHasTransparentPixel = true;
                    }

                    if (imageHasColoredTranslucentPixel) {
                        results[i] = true;
                    }
                }
            }

            if (!hasValidImage) return STATE_OPAQUE;
            if (!faceHasVisiblePixel) return STATE_INVISIBLE;
            if (faceHasTransparentPixel) return STATE_TRANSLUCENT;
            return STATE_OPAQUE;
        }
    }

    private static int faceCount(RawYsmModel.RawGeometry geometry) {
        int count = 0;
        if (geometry != null) {
            for (RawYsmModel.RawBone bone : geometry.bones) {
                for (RawYsmModel.RawCube cube : bone.cubes) count += cube.faces.size();
            }
        }
        return count;
    }

    private static final class StoredFaceScan implements FaceScan {
        private final FaceScan recorder;
        private final byte[] states;
        private final boolean[] results;
        private int offset;

        StoredFaceScan(RawYsmModel.RawGeometry geometry, FaceScan recorder, int textureCount) {
            this(recorder, new byte[faceCount(geometry)], new boolean[textureCount]);
        }

        StoredFaceScan(FaceScan recorder, byte[] states, boolean[] results) {
            this.recorder = recorder;
            this.states = states;
            this.results = results;
        }

        public int scan(RawYsmModel.RawFace face) {
            if (recorder != null) states[offset] = (byte) recorder.scan(face);
            return states[offset++];
        }

        public boolean[] getResults() {
            return recorder == null ? results : recorder.getResults();
        }
    }

    private record AlphaCache(StoredFaceScan main, StoredFaceScan arm) {
        static AlphaCache read(Path path, RawYsmModel.RawGeometry main, RawYsmModel.RawGeometry arm, int textureCount) {
            if (path == null || !Files.isRegularFile(path)) return null;
            int mainCount = faceCount(main);
            int armCount = faceCount(arm);
            long length = (long) mainCount + armCount + 2L * textureCount + Integer.BYTES;
            try {
                if (Files.size(path) != length) return null;
                byte[] bytes = Files.readAllBytes(path);
                if (bytes.length != length) return null;
                int payloadLength = bytes.length - Integer.BYTES;
                CRC32 crc = new CRC32();
                crc.update(bytes, 0, payloadLength);
                if ((int) crc.getValue() != ByteBuffer.wrap(bytes, payloadLength, Integer.BYTES).getInt()) return null;
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                return new AlphaCache(readScan(buffer, mainCount, textureCount), readScan(buffer, armCount, textureCount));
            } catch (IOException | IllegalArgumentException e) {
                return null;
            }
        }

        private static StoredFaceScan readScan(ByteBuffer buffer, int faces, int textures) {
            byte[] states = new byte[faces];
            buffer.get(states);
            for (byte state : states) {
                if (state < 0 || state > TranslucencyScanner.STATE_TRANSLUCENT) throw new IllegalArgumentException();
            }
            boolean[] results = new boolean[textures];
            for (int i = 0; i < textures; i++) results[i] = buffer.get() != 0;
            return new StoredFaceScan(null, states, results);
        }

        static void write(Path path, StoredFaceScan main, StoredFaceScan arm) {
            int length = main.states.length + arm.states.length + main.getResults().length + arm.getResults().length;
            ByteBuffer buffer = ByteBuffer.allocate(length + Integer.BYTES);
            for (StoredFaceScan scan : new StoredFaceScan[]{main, arm}) {
                buffer.put(scan.states);
                for (boolean result : scan.getResults()) buffer.put((byte) (result ? 1 : 0));
            }
            CRC32 crc = new CRC32();
            crc.update(buffer.array(), 0, length);
            buffer.putInt((int) crc.getValue());
            Path temp = null;
            try {
                temp = Files.createTempFile(path.getParent(), "alpha-", ".tmp");
                Files.write(temp, buffer.array());
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ignored) {
                // Alpha data is optional and will be recomputed on a cache miss.
            } finally {
                if (temp != null) {
                    try {
                        Files.deleteIfExists(temp);
                    } catch (IOException ignored) { }
                }
            }
        }
    }

    private static BufferedImage decodeToImage(byte[] data, int imageFormat, int width, int height) {
        if (data == null || data.length == 0) {
            return null;
        }

        if (imageFormat == 0) {
            imageFormat = YSMFolderDeserializer.detectFormat(data);
            if (imageFormat == 0) {
                imageFormat = 1;
            }
        }

        try {
            if (imageFormat == -1) {
                if (width > 0 && height > 0 && data.length >= width * height * 4) {
                    BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                    int[] pixels = new int[width * height];
                    for (int i = 0; i < pixels.length; i++) {
                        int r = data[i * 4] & 0xFF;
                        int g = data[i * 4 + 1] & 0xFF;
                        int b = data[i * 4 + 2] & 0xFF;
                        int a = data[i * 4 + 3] & 0xFF;
                        pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
                    }
                    img.setRGB(0, 0, width, height, pixels, 0, width);
                    return img;
                } else throw new RuntimeException("Invalid RGBA texture");
            } else {
                switch (imageFormat) {
                    case 1:
                    case 2:
                    case 3:
                        return ImageIO.read(new ByteArrayInputStream(data));
                    case 4: return new WebpDecoder().read(data);
                    case 5: return new AvifDecoder().read(data);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private static byte[] encodeToPng(BufferedImage img, byte[] fallbackData) {
        if (img != null) {
            try {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(img, "png", baos);
                return baos.toByteArray();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return fallbackData;
    }

    public static byte[] toPng(byte[] data, int imageFormat, int width, int height) {
        if (imageFormat == 2) {
            return data;
        }
        BufferedImage img = decodeToImage(data, imageFormat, width, height);
        return encodeToPng(img, data);
    }

    public static ClientModelInfo buildParsedBundle(RawYsmModel raw, String modelId) {
        return buildParsedBundle(raw, modelId, null);
    }

    public static ClientModelInfo buildParsedBundle(RawYsmModel raw, String modelId, Path alphaCache) {
        Map<String, OuterFileTexture> mainTextures = new LinkedHashMap<>();
        int textureCount = Math.max(1, raw.mainEntity.textures.size());

        AlphaCache cached = AlphaCache.read(alphaCache, raw.mainEntity.mainModel, raw.mainEntity.armModel, textureCount);
        List<BufferedImage> imagesList = new ArrayList<>();

        for (RawYsmModel.RawTexture rt : raw.mainEntity.textures.values()) {
            BufferedImage img = cached == null || rt.imageFormat != 2
                    ? decodeToImage(rt.data, rt.imageFormat, rt.width, rt.height) : null;
            imagesList.add(img);

            byte[] processedData = (rt.imageFormat == 2) ? rt.data : encodeToPng(img, rt.data);
            OuterFileTexture tex = new OuterFileTexture(processedData);

            Map<ShadersTextureType, OuterFileTexture> suffixTextures = new LinkedHashMap<>();
            for (RawYsmModel.RawTexture.SubTexture sub : rt.subTextures) {
                if (sub.data == null) continue;
                byte[] processedSubData = toPng(sub.data, sub.imageFormat, sub.width, sub.height);
                if (sub.specularType == 1) {
                    suffixTextures.put(ShadersTextureType.NORMAL, new OuterFileTexture(processedSubData));
                } else if (sub.specularType == 2) {
                    suffixTextures.put(ShadersTextureType.SPECULAR, new OuterFileTexture(processedSubData));
                }
            }
            tex.setSuffixTextures(suffixTextures);
            mainTextures.put(rt.name, tex);
        }
        Map<String, OuterFileTexture> avatarTextures = new LinkedHashMap<>();
        for (RawYsmModel.RawMetadata.Author author : raw.metadata.authors) {
            if (author.avatarImage == null) continue;
            byte[] processedAvatarData = toPng(author.avatarImage.data, author.avatarImage.format, author.avatarImage.width, author.avatarImage.height);
            OuterFileTexture tex = new OuterFileTexture(processedAvatarData);
            avatarTextures.put(author.avatarImage.name, tex);
        }
        OrderedStringMap<String, OuterFileTexture> textureMap = buildTextureMap(mainTextures);

        GeometryDescription context = buildContext(raw.mainEntity.mainModel);

        FaceScan mainScan;
        FaceScan armScan;
        if (cached != null) {
            mainScan = cached.main;
            armScan = cached.arm;
        } else {
            BufferedImage[] imagesArray = imagesList.toArray(new BufferedImage[0]);
            byte[][] alphaPlanes = new byte[imagesArray.length][];
            mainScan = new TranslucencyScanner(imagesArray, textureCount, alphaPlanes);
            armScan = new TranslucencyScanner(imagesArray, textureCount, alphaPlanes);
            if (alphaCache != null) {
                mainScan = new StoredFaceScan(raw.mainEntity.mainModel, mainScan, textureCount);
                armScan = new StoredFaceScan(raw.mainEntity.armModel, armScan, textureCount);
            }
        }
        GeoModel mainMesh = buildMesh(raw.mainEntity.mainModel, context, textureCount, mainScan, raw.properties.allCutout);
        GeoModel armMesh = raw.mainEntity.armModel != null
                ? buildMesh(raw.mainEntity.armModel, context, textureCount, armScan, raw.properties.allCutout) : mainMesh;
        if (cached == null && alphaCache != null) {
            AlphaCache.write(alphaCache, (StoredFaceScan) mainScan, (StoredFaceScan) armScan);
        }

        GeoModel[] meshes = new GeoModel[]{mainMesh, armMesh};

        Map<String, AnimationFile> animations = new LinkedHashMap<>();
        for (Map.Entry<String, RawYsmModel.RawAnimationFile> entry : raw.mainEntity.animationFiles.entrySet()) {
            animations.put(entry.getKey(), new AnimationFile(buildAnimations(entry.getValue(), raw.properties.mergeMultilineExpr)));
        }

        List<AnimationControllerFile> controllersList = new ArrayList<>();
        if (raw.mainEntity.animationControllerFiles != null) {
            for (RawYsmModel.RawAnimationControllerFile file : raw.mainEntity.animationControllerFiles) {
                Map<String, AnimationController> controllerMap = buildControllers(file.controllers, raw.properties.mergeMultilineExpr);
                if (!controllerMap.isEmpty()) {
                    controllersList.add(new AnimationControllerFile(controllerMap));
                }
            }
        }

        MainModelData mainModelData = new MainModelData(meshes, animations, controllersList.toArray(new AnimationControllerFile[0]), textureMap);

        ServerModelInfo modelInfo = buildModelInfo(raw);
        ModelExtraResourcesFile extraResources = buildExtraResources(raw);
        ProjectileModelFiles[] extraItemModels = buildExtraItemModels(raw, context, raw.properties.mergeMultilineExpr);
        VehicleModelFiles[] extraEntityModels = buildExtraEntityModels(raw, context, raw.properties.mergeMultilineExpr);
        Map<String, OuterFileTexture> extraTextures = buildExtraTextures(raw);

        return new ClientModelInfo(mainModelData, extraItemModels, extraEntityModels, extraResources, modelInfo, avatarTextures, extraTextures);
    }

    private static GeoModel buildMesh(RawYsmModel.RawGeometry rawGeo, GeometryDescription context, int textureCount, FaceScan scanner, boolean allCutout) {
        if (rawGeo == null || rawGeo.bones.isEmpty()) {
            boolean[] fallbackArray = scanner != null ? scanner.getResults() : new boolean[Math.max(1, textureCount)];
            return buildMesh(new GeoBone[0], new HashMap<>(), context, fallbackArray);
        }

        List<GeoBone> geoBones = new ArrayList<>();
        List<GeoModel.BakedBone> bakedBones = new ArrayList<>();
        Map<String, String> parentMap = new HashMap<>();

        for (RawYsmModel.RawBone rb : rawGeo.bones) {
            parentMap.put(rb.name, rb.parentName);
            geoBones.add(new GeoBone(rb.name, false, false, false, rb.pivot[0], rb.pivot[1], rb.pivot[2], rb.rotation[0], rb.rotation[1], rb.rotation[2]));

            GeoModel.BakedBone bb = new GeoModel.BakedBone();
            bb.name = rb.name;
            if (rb.name.startsWith("ysmGlow")) bb.glow = true;
            bb.pivotX = rb.pivot[0];
            bb.pivotY = rb.pivot[1];
            bb.pivotZ = rb.pivot[2];
            bb.rotX = rb.rotation[0];
            bb.rotY = rb.rotation[1];
            bb.rotZ = rb.rotation[2];
            bb.parentIdx = -1;

            // TODO: 优化算法

            boolean forceCull = allCutout;

            for (RawYsmModel.RawCube rc : rb.cubes) {
                GeoModel.BakedCube bc = new GeoModel.BakedCube();

                int validFaceCount = 0;
                boolean hasTranslucentFace = false;

                for (RawYsmModel.RawFace rf : rc.faces) {
                    int faceState = scanner != null ? scanner.scan(rf) : TranslucencyScanner.STATE_OPAQUE;

                    if (faceState == TranslucencyScanner.STATE_INVISIBLE) {
                        continue;
                    }

                    if (faceState == TranslucencyScanner.STATE_TRANSLUCENT) {
                        hasTranslucentFace = true;
                    }

                    if (!forceCull && isNegativeSizedFace(rf)) {
                        forceCull = true;
                    }

                    bc.quads.add(new GeoModel.BakedQuad(rf.positions, rf.u, rf.v, rf.normal));
                    validFaceCount++;
                }

                bc.cullable = forceCull || (!hasTranslucentFace && (validFaceCount >= 5
                        || (validFaceCount > 1 && isZeroThickness(bc))));

                if (!bc.quads.isEmpty()) {
                    bb.cubes.add(bc);
                }
            }
            bakedBones.add(bb);
        }

        // 回填父级索引
        for (GeoModel.BakedBone b : bakedBones) {
            String parentName = parentMap.get(b.name);
            if (parentName != null && !parentName.isEmpty()) {
                for (int i = 0; i < bakedBones.size(); i++) {
                    if (bakedBones.get(i).name.equals(parentName)) {
                        b.parentIdx = i;
                        break;
                    }
                }
            }
            if (b.name.equals("LeftArm")) b.partMask = 1;
            else if (b.name.equals("RightArm")) b.partMask = 2;
            else if (b.name.equals("Background")) b.partMask = 3;
            else if (b.parentIdx != -1) b.partMask = bakedBones.get(b.parentIdx).partMask;
            else b.partMask = 0;
        }

        boolean[] translucencyArray = scanner != null ? scanner.getResults() : new boolean[Math.max(1, textureCount)];
        GeoModel mesh = buildMesh(geoBones.toArray(new GeoBone[0]), parentMap, context, translucencyArray);

        mesh.bakedBones = bakedBones;
        return mesh;
    }

    private static boolean isZeroThickness(GeoModel.BakedCube cube) {
        GeoModel.BakedQuad base = cube.quads.get(0);
        for (GeoModel.BakedQuad quad : cube.quads) {
            for (int vertex = 0; vertex < 4; vertex++) {
                float dx = quad.x(vertex) - base.x(0);
                float dy = quad.y(vertex) - base.y(0);
                float dz = quad.z(vertex) - base.z(0);
                float distance = dx * base.normalX() + dy * base.normalY() + dz * base.normalZ();
                if (Math.abs(distance) > 1e-3f) return false;
            }
        }
        return true;
    }

    private static Map<String, Animation> buildAnimations(RawYsmModel.RawAnimationFile animFile, boolean mergeMultilineExpr) {
        Map<String, Animation> result = new LinkedHashMap<>();
        for (RawYsmModel.RawAnimation ra : animFile.animations.values()) {
            ILoopType loopMode = ILoopType.EDefaultLoopTypes.PLAY_ONCE;
            if (ra.loopMode == 1) loopMode = ILoopType.EDefaultLoopTypes.LOOP;
            else if (ra.loopMode == 3) loopMode = ILoopType.EDefaultLoopTypes.HOLD_ON_LAST_FRAME;

            List<BoneAnimation> boneAnims = ra.deferredBoneTracks == null
                    ? buildBoneAnimations(ra.boneAnimations)
                    : new DeferredBoneAnimations(ra.deferredBoneTracks, ra.deferredBoneCount);

            List<EventKeyFrame<String>> soundEffects = new ArrayList<>();
            for (RawYsmModel.RawSoundEffect rse : ra.soundEffects) {
                soundEffects.add(new EventKeyFrame<>(rse.timestamp * 20.0f, rse.effectName));
            }

            List<EventKeyFrame<IValue[]>> timelineEvents = new ArrayList<>();
            for (RawYsmModel.RawTimelineEvent rte : ra.timelineEvents) {
                List<IValue> values = parse(rte.events, mergeMultilineExpr);
                timelineEvents.add(new EventKeyFrame<>(rte.timestamp * 20.0f, values.toArray(new IValue[0])));
            }

            IValue blendWeight;
            if (ra.blendWeight instanceof Float)
                blendWeight = new FloatValue((Float) ra.blendWeight);
            else if (ra.blendWeight instanceof String)
                try {
                    blendWeight = parse((String) ra.blendWeight);
                } catch (Exception e) {
                    blendWeight = null;
                }
            else blendWeight = null;

            Animation anim = new Animation(ra.name, ra.length * 20.0f, loopMode, blendWeight, null, null, null, boneAnims, soundEffects.toArray(new EventKeyFrame[0]), new ParticleEventKeyFrame[0], timelineEvents.toArray(new EventKeyFrame[0]));
            result.put(ra.name, anim);
        }
        return result;
    }

    private static List<BoneAnimation> buildBoneAnimations(List<RawYsmModel.RawBoneAnimation> tracks) {
        List<BoneAnimation> animations = new ArrayList<>(tracks.size());
        for (RawYsmModel.RawBoneAnimation track : tracks) {
            animations.add(new BoneAnimation(track.boneName, parseKeyframes(track.rotation, true),
                    parseKeyframes(track.position, false), parseKeyframes(track.scale, false)));
        }
        return animations;
    }

    private static final class DeferredBoneAnimations extends AbstractList<BoneAnimation> {
        private final int count;
        private byte[] encodedTracks;
        private volatile List<BoneAnimation> loaded;

        private DeferredBoneAnimations(byte[] encodedTracks, int count) {
            this.encodedTracks = encodedTracks;
            this.count = count;
        }

        @Override
        public int size() {
            return count;
        }

        @Override
        public BoneAnimation get(int index) {
            Objects.checkIndex(index, count);
            List<BoneAnimation> animations = loaded;
            if (animations == null) animations = load();
            return animations.get(index);
        }

        private synchronized List<BoneAnimation> load() {
            if (loaded == null) {
                loaded = buildBoneAnimations(YSMBinaryDeserializer.readDeferredBoneTracks(encodedTracks, count));
                encodedTracks = null;
            }
            return loaded;
        }
    }

    private static List<BoneKeyFrame> parseKeyframes(List<RawYsmModel.RawKeyframe> frames, boolean isRotation) {
        List<RawBoneKeyFrame> builders = new ArrayList<>(frames.size());
        for (RawYsmModel.RawKeyframe rk : frames) {
            RawBoneKeyFrame builder = new RawBoneKeyFrame();
            builder.startTick = rk.timestamp * 20.0f;
            builder.easingType = rk.interpolationMode == 2 ? EasingType.CATMULLROM : EasingType.LINEAR;
            builder.contiguous = !rk.hasPreData;

            if (rk.hasPreData) {
                assignToBuilder(builder, rk.preData, true);
                assignToBuilder(builder, rk.postData, false);
            } else {
                assignToBuilder(builder, rk.postData, true);
            }
            builders.add(builder);
        }
        return BoneKeyFrameProcessor.process(builders, isRotation);
    }

    private static void assignToBuilder(RawBoneKeyFrame builder, Object[] data, boolean isPre) {
        for (int axis = 0; axis < 3; axis++) {
            double dVal = 0.0;
            IValue iVal = null;
            Object val = data[axis];
            if (val instanceof Float) dVal = (Float) val;
            else if (val instanceof String) {
                try {
                    iVal = parse((String) val);
                } catch (Exception ignore) {
                }
            }
            if (isPre) {
                if (axis == 0) {
                    builder.preX = dVal;
                    builder.preXValue = iVal;
                } else if (axis == 1) {
                    builder.preY = dVal;
                    builder.preYValue = iVal;
                } else if (axis == 2) {
                    builder.preZ = dVal;
                    builder.preZValue = iVal;
                }
            } else {
                if (axis == 0) {
                    builder.postX = dVal;
                    builder.postXValue = iVal;
                } else if (axis == 1) {
                    builder.postY = dVal;
                    builder.postYValue = iVal;
                } else if (axis == 2) {
                    builder.postZ = dVal;
                    builder.postZValue = iVal;
                }
            }
        }
    }

    private static Map<String, AnimationController> buildControllers(Map<String, RawYsmModel.RawAnimationController> rawControllers, boolean mergeMultilineExpr) {
        Map<String, AnimationController> result = new LinkedHashMap<>();
        for (RawYsmModel.RawAnimationController rac : rawControllers.values()) {
            List<AnimationState> states = new ArrayList<>();
            for (RawYsmModel.RawControllerState rs : rac.states) {
                List<Pair<String, IValue>> animations = new ArrayList<>();
                Set<String> seenAnimations = null;
                for (StringPair e : rs.animations) {
                    IValue blend = null;
                    if (!e.getSecond().isEmpty()) {
                        try {
                            blend = parse(e.getSecond());
                        } catch (Exception ignore) {
                        }
                    }
                    animations.add(Pair.of(e.getFirst(), blend));
                    if (seenAnimations == null) seenAnimations = new HashSet<>();
                    if (!seenAnimations.add(e.getFirst())) {
                        YesSteveModel.LOGGER.warn("[YSM] Controller '{}' state '{}' lists animation '{}' more than once; all entries are kept as separate slots",
                                rac.animationName, rs.name, e.getFirst());
                    }
                }

                List<Pair<String, IValue>> transitions = new ArrayList<>();
                for (StringPair e : rs.transitions) {
                    IValue condition = parse(e.getSecond());
                    transitions.add(Pair.of(e.getFirst(), condition));
                }

                List<IValue> onEntry = parse(rs.onEntry, mergeMultilineExpr);
                List<IValue> onExit = parse(rs.onExit, mergeMultilineExpr);

                IInterpolable blendTransition;
                if (!rs.blendTransitions.isEmpty()) {
                    float[] keys = new float[rs.blendTransitions.size()];
                    float[] values = new float[rs.blendTransitions.size()];
                    int i = 0;
                    for (Map.Entry<Float, Float> e : rs.blendTransitions.entrySet()) {
                        keys[i] = e.getKey();
                        values[i] = e.getValue();
                        i++;
                    }
                    blendTransition = new LinearKeyframeInterpolator(keys, values);
                } else {
                    blendTransition = new TicksInterpolator(rs.blendTransitionValue);
                }

                states.add(new AnimationState(rs.name, animations.toArray(new Pair[0]), transitions.toArray(new Pair[0]), rs.soundEffects.toArray(new String[0]), onEntry.toArray(new IValue[0]), onExit.toArray(new IValue[0]), blendTransition, rs.blendViaShortestPath));
            }
            result.put(rac.animationName,
                    new AnimationController(
                            rac.initialState.isEmpty() ? "default" : rac.initialState,
                            states.toArray(new AnimationState[0])
                    )
            );
        }
        return result;
    }

    public static ServerModelInfo buildModelInfo(RawYsmModel raw/*, String modelId*/) {
        RawYsmModel.RawMetadata rm = raw.metadata;
        List<AuthorInfo> authors = new ArrayList<>();
        for (RawYsmModel.RawMetadata.Author a : rm.authors) {
            authors.add(new AuthorInfo(a.name, a.role, new OrderedStringMap<>(new Object2ObjectArrayMap<>(a.contacts)), a.comment));
        }

        Metadata extraInfo = new Metadata(rm.name, rm.tips, new StringPair(rm.licenseType, rm.licenseDescription), authors.toArray(new AuthorInfo[0]), new OrderedStringMap<>(new Object2ObjectArrayMap<>(rm.links)));

        RawYsmModel.RawProperties rp = raw.properties;
        List<StringMapPair> classifyList = new ArrayList<>();
        for (RawYsmModel.ExtraAnimationClassify rCls : rp.extraAnimationClassifies) {
            classifyList.add(new StringMapPair(rCls.id, new OrderedStringMap<>(new Object2ObjectArrayMap<>(rCls.extras))));
        }

        List<ExtraAnimationButtons> buttonsList = new ArrayList<>();
        for (RawYsmModel.ExtraAnimationButton rBtn : rp.extraAnimationButtons) {
            List<AbstractConfig> metaList = new ArrayList<>();
            for (RawYsmModel.ConfigForm form : rBtn.forms) {
                if ("checkbox".equals(form.type)) {
                    metaList.add(new CheckboxConfig(form.title, form.description, form.defaultValue));
                } else if ("radio".equals(form.type)) {
                    metaList.add(new RadioConfig(form.title, form.description, form.defaultValue, new OrderedStringMap<>(new Object2ObjectArrayMap<>(form.labels))));
                } else if ("range".equals(form.type)) {
                    metaList.add(new RangeConfig(form.title, form.description, form.defaultValue, form.step, form.min, form.max));
                }
            }
            buttonsList.add(new ExtraAnimationButtons(rBtn.id, rBtn.name, rBtn.description, metaList.toArray(new AbstractConfig[0])));
        }
        ModelProperties properties = new ModelProperties(rp.heightScale, rp.widthScale, rp.defaultTexture, rp.previewAnimation, new OrderedStringMap<>(new Object2ObjectArrayMap<>(rp.extraAnimations)), buttonsList.toArray(new ExtraAnimationButtons[0]), classifyList.toArray(new StringMapPair[0]), rp.isFree, rp.renderLayersFirst, rp.disablePreviewRotation);

        int bones = 0;
        int cubes = 0;
        int faces = 0;
        if (raw.mainEntity.mainModel != null) {
            bones = raw.mainEntity.mainModel.bones.size();
            for (RawYsmModel.RawBone bone : raw.mainEntity.mainModel.bones) {
                cubes += bone.cubes.size();
                for (RawYsmModel.RawCube cube : bone.cubes) {
                    faces += cube.faces.size();
                }
            }
        }
        MainModelInfo stats = new MainModelInfo(bones, cubes, faces);

        RawYsmModel.RawFooter footer = raw.footer;
        return new ServerModelInfo(extraInfo,
                properties,
                stats,
                footer.version,
                rp.sha256 != null ? rp.sha256 : "",
                footer.extra, footer.time, footer.rand);
    }

    private static ModelExtraResourcesFile buildExtraResources(RawYsmModel raw) {
        Map<String, AudioTrackData> sounds = new LinkedHashMap<>();
        for (Map.Entry<String, RawYsmModel.RawDataFile> entry : raw.soundFiles.entrySet()) {
            String name = entry.getKey();
            byte[] data = entry.getValue().data;
            AudioTrackData track = parseAudioTrackData(data);
            if (track != null) sounds.put(name, track);
        }

        Map<String, IValue> functions = new LinkedHashMap<>();
        for (Map.Entry<String, RawYsmModel.RawDataFile> entry : raw.functionFiles.entrySet()) {
            String name = entry.getKey();
            byte[] data = entry.getValue().data;
            String molangScript = new String(data, StandardCharsets.UTF_8);
            try {
                functions.put(name, GeckoLibCache.getMolangParser().parseExpression(molangScript, true));
            } catch (Exception e) {
            }
        }

        Map<String, Map<String, String>> translations = new LinkedHashMap<>();
        for (Map.Entry<String, RawYsmModel.RawLanguageFile> entry : raw.languageFiles.entrySet()) {
            translations.put(entry.getKey(), entry.getValue().data);
        }

        return new ModelExtraResourcesFile(sounds, functions, translations);
    }

    private static AudioTrackData parseAudioTrackData(byte[] oggData) {
        if (oggData == null || oggData.length < 8) return null;
        try {
            ByteArrayInputStream bais = new ByteArrayInputStream(oggData);
            OggFile oggFile = new OggFile(bais);
            String header = new String(oggData, 0, Math.min(oggData.length, 100), StandardCharsets.US_ASCII);
            boolean isOpus = header.contains("OpusHead");

            AudioCodec codec = isOpus ? AudioCodec.OPUS : AudioCodec.VORBIS;
            int sampleRate;
            if (isOpus) {
                OpusFile opus = new OpusFile(oggFile);
                sampleRate = (int) opus.getInfo().getRate();
            } else {
                VorbisFile vorbis = new VorbisFile(oggFile);
                sampleRate = (int) vorbis.getInfo().getRate();
            }

            OggPacketReader reader = oggFile.getPacketReader();
            long durationSamples = 0;
            var packet = reader.getNextPacket();
            while (packet != null) {
                long granule = packet.getGranulePosition();
                if (granule > 0) durationSamples = granule;
                packet = reader.getNextPacket();
            }

            return new AudioTrackData(ByteBuffer.wrap(oggData), codec.ordinal(), sampleRate, durationSamples);
        } catch (Exception e) {
            return null;
        }
    }

    private static ProjectileModelFiles[] buildExtraItemModels(RawYsmModel raw, GeometryDescription context, boolean mergeMultilineExpr) {
        List<ProjectileModelFiles> list = new ArrayList<>();
        for (Map.Entry<String, RawYsmModel.RawSubEntity> entry : raw.projectiles.entrySet()) {
            RawYsmModel.RawSubEntity sub = entry.getValue();
            ProjectileModelFiles holder = buildSubEntityHolder(sub, context, 1, mergeMultilineExpr);
            list.add(holder);
        }
        return list.toArray(new ProjectileModelFiles[0]);
    }

    private static VehicleModelFiles[] buildExtraEntityModels(RawYsmModel raw, GeometryDescription context, boolean mergeMultilineExpr) {
        List<VehicleModelFiles> list = new ArrayList<>();
        for (Map.Entry<String, RawYsmModel.RawSubEntity> entry : raw.vehicles.entrySet()) {
            RawYsmModel.RawSubEntity sub = entry.getValue();
            VehicleModelFiles wrapper = buildSubEntityWrapper(sub, context, 1, mergeMultilineExpr);
            list.add(wrapper);
        }
        return list.toArray(new VehicleModelFiles[0]);
    }

    private static ProjectileModelFiles buildSubEntityHolder(RawYsmModel.RawSubEntity sub, GeometryDescription context, int textureCount, boolean mergeMultilineExpr) {
        OuterFileTexture texture = null;
        TranslucencyScanner subScanner = null;

        if (!sub.textures.isEmpty()) {
            List<BufferedImage> imgList = new ArrayList<>();
            for(RawYsmModel.RawTexture rt : sub.textures.values()) {
                BufferedImage img = decodeToImage(rt.data, rt.imageFormat, rt.width, rt.height);
                imgList.add(img);
                byte[] processedData = (rt.imageFormat == 2) ? rt.data : encodeToPng(img, rt.data);
                if (texture == null) {
                    texture = new OuterFileTexture(processedData);
                }
            }
            if (sub.model != null) {
                subScanner = new TranslucencyScanner(imgList.toArray(new BufferedImage[0]), textureCount);
            }
        }

        GeoModel mesh = buildMesh(sub.model, context, textureCount, subScanner, true);

        Map<String, Animation> allAnimations = new LinkedHashMap<>();
        for (Map.Entry<String, RawYsmModel.RawAnimationFile> entry : sub.animationFiles.entrySet()) {
            Map<String, Animation> fileAnims = buildAnimations(entry.getValue(), mergeMultilineExpr);
            allAnimations.putAll(fileAnims);
        }
        AnimationFile combinedAnim = new AnimationFile(allAnimations);

        Map<String, AnimationController> controllerMap = new LinkedHashMap<>();
        if (sub.animationControllerFiles != null) {
            for (RawYsmModel.RawAnimationControllerFile file : sub.animationControllerFiles) {
                if (file.controllers != null && !file.controllers.isEmpty()) {
                    controllerMap.putAll(buildControllers(file.controllers, mergeMultilineExpr));
                }
            }
        }
        AnimationControllerFile controllers = new AnimationControllerFile(controllerMap);

        String[] matchIds = sub.matchIds != null ? sub.matchIds : new String[]{sub.identifier};
        return new ProjectileModelFiles(matchIds, mesh, combinedAnim, controllers, texture);
    }

    private static VehicleModelFiles buildSubEntityWrapper(RawYsmModel.RawSubEntity sub, GeometryDescription context, int textureCount, boolean mergeMultilineExpr) {
        OuterFileTexture texture = null;
        TranslucencyScanner subScanner = null;

        if (!sub.textures.isEmpty()) {
            List<BufferedImage> imgList = new ArrayList<>();
            for(RawYsmModel.RawTexture rt : sub.textures.values()) {
                BufferedImage img = decodeToImage(rt.data, rt.imageFormat, rt.width, rt.height);
                imgList.add(img);
                byte[] processedData = (rt.imageFormat == 2) ? rt.data : encodeToPng(img, rt.data);
                if (texture == null) {
                    texture = new OuterFileTexture(processedData);
                }
            }
            if (sub.model != null) {
                subScanner = new TranslucencyScanner(imgList.toArray(new BufferedImage[0]), textureCount);
            }
        }

        GeoModel mesh = buildMesh(sub.model, context, textureCount, subScanner, true);

        Map<String, Animation> allAnimations = new LinkedHashMap<>();
        for (RawYsmModel.RawAnimationFile animFile : sub.animationFiles.values()) {
            Map<String, Animation> fileAnims = buildAnimations(animFile, mergeMultilineExpr);
            allAnimations.putAll(fileAnims);
        }
        AnimationFile combinedAnim = new AnimationFile(allAnimations);

        Map<String, AnimationController> controllerMap = new LinkedHashMap<>();
        if (sub.animationControllerFiles != null) {
            for (RawYsmModel.RawAnimationControllerFile file : sub.animationControllerFiles) {
                if (file.controllers != null && !file.controllers.isEmpty()) {
                    controllerMap.putAll(buildControllers(file.controllers, mergeMultilineExpr));
                }
            }
        }
        AnimationControllerFile controllers = new AnimationControllerFile(controllerMap);

        String[] matchIds = sub.matchIds != null ? sub.matchIds : new String[]{sub.identifier};
        return new VehicleModelFiles(matchIds, mesh, combinedAnim, controllers, texture);
    }

    private static Map<String, OuterFileTexture> buildExtraTextures(RawYsmModel raw) {
        Map<String, OuterFileTexture> result = new LinkedHashMap<>();
        for (RawYsmModel.RawImage img : raw.properties.backgroundImages) {
            if (img.name != null && !img.name.isEmpty()) {
                byte[] processedData = toPng(img.data, img.format, img.width, img.height);
                result.put(img.name, new OuterFileTexture(processedData));
            }
        }
        return result;
    }

    public static List<IValue> parse(List<String> array, boolean mergeMultilineExpr) {
        List<IValue> values = new ArrayList<>();

        if (!mergeMultilineExpr) {
            for (String expr : array) values.add(parse(expr));
            return values;
        }

        try {
            StringBuilder parserText = new StringBuilder();

            for (int i = 0; i < array.size(); i++) {
                parserText.append(array.get(i));
                if (i < array.size() - 1) {
                    parserText.append("\n");
                }
            }

            values.add(parse(parserText.toString()));
        } catch (Throwable ex) {
            values.add(FloatValue.ZERO);
        }
        return values;
    }

    public static IValue parse(String str) {
        try {
            return GeckoLibCache.getMolangParser().parseExpression(str, false);
        } catch (Throwable ex) {
            return FloatValue.ZERO;
        }
    }

    private static String[] buildPath(String targetBone, Map<String, String> parentMap) {
        if (!parentMap.containsKey(targetBone)) {
            return new String[0];
        }
        List<String> path = new ArrayList<>();
        String current = targetBone;
        while (current != null && !current.isEmpty()) {
            path.add(current);
            current = parentMap.get(current);
        }
        Collections.reverse(path);
        return path.toArray(new String[0]);
    }

    private static String[][] buildBoneNameArrays(Map<String, String> parentMap) {
        String[][] arrays = new String[35][];

        // 模型骨骼大全
        String[] targetLocators = new String[]{
                "LeftHandLocator",
                "RightHandLocator",
                "ElytraLocator",
                "PistolLocator",
                "RifleLocator",
                "LeftWaistLocator",
                "RightWaistLocator",
                "LeftShoulderLocator",
                "RightShoulderLocator",
                "BladeLocator",
                "SheathLocator",
                "Head",
                "BackpackLocator",
                "LeftHandLocator2",
                "LeftHandLocator3",
                "LeftHandLocator4",
                "LeftHandLocator5",
                "LeftHandLocator6",
                "LeftHandLocator7",
                "LeftHandLocator8",
                "RightHandLocator2",
                "RightHandLocator3",
                "RightHandLocator4",
                "RightHandLocator5",
                "RightHandLocator6",
                "RightHandLocator7",
                "RightHandLocator8",
                "PassengerLocator",
                "PassengerLocator2",
                "PassengerLocator3",
                "PassengerLocator4",
                "PassengerLocator5",
                "PassengerLocator6",
                "PassengerLocator7",
                "PassengerLocator8"
        };

        for (int i = 0; i < arrays.length; i++) {
            if (targetLocators[i] != null && !targetLocators[i].isEmpty()) {
                arrays[i] = buildPath(targetLocators[i], parentMap);
            } else {
                arrays[i] = new String[0];
            }
        }

        return arrays;
    }

    public static GeoModel buildMesh(GeoBone[] bones, Map<String, String> parentMap, GeometryDescription context, boolean[] translucencyArray) {
        String[][] boneNameArrays = buildBoneNameArrays(parentMap);
        boolean[] flags = new boolean[]{parentMap.containsKey("LeftArm"), parentMap.containsKey("RightArm"), parentMap.containsKey("Background")};
        return new GeoModel(bones, boneNameArrays, flags, context, translucencyArray);
    }

    public static OrderedStringMap<String, OuterFileTexture> buildTextureMap(Map<String, OuterFileTexture> textures) {
        if (textures.isEmpty()) {
            return new OrderedStringMap<>(new String[0], new OuterFileTexture[0]);
        }
        String[] keys = textures.keySet().toArray(new String[0]);
        OuterFileTexture[] values = textures.values().toArray(new OuterFileTexture[0]);
        return new OrderedStringMap<>(keys, values);
    }

    public static GeometryDescription buildContext(RawYsmModel.RawGeometry model) {
        if (model == null) {
            // 某些子实体/退化模型可能没有 mainModel（例如只有箭的动画但没有主模型）。
            // 返回一个兜底 GeometryDescription，避免后续读 model.identifier 时 NPE。
            return new GeometryDescription("geometry.unknown", 64f, 64f, 1f, 1f, new double[3]);
        }
        return new GeometryDescription(
                model.identifier,
                model.textureWidth, // default texture width ratio
                model.textureHeight, // default texture height ratio
                model.visibleBoundsWidth, // offset X
                model.visibleBoundsHeight, // offset Y
                IntStream.range(0, model.visibleBoundsOffset.length)
                        .mapToDouble(i -> model.visibleBoundsOffset[i])
                        .toArray()
        );
    }

    private static boolean isNegativeSizedFace(RawYsmModel.RawFace f) {
        float[] p0 = f.positions[0];
        float[] p1 = f.positions[1];
        float[] p2 = f.positions[2];

        float ax = p1[0] - p0[0];
        float ay = p1[1] - p0[1];
        float az = p1[2] - p0[2];

        float bx = p2[0] - p0[0];
        float by = p2[1] - p0[1];
        float bz = p2[2] - p0[2];

        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;

        float len2 = nx * nx + ny * ny + nz * nz;
        if (len2 <= 1e-10f) {
            float[] p3 = f.positions[3];

            bx = p3[0] - p0[0];
            by = p3[1] - p0[1];
            bz = p3[2] - p0[2];

            nx = ay * bz - az * by;
            ny = az * bx - ax * bz;
            nz = ax * by - ay * bx;

            len2 = nx * nx + ny * ny + nz * nz;
            if (len2 <= 1e-10f) {
                return false;
            }
        }

        float dot = nx * f.normal[0] + ny * f.normal[1] + nz * f.normal[2];
        return dot < -1e-5f;
    }
}