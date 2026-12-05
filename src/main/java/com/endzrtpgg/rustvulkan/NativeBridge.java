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

    public static native int renderDistance();

    public static native void setRenderDistance(int distance);

    public static native long beginFrame();
}
