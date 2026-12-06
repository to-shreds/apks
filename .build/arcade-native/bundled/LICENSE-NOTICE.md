# Arcade bundled N64 native preview: source and licenses

The APK contains the Arcade browser wrapper and the native emulator component. They communicate through the Android Activity/Intent and temporary read-only content-provider boundary; the native Activity runs in a distinct process in the same installed package. There is no additional installation or public native Activity. The separately compiled emulator component remains GPL-3.0-or-later; retain all upstream licenses and copyright notices. No ROMs, BIOS, or credentials are included.

Corresponding source and build instructions:
- Bundling/bridge source and reproducible build workflow: https://github.com/to-shreds/apks/tree/main/.build/arcade-native/bundled and https://github.com/to-shreds/apks/blob/main/.github/workflows/arcade-native-bundled.yml
- Original GPL emulator Kotlin source: https://github.com/to-shreds/apks/tree/main/.build/arcade-native/engine/app/src/main/java
- Android wrapper source: https://github.com/to-shreds/arcade/tree/a4403db92a9cb6b892b02c19d469854d2b477a0e/android-wrapper
- Fire TV wrapper source: https://github.com/to-shreds/apks/tree/a16ddf5bda3c2e7946bba118c2d82bc3a8da6d2b/.build/arcade-tv
- LibretroDroid 0.13.2: https://github.com/Swordfish90/LibretroDroid/tree/0.13.2 (GPL-3.0-or-later)
- Mupen64Plus-Next core: https://github.com/libretro/mupen64plus-libretro-nx/tree/8623e490a8773fcb6c10f424cebbdb0ac44e88ea (upstream license and notices apply; pinned source with core build instructions in workflow).
- GNU GPL licenses included in this APK's assets/licenses directory.

NDK 27.2.12479018, Android API 23, GLES3, ARM32/ARM64. Native local N64 only. No warranty.
