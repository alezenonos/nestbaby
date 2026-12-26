# Android: Material Design 3 best practices for nestbaby

| | |
|---|---|
| Applies to | The Android app (Jetpack Compose, `androidx.compose.material3`) |
| Last checked against sources | 2026-12-20 |
| Status | Guidance. Items marked **open** are decisions for the owner. |

The app already uses Material 3 components (`NavigationBar`, `FloatingActionButton`,
`MaterialTheme`) with its own warm palette in `ui/theme/Theme.kt`. This guide lists what Material 3
and Android's accessibility guidance ask for, and how each applies here.

## 1. Touch targets

- Every tappable element has a touch target of **at least 48 × 48 dp**, even when the visible
  element is smaller. Material 3 components already pad themselves to 48 dp when they are
  clickable; custom clickable rows, chips and icons need `Modifier.minimumInteractiveComponentSize()`
  or explicit sizing.
- Leave space between targets so a sleepy thumb does not hit the neighbour.
- For nestbaby: the log buttons (feed, nappy, health) and the + button are the most used controls
  and deserve the most generous targets. Keep the main logging actions in the lower half of the
  screen, where a thumb reaches when holding the phone in one hand.

## 2. Text and type

- Set text sizes in `sp`, never `dp`, so they follow the phone's font-size setting.
- Body text is **never smaller than 12 sp**.
- Prefer the `MaterialTheme.typography` roles (display, headline, title, body, label) over one-off
  sizes, so a change to the type scale changes every screen consistently.
- Test every screen at the largest system font size: text should wrap, not clip or overlap.
- For nestbaby: the screens today use many fixed sizes (13 to 34 sp, one 12 sp). Moving them onto
  the typography roles is a candidate follow-up, not part of this guide.

## 3. Colour and contrast

- Text contrast against its background is **at least 4.5:1**. Large text and icons need at least
  3:1 under the same accessibility standard (WCAG AA).
- Use Material's **colour roles** (`primary`, `onPrimary`, `surface`, `onSurface`,
  `surfaceContainer`, and so on) rather than raw colours in screens, so light and dark themes can
  swap palettes in one place. Each role pairs a colour with an "on" colour designed to sit on it.
- Never use colour as the only way to tell things apart: feed, nappy and health entries already
  carry an icon and a label as well as their tint. Keep it that way.
- **Dynamic colour** (colours taken from the user's wallpaper) is available on Android 12 and
  later. **Open:** whether nestbaby keeps its own fixed palette (a stronger identity) or offers
  dynamic colour (feels native). The current code uses a fixed palette.

## 4. Dark theme

- Provide a dark colour scheme and follow the system setting by default. A dark theme is not an
  inversion: backgrounds get darker and quieter, accents get lighter and less saturated, and each
  pair still meets 4.5:1.
- For nestbaby: night feeds are the main reason for a dark theme. A bright white screen at 3 AM is
  the worst case. Screens take their colours from a light or a dark `Palette`; the dark one is dim and
  warm, follows the phone by default, and can be set to always, never or the night hours (Family tab,
  Screen). Printed pages always use the light one.

## 5. Layout: edge to edge and insets

- Draw backgrounds and scrolling content behind the status and navigation bars (edge to edge), and
  pad interactive content by the system insets so nothing sits under a bar or a camera cutout.
- **Do not put tap or drag targets inside the gesture-navigation areas** at the screen edges; they
  fight with the system's back and home gestures.
- Recent Android versions enforce edge-to-edge for apps targeting them, so this is required, not
  optional.

## 6. Navigation

- The bottom **navigation bar** is for moving between top-level sections (today: the app's tabs).
  It is not for actions. Keep it visible on every top-level screen.
- Material recommends three to five destinations in a navigation bar, each with an icon **and** a
  short label.
- The **floating action button** holds the single most important action on a screen. For
  nestbaby that is "log something"; resist adding a second FAB.
- Bottom sheets suit short choices (pick what to log); full screens suit long forms.

## 7. Feedback, errors and undo

- Confirm actions with a **snackbar**, and offer **Undo** for reversible ones (saving or deleting an
  entry) instead of a blocking "Are you sure?" dialog. Reserve dialogs for actions that cannot be
  undone.
- Show errors next to the field they belong to, in words that say how to fix them.
- Show progress for anything slower than about a second (sync, sign-in).

## 8. Screen readers (TalkBack)

- Every icon-only control needs a `contentDescription` that says what it does ("Log a feed"), not
  what it looks like ("plus").
- Purely decorative images use `contentDescription = null`, and an icon that sits next to a text
  label that already says the same thing can be `null` too.
- Group related text into one focusable item (for example a timeline entry: "Feed, 120 ml, 03:10,
  logged by Maria") with `Modifier.semantics(mergeDescendants = true)`.
- Test the main journeys with TalkBack on and with the Accessibility Scanner app.

## 9. Motion

- Use motion to explain a change (a sheet sliding up), not to decorate.
- When the user has turned off animations in the system settings, the app works without them.
- Material 3 Expressive is the newest update to Material 3 (more shape, motion and emphasis).
  Not assessed for nestbaby: adopt it only as a deliberate decision.

## 10. Notifications (reminders)

- Use notification channels so parents can turn individual kinds of reminder on or off in system
  settings.
- Write the notification so it makes sense on the lock screen without opening the app, and
  avoid showing private health details on a locked screen.
- Ask for the notification permission (Android 13 and later) at the moment it is needed, with a
  sentence saying why, not at first launch.

## Checklist for a new or changed screen

- [ ] All tappable elements are at least 48 × 48 dp
- [ ] Text uses `sp`, nothing under 12 sp; screen tested at the largest font size
- [ ] Every text and background pair is at least 4.5:1 (3:1 for large text and icons)
- [ ] Colours come from `MaterialTheme.colorScheme` roles, not raw values
- [ ] Nothing relies on colour alone
- [ ] Icon-only controls have a `contentDescription`; decorative images have `null`
- [ ] Content respects system insets; no tap targets in gesture areas
- [ ] Reversible actions offer Undo; irreversible ones confirm
- [ ] The screen has a `@PreviewTest` screenshot (see CLAUDE.md)

## Sources

Read on 2026-12-20:

- Android design, accessibility: <https://developer.android.com/design/ui/mobile/guides/foundations/accessibility>
  (48 dp targets, 4.5:1 contrast, 12 sp minimum body text, TalkBack)
- Compose accessibility defaults: <https://developer.android.com/develop/ui/compose/accessibility/api-defaults>
  (components pad to 48 dp)
- Material 3 in Compose: <https://developer.android.com/develop/ui/compose/designsystems/material3>
  (colour roles, tonal palettes, dynamic colour on Android 12+)
- Edge to edge: <https://developer.android.com/design/ui/mobile/guides/layout-and-content/edge-to-edge>
  (draw behind bars, keep targets out of gesture insets)
- WCAG 2.2 contrast minimum: <https://www.w3.org/TR/WCAG22/#contrast-minimum>

Not re-read on 2026-12-20 (the Material site, <https://m3.material.io>, was unreachable from the
build environment): the three-to-five destinations rule for navigation bars, the snackbar and FAB
guidance, and the Material 3 Expressive note. Also not checked against a page that day: the
edge-to-edge enforcement on recent Android versions, notification channels and the Android 13
notification permission, and the remove-animations setting. They are long-standing platform
guidance, but check them at <https://m3.material.io> and <https://developer.android.com> before
relying on them.
