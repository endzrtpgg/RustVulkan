package com.endzrtpgg.rustvulkan;

public final class NativeBridge {
    private static final boolean AVAILABLE;
    static {
        boolean loaded;
        try { System.loadLibrary("rustvulkan"); loaded = true; }
        catch (LinkageError error) { loaded = false; }
        AVAILABLE = loaded;
    }
    private NativeBridge() {}
    public static boolean isAvailable() { return AVAILABLE; }
    public static native String probe();
    /** Call on the Minecraft render thread while its GLES context is current. */
    public static native String glesInfo();
    public static native String drawDiagnosticTriangle();
    /**
     * Draws triangles from interleaved position.xyz + color.rgba floats.
     * Each vertex is 11 floats including atlas UV and lightmap UV.
     * Coordinates are clip-space (-1..1). Call only on the render thread.
     */
    public static native String drawColoredMesh(float[] vertices);
    /** Updates native GLES bindings for Minecraft's block atlas and lightmap. */
    public static native void setTextureIds(int atlasTexture, int lightmapTexture);
    /** Draws visible vanilla chunk geometry; transparent selects alpha blending. */
    public static native void drawChunkMesh(float[] vertices, boolean transparent);
    public static native int renderDistance();
    public static native void setRenderDistance(int distance);
    public static native int entityDistancePercent();
    public static native void setEntityDistancePercent(int percent);
    public static native int targetFps();
    public static native void setTargetFps(int fps);
    public static native boolean vsync();
    public static native void setVsync(boolean enabled);
    public static native long beginFrame();
}
