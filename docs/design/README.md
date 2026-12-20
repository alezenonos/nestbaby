# Design guides

Best practices for nestbaby's screens, taken from the two platform design systems and narrowed to
what matters for this app. Read them before designing or changing a screen.

| Guide | Platform | Use it for |
|-------|----------|------------|
| [android-material-design.md](android-material-design.md) | Android (the app today) | Every screen we build now |
| [ios-human-interface.md](ios-human-interface.md) | iPhone (later) | Planning a future iPhone version; most rules also make the Android app better |

## The rules both platforms agree on

nestbaby is often used one-handed, half-asleep, in a dark room, with a baby in the other arm.
These are the rules where the two design systems say the same thing and that matter most for that
moment.

| # | Rule | Android | iPhone |
|---|------|---------|--------|
| 1 | Every tappable thing is big enough for a thumb | at least 48 × 48 dp | at least 44 × 44 pt |
| 2 | Text contrast is at least 4.5:1 against its background, in light and dark themes | 4.5:1 | 4.5:1, aim for 7:1 on custom colours |
| 3 | Text scales with the phone's text-size setting, without truncating | sizes in `sp`, body never under 12 sp | Dynamic Type, at least 200% |
| 4 | Colour is never the only signal (feed, nappy, health also differ by icon and label) | yes | yes |
| 5 | Every icon-only control has a spoken label for screen readers | TalkBack | VoiceOver |
| 6 | Bottom navigation is for moving between sections, not for actions; it stays visible | navigation bar | tab bar |
| 7 | Destructive actions (delete an entry) are never the primary, prominent button, and are confirmable or undoable | yes | yes |
| 8 | Animations respect the phone's reduce-motion setting | remove animations setting | Reduce Motion |
| 9 | Follow the system's dark theme when the app has one | dark theme | Dark Mode |

Points 1 to 5 come straight from accessibility guidance on both platforms; they are not
nestbaby inventions. How we apply them to particular screens is a design decision for the owner.

## How these guides were made

Written on 2026-12-20 from the official guidance pages listed at the end of each guide, read that
day. Design systems change: each guide says when it was last checked, and anything not checked
against a source is marked as such. Re-check a rule against its source before relying on it for a
release decision.
