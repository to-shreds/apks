# APK Shelf library

Use APK Shelf on Fire TV to download APKs from this repository and its [published Releases](https://github.com/to-shreds/apks/releases).

- **Smaller APKs:** Upload `.apk` files to this repository's root with **Add file → Upload files** (GitHub's browser limit is 25 MiB).
- **Larger APKs:** Attach the `.apk` to the published **Apk library** Release (up to 2 GiB per asset).
- On Fire TV, select **Refresh** in APK Shelf to see newly uploaded files.

**Latest APK Shelf: [1.1.2](APK-Shelf-1.1.2.apk)**. Refresh the existing APK Shelf and select the new APK to install over the previous version. [Direct APK download](https://raw.githubusercontent.com/to-shreds/apks/main/APK-Shelf-1.1.2.apk).

Version 1.1.2 hides known incompatible APKs behind a separate Incompatible tab and displays bold installation/update states, installed versus available versions, and update-first sorting. It retains the Apps, Updates, virtual Archive, search, publication dates and background update checks from 1.1.1. The original signing certificate is unchanged.

This GitHub repository and its Release assets are public. Only upload APKs you are authorized to distribute.

## Arcade native N64: one install per device

Refresh APK Shelf. Install only the appropriate APK:

- [Arcade Android 2.6.1 native preview](Arcade-Android-2.6.1-native-preview.apk), phones and tablets.
- [Arcade TV 1.2.3 cursor preview](Arcade-TV-1.2.3-native-preview.apk), Fire TV.

Each APK contains the native N64 engine and browser fallback. No separate engine APK, additional installer prompt, or companion app is required. Native local play requires supported ARM hardware and GLES3; existing browser functionality remains available on supported devices. Prior previews have been retained in [the archive](archive/arcade-native-previews), outside the APK Shelf root. These are side-by-side previews with a separate signing identity; keep existing installations and their saves. [Source and build](.build/arcade-native/bundled/).


## Publishing APKs

Keep standalone APKs in the root or published Releases. The metadata catalog is refreshed automatically on changes and periodically; it is built from actual signed APKs and verified asset digests. Never rename or move APKs solely to organize versions. For a new APK Shelf release, preserve the original signing certificate and package ID, increment versionCode, and publish the tested signed APK in this root so existing installations discover it without any sideloading step.
