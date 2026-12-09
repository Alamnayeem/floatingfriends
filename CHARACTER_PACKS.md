# Floating Friends character pack format (v2)

A character pack is a ZIP containing `manifest.json` and either a sprite sheet, numbered PNG frames, or an animated GIF. Import works offline; files remain in the app's private storage.

Example sprite-sheet pack:

```json
{
  "id": "my_firefly",
  "name": "Firefly",
  "description": "A tiny glowing friend",
  "format": "sheet",
  "sprite": "sheet.png",
  "frames": 6,
  "fps": 12,
  "restFrame": 0,
  "speed": 1.0,
  "size": 1.0,
  "orientsToHeading": false,
  "tapAction": "CHANGE_DIRECTION",
  "specialTurns": 1,
  "accentColor": "#FFCC33"
}
```

`sprite` may instead be `frame_0.png` with sequential files through `frame_(frames-1).png`. For GIF use `format: "gif"`, `sprite: "animation.gif"`, and `frames`/`fps` describe overlay update cadence. PNG sheet frames are horizontal and equal width. PNG files must be at most 2048x2048; packs allow at most 48 frames, a 20 MB ZIP, 40 MB uncompressed, and 70 entries. ZIP paths are restricted to the supported root filenames.

Allowed `tapAction`: `FLY_AWAY`, `CHANGE_DIRECTION`, `BUZZ_BOOST`, `HOP`. IDs use lowercase letters, digits, `_` and `-`; IDs of the four built-in characters cannot be reused.
