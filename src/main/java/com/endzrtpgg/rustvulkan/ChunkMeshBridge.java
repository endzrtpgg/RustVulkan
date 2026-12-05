package com.endzrtpgg.rustvulkan;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Captures opaque, translucent and tripwire section meshes and submits each
 * layer group to the Rust GLES renderer in Minecraft's corresponding pass.
 */
public final class ChunkMeshBridge {
    private static final int MAX_FLOATS = 2_310_000; // 210k vertices per frame, including UVs and light coordinates
    private static final float MAX_DISTANCE_SQUARED_MULTIPLIER = 1.0f;
    private static final Map<Long, SectionMesh> SECTIONS = new ConcurrentHashMap<>();
    private static volatile View currentView;
    private static volatile Matrix4f currentProjection;

    private ChunkMeshBridge() {}

    public static void capture(BlockPos origin, Map<ChunkSectionLayer, MeshData> meshes) {
        if (!NativeBridge.isAvailable() || origin == null || meshes == null) return;
        int x = origin.getX();
        int y = origin.getY();
        int z = origin.getZ();
        FloatBuilder opaque = new FloatBuilder(1024);
        FloatBuilder translucent = new FloatBuilder(256);
        FloatBuilder tripwire = new FloatBuilder(128);
        appendLayer(opaque, meshes.get(ChunkSectionLayer.SOLID));
        appendLayer(opaque, meshes.get(ChunkSectionLayer.CUTOUT));
        appendLayer(translucent, meshes.get(ChunkSectionLayer.TRANSLUCENT));
        appendLayer(tripwire, meshes.get(ChunkSectionLayer.TRIPWIRE));
        long key = BlockPos.asLong(x, y, z);
        if (opaque.size() == 0 && translucent.size() == 0 && tripwire.size() == 0) {
            SECTIONS.remove(key);
        } else {
            SECTIONS.put(key, new SectionMesh(x, y, z,
                opaque.toArray(), translucent.toArray(), tripwire.toArray()));
        }
    }

    public static void remove(BlockPos origin) {
        if (origin != null) SECTIONS.remove(origin.asLong());
    }

    public static void setProjection(Matrix4fc projection) {
        if (projection != null) currentProjection = new Matrix4f(projection);
    }

    public static void setView(Matrix4fc modelView, double cameraX, double cameraY, double cameraZ) {
        Matrix4f projection = currentProjection;
        if (modelView == null || projection == null) return;
        currentView = new View(new Matrix4f(modelView), new Matrix4f(projection),
            cameraX, cameraY, cameraZ);
    }

    public static void renderVisibleSections(ChunkSectionLayerGroup group) {
        View view = currentView;
        if (view == null || SECTIONS.isEmpty() || !NativeBridge.isAvailable()) return;

        int configuredDistance;
        try {
            configuredDistance = NativeBridge.renderDistance();
        } catch (LinkageError | RuntimeException error) {
            configuredDistance = 8;
        }
        double maxDistance = (Math.max(2, configuredDistance) + 2.0) * 16.0;
        double maxDistanceSquared = maxDistance * maxDistance * MAX_DISTANCE_SQUARED_MULTIPLIER;

        FloatBuilder frame = new FloatBuilder(65_536);
        Vector4f clip = new Vector4f();
        List<SectionMesh> orderedSections = new ArrayList<>(SECTIONS.values());
        if (group == ChunkSectionLayerGroup.TRANSLUCENT) {
            orderedSections.sort(Comparator.comparingDouble((SectionMesh section) -> {
                double dx = section.x + 8.0 - view.cameraX;
                double dy = section.y + 8.0 - view.cameraY;
                double dz = section.z + 8.0 - view.cameraZ;
                return -(dx * dx + dy * dy + dz * dz);
            }));
        }
        for (SectionMesh section : orderedSections) {
            double dx = section.x + 8.0 - view.cameraX;
            double dy = section.y + 8.0 - view.cameraY;
            double dz = section.z + 8.0 - view.cameraZ;
            if (dx * dx + dy * dy + dz * dz > maxDistanceSquared) continue;
            float[] vertices = switch (group) {
                case OPAQUE -> section.opaqueVertices;
                case TRANSLUCENT -> section.translucentVertices;
                case TRIPWIRE -> section.tripwireVertices;
            };
            if (vertices.length == 0) continue;
            if (frame.size() >= MAX_FLOATS - 33) break;

            Matrix4f mvp = new Matrix4f(view.projection).mul(view.modelView)
                .translate((float) (section.x - view.cameraX),
                           (float) (section.y - view.cameraY),
                           (float) (section.z - view.cameraZ));
            for (int vertex = 0; vertex + 32 < vertices.length; vertex += 33) {
                if (frame.size() >= MAX_FLOATS - 27) break;
                int start = frame.size();
                boolean valid = true;
                for (int corner = 0; corner < 3; corner++) {
                    int offset = vertex + corner * 11;
                    mvp.transform(vertices[offset], vertices[offset + 1],
                        vertices[offset + 2], 1.0f, clip);
                    float w = clip.w;
                    if (Math.abs(w) < 1.0e-6f || !Float.isFinite(w)) {
                        valid = false;
                        break;
                    }
                    float invW = 1.0f / w;
                    frame.add(clip.x * invW);
                    frame.add(clip.y * invW);
                    frame.add(clip.z * invW);
                    frame.add(vertices[offset + 3]);
                    frame.add(vertices[offset + 4]);
                    frame.add(vertices[offset + 5]);
                    frame.add(vertices[offset + 6]);
                    frame.add(vertices[offset + 7]);
                    frame.add(vertices[offset + 8]);
                    frame.add(vertices[offset + 9]);
                    frame.add(vertices[offset + 10]);
                }
                if (!valid) frame.truncate(start);
            }
        }

        if (frame.size() >= 33) {
            try {
                NativeBridge.drawChunkMesh(frame.toArray(), group != ChunkSectionLayerGroup.OPAQUE);
            } catch (LinkageError | RuntimeException error) {
                GlesDiagnostics.setStatus("Rust-Chunk-Mesh: " + error.getClass().getSimpleName());
            }
        }
    }

