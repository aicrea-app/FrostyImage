# FrostyImage

Scratch away the frost. Take a photo or open an existing image, then draw on the frosted glass to reveal the picture underneath. Adjust brush size and frost density, undo strokes, restore the frost, and save or share the result.

The built-in illustrated scene lets you try the effect immediately. Everything runs locally, with no API keys or backend; uses AndroidX Activity and Lifecycle.

## Build

Native Java, min SDK 30, compile/target SDK 36, AGP 9.5.3, Java 17. Use a compatible installed Gradle distribution; no Gradle wrapper is included.

## Implementation

- MainActivity: native Android UI, photo selection and camera intents, background processing, MediaStore export and share.
- EditorViewModel: owns the document and background load/export operations across Activity recreation.
- EditorState: original image, frost, scratch mask, undo history and slider values.
- FrostView: aspect-fit image rendering and touch-coordinate mapping.
- FrostEffects: blurred image, procedural ice crystals and demo scene.
- CaptureProvider: scoped temporary camera output using a granted content URI.

Images are decoded with orientation correction and resized to at most 2400 pixels on the longest side to bound memory use. Export uses the entire working image, not the screen resolution, and saves a JPEG into Pictures/FrostyImage. Photo capture uses the device's camera app. No storage or camera runtime permissions are needed. Light and dark themes follow the system. Rotation, theme changes and other Activity configuration recreations preserve the working image, scratches, undo history, controls and in-progress load/export operations via ViewModel. The current document is kept in memory; process death or closing the Activity permanently does not restore unsaved work.
