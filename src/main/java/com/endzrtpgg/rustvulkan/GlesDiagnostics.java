package com.endzrtpgg.rustvulkan;

public final class GlesDiagnostics {
    private static volatile String status = "GLES-Kontext noch nicht geprüft";

    private GlesDiagnostics() {}

    public static void setStatus(String value) {
        status = value;
    }

    public static String status() {
        return status;
    }
}