    private static void appendLayer(FloatBuilder output, MeshData mesh) {
        if (mesh == null) return;
        try {
            MeshData.DrawState draw = mesh.drawState();
            VertexFormat format = draw.format();
            if (!format.contains(VertexFormatElement.POSITION)
                || !format.contains(VertexFormatElement.COLOR)
                || !format.contains(VertexFormatElement.UV0)
                || !format.contains(VertexFormatElement.UV2)) return;

            int stride = format.getVertexSize();
            int positionOffset = format.getOffset(VertexFormatElement.POSITION);
            int colorOffset = format.getOffset(VertexFormatElement.COLOR);
            int uvOffset = format.getOffset(VertexFormatElement.UV0);
            int lightOffset = format.getOffset(VertexFormatElement.UV2);
            ByteBuffer data = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
            int count = draw.vertexCount();
            if (stride <= 0 || count <= 0 || (long) stride * count > data.limit()) return;

            VertexFormat.Mode mode = draw.mode();
            if (mode == VertexFormat.Mode.QUADS) {
                ByteBuffer indices = mesh.indexBuffer();
                if (indices != null) {
                    indices = indices.duplicate().order(ByteOrder.nativeOrder());
                    int bytes = draw.indexType().bytes;
                    int indexCount = Math.min(draw.indexCount(), indices.remaining() / bytes);
                    for (int i = 0; i + 2 < indexCount; i += 3) {
                        appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset, lightOffset,
                            readIndex(indices, i, draw.indexType()));
                        appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset, lightOffset,
                            readIndex(indices, i + 1, draw.indexType()));
                        appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset, lightOffset,
                            readIndex(indices, i + 2, draw.indexType()));
                    }
                } else {
                    int[] order = {0, 1, 2, 0, 2, 3};
                    for (int base = 0; base + 3 < count; base += 4) {
                        for (int index : order) {
                            appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset,
                                lightOffset, base + index);
                        }
                    }
                }
            } else if (mode == VertexFormat.Mode.TRIANGLES) {
                for (int vertex = 0; vertex + 2 < count; vertex += 3) {
                    appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset, lightOffset, vertex);
                    appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset, lightOffset, vertex + 1);
                    appendVertex(output, data, stride, positionOffset, colorOffset, uvOffset, lightOffset, vertex + 2);
                }
            }
        } catch (RuntimeException ignored) {
            // A malformed or unexpected vanilla vertex format is skipped safely.
        }
    }

    private static int readIndex(ByteBuffer indices, int index, VertexFormat.IndexType type) {
        return type == VertexFormat.IndexType.SHORT
            ? Short.toUnsignedInt(indices.getShort(index * 2))
            : indices.getInt(index * 4);
    }

    private static void appendVertex(FloatBuilder output, ByteBuffer data, int stride,
                                     int positionOffset, int colorOffset, int uvOffset,
                                     int lightOffset, int vertex) {
        int at = vertex * stride;
        if (at < 0 || at + stride > data.limit()) return;
        float px = data.getFloat(at + positionOffset);
        float py = data.getFloat(at + positionOffset + 4);
        float pz = data.getFloat(at + positionOffset + 8);
        int color = at + colorOffset;
        float red = (data.get(color) & 255) / 255.0f;
        float green = (data.get(color + 1) & 255) / 255.0f;
        float blue = (data.get(color + 2) & 255) / 255.0f;
        float alpha = (data.get(color + 3) & 255) / 255.0f;
        // UV2 stores block and sky light as 0..240 in steps of 16.
        // Shift each sample to the center of its 16x16 lightmap texel.
        float lightBlock = lightmapTexelCenter(data.getShort(at + lightOffset));
        float lightSky = lightmapTexelCenter(data.getShort(at + lightOffset + 2));
        float u = data.getFloat(at + uvOffset);
        float v = data.getFloat(at + uvOffset + 4);
        output.add(px); output.add(py); output.add(pz);
        output.add(red); output.add(green); output.add(blue); output.add(alpha);
        output.add(u); output.add(v);
        output.add(Math.min(1.0f, lightBlock));
        output.add(Math.min(1.0f, lightSky));
    }

    private static float lightmapTexelCenter(short packedCoordinate) {
        int coordinate = Short.toUnsignedInt(packedCoordinate) & 0xFFF0;
        coordinate = Math.min(240, coordinate);
        return (coordinate + 8.0f) / 256.0f;
    }

    private record SectionMesh(int x, int y, int z, float[] opaqueVertices,
                               float[] translucentVertices, float[] tripwireVertices) {}
    private record View(Matrix4f modelView, Matrix4f projection,
                        double cameraX, double cameraY, double cameraZ) {}

    private static final class FloatBuilder {
        private float[] values;
        private int size;
        FloatBuilder(int initial) { values = new float[Math.max(33, initial)]; }
        int size() { return size; }
        void add(float value) {
            if (size == values.length) {
                int next = Math.min(MAX_FLOATS, Math.max(values.length + 33, values.length * 2));
                if (next <= values.length) return;
                values = java.util.Arrays.copyOf(values, next);
            }
            if (size < MAX_FLOATS) values[size++] = value;
        }
        void truncate(int newSize) { size = Math.max(0, newSize); }
        float[] toArray() { return java.util.Arrays.copyOf(values, size); }
    }
}
