# M3 Expressive motion & responsive pass

Reviewed against the `google-m3-expressive` guidance (spatial vs effects springs,
the 10-step shape scale, emphasized type) and the motion language on
designbookmark.com/motion — springy press feedback, containers that grow out of
their trigger, staggered reveals, shared-element feel.

M3E's own rule is the filter: motion must guide attention, and a product gets one
or two hero moments. So the tactile parts were adopted; the decorative ones were
not (no perpetual float, no colour overshoot, no bounce on every element).

## What was actually broken

| # | Issue | Why it mattered |
|---|---|---|
| 1 | The first visit to a screen never animated. `renderScreen()` added `screen-enter-from-*` and then `screen-active` before the browser resolved the start style, so both collapsed into one frame. | Every first navigation was an instant cut. Only revisits looked animated. |
| 2 | One `cubic-bezier(0.34, 1.4, 0.64, 1)` was used as "spring" for transforms **and** colour/opacity. | Colour overshot and different properties settled at different times, so presses and sheets felt unrelated. |
| 3 | `present()` removed a dialog after a fixed 220 ms while its transform ran 300 ms. | The close animation was cut off mid-flight. |
| 4 | Dialogs scaled from their own centre. | They felt detached from the button that opened them. |
| 5 | `.switch-thumb` animated `left` and `width`. | Layout on every frame of every toggle. |
| 6 | `.screen` carried `will-change: transform, opacity` permanently. | Up to six compositor layers kept alive for the whole session. |
| 7 | No width or height breakpoints; the surface was fixed at 412 px. | Tablets and landscape got a narrow phone column with no adaptation. |
| 8 | The app-bar scroll handler wrote `data-scrolled` on every scroll event. | Style invalidation on every frame while scrolling. |
| 9 | The role screen rewrote the count chip's text on every upload chunk. | Layout work hundreds of times per large font upload. |

## Motion tokens

Every transform uses a spring; colour and opacity use critically damped effects
springs (no overshoot). Curves are damped-spring samples emitted as CSS
`linear()` with a `cubic-bezier` fallback under `@supports`. Damping/stiffness are
**design decisions** — M3 publishes the spatial/effects split and the speed tiers,
not a web curve table.

| Token | Damping / speed | Duration | Used for |
|---|---|---|---|
| `spring-fast-spatial` | ζ≈0.62, ~8% overshoot | 300 ms | press feedback, nav indicator, switch thumb |
| `spring-default-spatial` | ζ≈0.70, ~5% overshoot | 500 ms | screen push, dialog, sheet, FAB, snackbar |
| `spring-slow-spatial` | ζ≈0.78, ~3% overshoot | 680 ms | reserved for full-screen/hero transitions |
| `spring-fast-effects` | ζ=1.0, no overshoot | 260 ms | scrim, opacity, colour state changes |
| `spring-default-effects` | ζ=1.0, no overshoot | 340 ms | larger fades |
| `emphasized-accelerate` | M3 legacy curve | 300 ms | outgoing screen (exits must feel quick) |

Shapes were aligned to the 10-step M3E scale: `xl` corrected 24 → 20 dp, `4xl`
(48 dp) added.

## Component changes

| Component | Change |
|---|---|
| Screen push | Starts reliably (style flush), 500 ms default spatial in, 300 ms accelerate out, 18% parallax instead of 24%, `will-change` only while transitioning. |
| Dialog | Grows from the trigger centre (`transform-origin` set from the focused element), 500 ms spatial in, 200 ms accelerate out, removal waits for `transitionend` with a 380 ms fallback. |
| Bottom sheet | 500 ms spatial in, 220 ms accelerate out; max height capped at `min(82vh, 720px)`. |
| FAB | 500 ms spatial + 260 ms effects, press scale keeps its own 300 ms tier. |
| Buttons / icon buttons / value chip / list rows | One shared press language: 0.96–0.985 scale on `spring-fast-spatial`, colour on effects; `touch-action: manipulation`. |
| Switch | Thumb is transform-only (translate + press stretch), track colour on effects. No layout animation. |
| Nav bar | Active pill scales in with `spring-fast-spatial`; `aria-current` is only written when it changes, so the animation is not restarted by refreshes. |
| Value chip | Value text rolls in (`value-tick`) when the number actually changes; unchanged values do not re-animate. |
| Entrance | Heroes, cards, list rows and chain rows rise 10 px with a 26 ms stagger, capped at 10 elements, `backwards` fill, class removed after 760 ms so it never fights press/drag transforms. |
| Reduced motion | All springs collapse to 1 ms, stagger and nav pop removed, indeterminate progress slowed rather than frozen. |

## Responsive layout

| Condition | Behaviour |
|---|---|
| `< 380 dp` | 12 dp gutters, headline 25/32, tighter section gap. |
| `380–599 dp` | 16 dp gutters, existing 412 dp reading width. |
| `≥ 600 dp` | 600 dp surface, 24 dp gutters, 560 dp content column, app-bar controls aligned to that column. |
| `≥ 840 dp` | 840 dp surface, 720 dp content column, app bar aligned. |
| `≤ 500 dp` tall, landscape | 56 dp app bar, 64 dp nav bar, reduced vertical gaps, sheet allowed 92vh. |

Dialogs use `min(340px, 100vw - 32px)`; sheets `min(100%, app-width)`.

## Performance rules applied

- Motion is transform/opacity only; no animated `left`, `width` or `box-shadow`.
- `will-change` only on `.screen-active` / `.screen-leave-*` and on overlays.
- Scroll-driven chrome updates are rAF-throttled.
- Upload progress no longer rewrites static labels (count chip guarded by value).
- `touch-action: manipulation` removes the double-tap-zoom delay on controls.
- Entrance animation uses `backwards` fill and self-removes, so it cannot pin a
  transform on rows that later need press/drag transforms.

## Verification

Device: OPPO PHY110, ColorOS 17 (API 37), module v2.5.3, Chromium WebView.

- Slow-motion run (durations ×20) captured the incoming screen mid-slide with the
  correct parallax and no doubled app bar — confirms the first-visit transition
  now runs.
- 600 dp (`wm size 1800x2376`) and landscape captures show the centred content
  column, aligned app bar and intact dialog.
- Dialog, font-detail dialog, add-font dialog, role screen and chain list
  inspected on-device.
- `prefers-reduced-motion` verified as `false` on the test device; the reduced
  branch is CSS-only and was reviewed statically.

Limitation: the companion APK is installed, but this device's KernelSU grant is
blocked by a ColorOS link-confirmation loop, so the in-app WebView path was not
exercised end-to-end; the same webroot was verified in the browser via the
module's localhost server.

## Recommended next (not done)

- Collapse the preview card on scroll (it occupies most of the first screen).
- Cap the value chip width; it currently stretches across the whole control row.
- Add drag-to-dismiss to the bottom sheet (scrim/back only today).
- Consider a real container transform from the FAB into the add sheet instead of
  only the shared `transform-origin`.
- Odometer roll for the font-count chip (the value chip already ticks).

## Packaging fix found during deployment

A Windows checkout turned `webroot/cgi-bin/exec` into CRLF, so its shebang became
`#!/system/bin/sh\r` and the localhost bridge answered 404 after an in-place
update. `.gitattributes` now pins LF for the CGI, `module.prop` and `data/*`,
and the deployed copy was normalised. This would have hit any Windows-built zip.
