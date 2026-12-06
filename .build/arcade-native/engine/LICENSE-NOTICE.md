# Native engine licensing and source

Arcade Native Engine is an independently installed Android application. Its new source under engine/ is GPL-3.0-or-later. The existing Arcade wrapper and web application remain separate programs, communicating with the engine only through Android's intent and temporary content URI mechanism. No ROMs, BIOS files, cloud storage credentials, or proprietary game assets are bundled.

Corresponding source:
- This directory's Kotlin and Gradle source and the build workflow.
- LibretroDroid 0.13.2, GPL-3.0-or-later: https://github.com/Swordfish90/LibretroDroid/tree/0.13.2 (recursive submodules, upstream build instructions).
- Mupen64Plus-Next: https://github.com/libretro/mupen64plus-libretro-nx/tree/8623e490a8773fcb6c10f424cebbdb0ac44e88ea (pinned source and recursive submodules). Core compiled with Android NDK, GLES3=1 and arm64-v8a/armeabi-v7a. See upstream licenses and notices.
- GPL v3 text: https://www.gnu.org/licenses/gpl-3.0.html

The release workflow retains the exact core revision and hashes, and packages copies of upstream license notices and source archive links with the release. No warranty. The native engine currently supports N64 local gameplay only; saves are separate from browser state.
