# PowerPoint Lite

An offline-first Android presentation editor and classroom slideshow tool, built with native Java.

## Build an APK (no Android Studio required)

The repository builds the debug APK automatically with GitHub Actions.

1. Open the [Actions page](https://github.com/kamalkantatwork/PowerPoint-Lite/actions).
2. Select the newest **Build PowerPoint Lite APK** run.
3. Wait for the build to show **Success**.
4. Under **Artifacts**, download **PowerPointLite-debug-apk**.
5. Extract the ZIP and install the APK on your Android device. If Android asks, allow your browser or file manager to install unknown apps.

The workflow uses JDK 17, Gradle 8.9 and Android SDK Platform 35. The app's minimum Android version is Android 10 (API 29). It uses framework/Java code without native libraries, so there is no app-specific ARM ABI restriction.

## Current features

### Presentation editing
- Create, open, save and recover presentations.
- Add, edit, duplicate, delete and reorder slides.
- Four slide layouts: title/content, title only, centred, and two-column.
- Dark mode preference.
- Per-slide background, title/body colours, typography, bold/italic and independent text alignment.
- Editable text boxes and vector shapes (rectangle, circle, arrow and line).
- Move, resize, duplicate, delete and change the layer order of objects.
- Add, position, resize and remove a slide image.
- Add editable tables and bar charts; edit their cell values and chart data.
- Speaker notes saved locally with the presentation.

### Import and export
- Import PPTX files and preserve slide order using presentation relationships.
- Import slide text and the first embedded picture found on each slide.
- Export editable PPTX containing supported text, images and vector shapes.
- Export a landscape PDF with slide text, images and supported shapes.

### Presenting and teaching
- Full-screen presentation mode with touch, swipe and keyboard navigation.
- Laser pointer, pen, highlighter, spotlight, magnifier, blackboard, whiteboard, reveal and countdown timer.
- Scrollable toolbars designed for smaller screens and tablets.
- Automatic recovery save when the app pauses.

## Compatibility and known limitations

PowerPoint Lite is a lightweight editor, not a full-fidelity Microsoft PowerPoint replacement. PPTX import is partial: only text and the first embedded picture per slide are imported; complex theme formatting, multiple pictures, PowerPoint tables and charts are not imported as editable data; SmartArt, audio/video, transitions and animations are not fully supported. Tables and bar charts created inside PowerPoint Lite can be exported as editable slide shapes. Export writes supported editable elements but does not preserve every original PowerPoint feature. Speaker notes are stored in the app's local presentation file and are not currently exported as PowerPoint notes pages.

The app targets Android 10 and newer. Performance and visual layout can vary by device; the final APK should be checked on the intended tablet before relying on it for important presentations.

## Project structure

- `app/src/main/java/com/powerpointlite/MainActivity.java` — editor UI, file handling, PDF export and presentation controls.
- `Slide.java` / `SlideShape.java` — slide and object data.
- `SlideView.java` — slide rendering, object interaction and teaching overlays.
- `PptxTextReader.java` — partial PPTX import.
- `PptxWriter.java` — supported editable PPTX export.
- `.github/workflows/android.yml` — cloud APK build.
