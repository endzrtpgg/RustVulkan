# RustVulkan

An experimental Minecraft Java Edition rendering project targeting Android launchers such as PojavLauncher.

## Target

- Minecraft Java Edition: **1.21.11**
- Mod loader: **Fabric**
- Device target: **Android ARM64** (initial test device: Samsung Galaxy A54 5G)
- Native language: **Rust**
- Graphics API goal: **Vulkan**

## Architecture

1. A small Fabric client mod provides the Minecraft-side entry point.
2. A Java/JNI bridge attempts to load the native Rust library.
3. Rust uses the Vulkan loader to create a temporary Vulkan instance and enumerate physical devices.
4. Actual renderer integration will only begin after the launcher can load the library and the device probe succeeds.

## Current milestone

The native library now contains two JNI calls:

- `probe()`: confirms that Java reached the Rust library.
- `vulkanProbe()`: loads Vulkan, creates a temporary instance, and reports the Vulkan physical devices and API versions visible to the process.

This is a capability test, **not a Minecraft renderer**. The project does not replace Minecraft's rendering pipeline yet.

## Build notes

The Java/Fabric side targets Java 21. The Rust library must be built for Android ARM64 (`aarch64-linux-android`) using an Android NDK toolchain. The resulting shared library is named `librustvulkan.so`.

The current Java bootstrap calls `System.loadLibrary("rustvulkan")`. Whether PojavLauncher exposes a suitable native-library search path to third-party mod libraries must be tested on the actual launcher build. If it does not, we will need a launcher-compatible native packaging/loading approach; placing a shared library in the mod JAR alone does not guarantee Android will load it.

## Compatibility notes

Minecraft 1.21.11 uses Java 21. Fabric's 1.21.11 release guidance recommends Loom 1.14 and Fabric Loader 0.18.1. Android Vulkan support must be checked at runtime: the exact Vulkan version and driver features depend on the Android build and GPU driver.

A separate community project, [VulkanMod-Android](https://github.com/PinguPen/VulkanMod-Android), is useful compatibility research. It is not code that this project automatically includes.

## Development milestones

- [x] Create the Fabric client bootstrap for 1.21.11.
- [x] Add the Rust native library and JNI bridge.
- [x] Add a Vulkan loader/device capability probe.
- [ ] Build an ARM64 Android native library.
- [ ] Verify native-library loading in PojavLauncher.
- [ ] Run the Vulkan probe on the Galaxy A54.
- [ ] Only then begin renderer integration.

## Status

**Prototype scaffold with a Vulkan capability probe — not yet a working Vulkan renderer.**
