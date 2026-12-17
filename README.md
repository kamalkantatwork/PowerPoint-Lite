# PowerPoint Lite — Android project (Stage 1 prototype)

## What this stage contains
- Native Android Java app; no Google Play Services, Firebase or sign-in.
- Android 10 minimum target (`minSdk 29`).
- Pure Java/framework code with no native ABI dependency, so the app can be packaged for ARMv7 and ARM64.
- Classroom slideshow prototype with:
  - laser pointer
  - freehand pen and highlighter
  - spotlight overlay
  - magnifier marker
  - blackboard and whiteboard drawing modes
  - reveal/hide slide text
  - countdown timer
  - slide navigation
- Opens `.pptx` through Android's system document picker and extracts slide text for a basic preview.

## Important limitations
This is a Stage 1 prototype, not a complete Microsoft PowerPoint replacement.
The PPTX reader currently extracts text only. It does not yet render slide themes, images, shapes, charts, tables, SmartArt, audio/video, transitions or animations, and it cannot save edits back to PPTX. The pointer/spotlight/magnifier and annotation tools are implemented as prototype teaching overlays. The timer is an in-slide countdown.

## Build
1. Install Android Studio on a computer with Android SDK Platform 35 and JDK 17.
2. Open this folder as an existing Gradle project.
3. Allow Android Studio to download the Android Gradle Plugin and Gradle dependencies.
4. Build > Build APK(s).
5. Install the generated APK on the Android 10 tablet. Enable installation from the file manager/browser used to open the APK.

No Google services are required at runtime. Android Studio/Gradle does require internet access the first time unless dependencies are already cached.

## Hardware notes
The project is Java-only and declares no ABI-specific native libraries, so Android's build system can produce APKs that work on supported 32-bit and 64-bit ARM Android devices. The tablet's exact CPU ABI should still be confirmed on-device before final release testing.

## Current editor capabilities
- Editable text boxes with move/resize, text editing and basic style controls.
- Object duplication and layer ordering.
- Per-slide speaker notes stored locally on the device.

## Roadmap
- Stage 2: robust PPTX package parsing, slide order/relationships, images, shapes and layout rendering.
- Stage 3: editing text and objects; save/export PPTX with round-trip preservation tests.
- Stage 4: charts, tables, notes, themes, transitions and selected animations.
- Stage 5: performance tuning on 2 GB RAM, crash testing and signed release APK.
