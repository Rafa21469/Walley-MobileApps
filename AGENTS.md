# Walley Project Rules

## UI & Iconography Policy (Mandatory)

1. **No Emoticons or Emojis Anywhere in the Project**
   - Never use Unicode emojis, pictographs, or text emoticons anywhere in Kotlin source files, Compose UI text, XML resources, strings, notifications, or documentation.
   - Never use raw symbol characters (such as Unicode arrows, cross marks, checkmarks, or ASCII `<`, `>`, `+` glyphs) as UI icons or icon buttons.

2. **Use SVG / Android Vector Drawables Exclusively**
   - Every icon, warning indicator, directional arrow, close button, add button, status badge icon, and brand mark must be an SVG-backed Android Vector Drawable (`app/src/main/res/drawable/ic_*.xml`) or Compose `ImageVector` defined in `WalleyIcons.kt`.
   - Follow the project's Lucide-style vector convention (`24dp x 24dp`, `viewportWidth="24"`, `viewportHeight="24"`, `strokeWidth="2"`, `strokeLineCap="round"`, `strokeLineJoin="round"`), except where official brand logos (such as `ic_google.xml`) require filled paths.
   - Always render icons with `Icon(painter = painterResource(R.drawable.ic_...), ...)` or `Image(painter = painterResource(...), ...)` (for multi-color brand logos) with clear `contentDescription`.
