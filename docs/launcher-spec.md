# Launcher for r70: spec (agreed with the user 2026-11-26)

## Controls (joystick first)
- Everything works from the joystick (D-pad) and keys; touch is a fallback.
- Short press of a digit 0-9 / * / # on the home screen opens the dialer with that digit already entered (like any keypad phone).
- Long press of a key launches the app assigned to it.
- A settings menu inside the launcher assigns an app to each key (0-9, *, #).

## Look
- Solid dark background (no wallpaper).
- In the spirit of Pixel on Android 10, no Material You.
- No animations, widgets, Google feed or background services.

## Reference 1 (Instagram @dtoxphone, same form factor)
Niagara-style launcher: large two-colour clock digits (mint / cream), date below, vertical list of favourites
with icon + name, a semi-transparent rounded pill highlights the selection, A-Z alphabet strip on the right,
illustrated wallpaper behind it.

## Still to decide
- Style: list like reference 1 (proposed) vs A (Pixel).
- Background: solid dark (chosen earlier) or a wallpaper as in the reference.
- Which items go on the home screen.

## Build
- SDK: %LOCALAPPDATA%\Android\Sdk (platform android-37, build-tools 36.0.0)
- JDK: C:\Program Files\Android\Android Studio\jbr
- Target: Android 14 (SDK 34), 480x800, density 210.
