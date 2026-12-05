package com.endzrtpgg.rustvulkan;

public final class NativeBridge {
    private static final boolean AVAILABLE;

    static {
        boolean loaded;
        try {
            System.loadLibrary("rustvulkan");
            loaded = true;
        } catch (LinkageError error) {
            loaded = false;
        }
        AVAILABLE = loaded;
    }

    private NativeBridge() {
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static native String probe();

    /** Call only while Minecraft/Pojav has a current GLES context. */
    public static native String glesInfo();
    public static native String drawDiagnosticTriangle();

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
