# iPhone: Apple Human Interface Guidelines for nestbaby

| | |
|---|---|
| Applies to | A future iPhone version of nestbaby (no iPhone app exists yet) |
| Last checked against sources | 2026-12-20 |
| Status | Guidance for planning. Items marked **open** are decisions for the owner. |

Apple's Human Interface Guidelines (HIG) describe how iPhone apps should look and behave. Most of
it maps onto rules in the [Android guide](android-material-design.md); this guide lists what
matters for nestbaby and where iPhone differs.

## 1. Hit targets

- Every control has a hit region of **at least 44 × 44 pt**. Apple gives 28 × 28 pt as an absolute
  minimum, but 44 pt is the default to design for.
- Full-width buttons are easier to tap; Apple prefers them for a screen's primary action.

## 2. Text and Dynamic Type

- Support **Dynamic Type**, the system text-size setting. People should be able to enlarge text to
  **at least 200%**.
- Default body size on iPhone is **17 pt**; nothing goes below **11 pt**.
- As text grows, wrap rather than truncate: show as much useful text at the largest accessibility
  size as at the largest standard size.
- Thin font weights need larger sizes to stay legible.

## 3. Colour and contrast

- Text contrast is **at least 4.5:1** (for text up to 17 pt), in both light and dark appearances.
  For custom foreground and background colours, Apple recommends aiming for **7:1**, especially for
  small text.
- Prefer system colours where possible: they adapt automatically to Dark Mode and to the
  Increase Contrast setting. If custom colours fall short, provide a higher-contrast version when
  Increase Contrast is on.
- Never rely on colour alone: add icons, shapes or labels. Red/green and blue/orange pairs are hard
  for colour-blind people.

## 4. Dark Mode

- People expect every app to follow their Dark Mode choice, including the Auto setting that
  switches during the day, possibly while the app is open.
- Dark colours are not simple inversions of light ones: backgrounds dim and foregrounds brighten.
- Test with Increase Contrast and Reduce Transparency on, separately and together.

## 5. Navigation: tab bar

- The **tab bar** moves between top-level sections; it never performs actions (a toolbar does).
- Keep it visible across sections; only a modal view may cover it.
- Use few tabs, each with an icon and a one-word label. Avoid the overflow "More" tab.
- Never hide or disable a tab because its section is empty: explain why it is empty instead.
- **Difference from Android:** iPhone has no floating action button convention. nestbaby's
  "log something" + button would become a prominent button in the content or toolbar.
  **Open:** where the log action lives on iPhone.

## 6. Buttons and destructive actions

- Give each button a role: the primary button uses the app's accent colour; a destructive button
  uses the system red.
- **Never make a destructive action the primary button**, even if it is the likely choice,
  because people tap the prominent button without reading.
- Short text labels that start with a verb ("Save feed") are often clearer than icons.

## 7. VoiceOver and motion

- Label every control for VoiceOver with what it does.
- Support Reduce Motion: cut automatic and repeating animations, zooms and scaling when it is on.
  Avoid fast blinking.

## 8. Current visual style (Liquid Glass)

- Apple's current design language (introduced in 2025) is **Liquid Glass**: translucent controls
  and bars that float above content. Standard system components adopt it automatically.
- For nestbaby: using the standard tab bar, toolbars and sheets gets the current look for free;
  custom-drawn bars would not. Not assessed in detail, because no iPhone app exists yet.

## 9. Notifications

- Notifications should be timely and useful on their own; let people control them in Settings.
- Do not show sensitive details on the lock screen.

## Checklist for a future iPhone screen

- [ ] Every control is at least 44 × 44 pt
- [ ] Text uses Dynamic Type styles and works at 200% and the accessibility sizes
- [ ] Contrast at least 4.5:1 in light and dark; 7:1 aimed for on custom colours
- [ ] Nothing relies on colour alone
- [ ] Destructive actions are never the primary button
- [ ] Every control has a VoiceOver label; Reduce Motion is respected
- [ ] Standard tab bar, toolbars and sheets used where possible

## Sources

Read on 2026-12-20 (Apple publishes each page as Markdown at the same address plus `.md`):

- Accessibility: <https://developer.apple.com/design/human-interface-guidelines/accessibility>
  (44 × 44 pt targets, 4.5:1 contrast, 200% text, colour alone, Reduce Motion)
- Buttons: <https://developer.apple.com/design/human-interface-guidelines/buttons>
  (44 pt hit region, button roles, destructive never primary, full-width primary)
- Typography: <https://developer.apple.com/design/human-interface-guidelines/typography>
  (17 pt default, 11 pt minimum, truncation)
- Dark Mode: <https://developer.apple.com/design/human-interface-guidelines/dark-mode>
  (4.5:1 minimum, 7:1 for custom colours, Auto setting)
- Tab bars: <https://developer.apple.com/design/human-interface-guidelines/tab-bars>
- Notifications: <https://developer.apple.com/design/human-interface-guidelines/notifications>
- Liquid Glass overview: <https://developer.apple.com/documentation/technologyoverviews/liquid-glass>
