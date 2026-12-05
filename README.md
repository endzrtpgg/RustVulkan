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
2. A Java/JNI bridge loads and communicates with the native Rust library.
3. Rust owns the native-side experiments and Vulkan capability checks.
4. Actual renderer integration will be developed incrementally after the device/runtime compatibility test passes.

This repository is an original implementation scaffold. It is not a ready-to-install renderer yet.

## Compatibility notes

Minecraft 1.21.11 mod development requires Java 21. Android Vulkan support must be checked at runtime: the exact Vulkan version and driver features depend on the device's Android build and GPU driver.

A separate community project, [VulkanMod-Android](https://github.com/PinguPen/VulkanMod-Android), documents an Android/Fabric/PojavLauncher path for 1.21.11 and lists Vulkan 1.2+ as a requirement. It is useful compatibility research, not code that this project automatically includes.

## Development milestones

- [ ] Create the Fabric client bootstrap for 1.21.11.
- [ ] Add the Rust native library and JNI bridge.
- [ ] Build an ARM64 Android native library.
- [ ] Verify native-library loading in PojavLauncher.
- [ ] Query Vulkan instance/device capabilities on the Galaxy A54.
- [ ] Only then begin renderer integration.

## Status

**Prototype scaffold — not yet a working Vulkan renderer.**