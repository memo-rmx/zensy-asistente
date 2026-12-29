---
name: appetite-slop-linter
description: Audit a design or a code change against the Appetite UI system and report every value that drifted off-system. Use when asked to review, lint, audit, check or clean up a Figma selection, a screen, a component or frontend code for design-system compliance, or when the user says the output looks generic, inconsistent or AI-generated. Finds raw hex values, off-scale spacing and radii, hand-set type, detached instances, missing dark mode bindings, failing contrast, undersized touch targets, glass on content frames and wrong-platform patterns. Triggers on slop, AI slop, design lint, design system audit, off-system, token audit, design QA, inconsistent spacing, does this match the system.
license: Included with Appetite UI 2.6 under the Appetite UI License, https://www.appetiteui.com/license
---

# Appetite slop linter

Generated UI drifts. Seven shades of blue, spacing that follows no scale, a 14px radius next
to a 12px one, iOS patterns on Android. This skill finds the drift and names the fix.

## When to use this

Run it on a Figma selection, a screen, a component set, or a diff of frontend code, whenever
someone asks whether the work is on-system, or says the result looks generic.

Run it before a handoff, not after.

## Instructions

1. **Load the system first.** Read `tokens/tokens.md` or `tokens/tokens.json` from the
   Appetite pack. In Figma, list the local variable collections and text styles. You cannot
   lint against a system you have not read. If the tokens are unavailable, say so and stop.

2. **Walk the target.** In Figma, traverse the selection and every descendant. In code, read
   the changed files. Collect, for every node or declaration: fills, strokes, effects, corner
   radii, padding and gap, text properties, component instance status, and any variable or
   token binding.

3. **Apply the checks in section "Checks" below.** Every finding needs three things: where it
   is, what the value is, and which token replaces it. A finding with no replacement is not a
   finding, it is a complaint.

4. **Verify before you report.** Re-read the node or the line. A value bound to a variable
   that happens to resolve to a hex is not a raw hex. A one-off number inside a private
   building block prefixed `_` may be intentional. Never infer a frame's color mode from its
   position on the canvas: read `explicitVariableModes` up the ancestor chain.

5. **Compare against the token's own per-mode value, not against its twin.** A token can carry
   a different alpha in each mode by design. `state/faded/lighter-50` is opaque in Light and
   16 percent in Dark, and Figma bakes that into paint opacity. Two twins that differ there
   are correct, not drifted.

6. **Group by severity, sort by count.** Report the rule that fires most first: fixing one
   rule usually fixes many nodes.

7. **Offer the fix, do not apply it.** Unless the user explicitly asks you to fix, report only.
   When they do ask, fix in order: bindings first, then geometry, then type, then structure.

## Checks

### Blocking. Ship-stopping defects.

| ID | Rule | How to detect | Fix |
|---|---|---|---|
| `raw-color` | A fill, stroke or effect color with no variable binding | `boundVariables` missing on the paint, or a literal hex, rgb or named color in code | Bind the nearest semantic token. Report the delta if it is not exact. |
| `no-dark-mode` | A node that will not change between Light and Dark | Bound to a Foundations primitive, or to a static token where a semantic one is meant, or unbound | Rebind to a `Color Tokens` entry. |
| `contrast-fail` | Text or an icon below 4.5:1, or below 3:1 at 24px or 18.66px bold | Compute WCAG 2.1 on the resolved pair in both modes | Use the tinted pattern, or step the background. |
| `wrong-on-color` | White text on a `state/*/base-500` fill other than information and feature | Match the token pair. Error measures 3.81:1, faded 3.26:1, the rest less | Background `state/x/lighter-50`, text `state/x/dark-950`. |
| `touch-target` | Interactive node smaller than 44 by 44, or 48 on Android | Measure the hit area, not the glyph | Grow the target, keep the glyph. |
| `vendor-baseline-bound` | A component bound to `platform/ios/*` or `platform/m3/*` | Read the bound variable's collection path | Rebind to the Appetite semantic token. Those baselines exist for Native mode only. |

### Major. Visible inconsistency.

| ID | Rule | How to detect | Fix |
|---|---|---|---|
| `off-scale-space` | Padding, gap or margin not on the 4pt scale | Value not in the spacing set | Round to the nearest step and say which. |
| `off-scale-radius` | Corner radius not in the radius scale | Value not in `{0,2,4,8,12,16,24,32,40,48,9999}` | Snap to the nearest. Flag 9999 written as 999 or 1000. |
| `non-concentric-corner` | A shape inset inside a rounded shape whose radius is not outer minus inset | Compare the child radius with parent radius minus inset | Set the inner radius to the difference. |
| `hand-set-type` | Text with a font size, weight, line height or tracking set outside the twenty text styles | `textStyleId` empty, or literal font properties in code | Apply the matching text style. |
| `wrong-weight` | A weight other than 400 or 600, or 500 outside the `3xl` to `6xl` headlines | Read the weight and the step | Apply the text style for that step. |
| `wrong-family` | A family other than Inter for `xs` to `xl` and Inter Display for `2xl` to `6xl` | Read the family against `typography/fontFamily/Body` and `Heading` | Apply the text style. `typography/fontFamily/System` belongs to platform mirrors only. |
| `pressed-brand-dark` | A brand filled control pressed to `brand/dark` | Read the Pressed fill | `brand/pressed`, darker than `brand/base` in both modes. |
| `focus-on-hit-area` | `focusRing/*` applied to a hit-area frame instead of the control shape | Compare the node bounds with the visible shape | Move the effect to the shape. |
| `glass-on-content` | A `liquidGlass/*` effect style on a frame that holds content | The node with the style has visible children | Put the style on an empty background layer behind the content. |
| `opaque-canvas-in-sheet` | A grouped canvas or list painting an opaque fill inside a glass sheet | Walk up for a glass ancestor | Clear the canvas fill, step the row group up one surface. |
| `detached` | A node that duplicates a library component instead of instancing it | Compare structure and naming against the library | Replace with an instance. If a property is missing, report the missing property. |
| `off-scale-icon` | Icon frame not 16, 20, 24 or 32 (96 for a display mark), or a stroke weight off the size scale | Measure | Resize, and set the stroke from the size: 2 at 22 and 24, 1.75 at 18 and 20, 1.5 or 1.33 at 16, 1.17 to 1.25 at 12 and 14, 2.25 at 28 to 34, 2.5 at 36 and up. |

### Minor. Handoff quality.

| ID | Rule | Fix |
|---|---|---|
| `default-name` | A layer named `Frame 12`, `Group 4`, `Rectangle 3`, `Div Block` | Name it after what it is. |
| `orphan-primitive` | A Foundations primitive applied directly to a node | Route through a semantic token. |
| `magic-number` | A repeated literal that appears three or more times | Promote it to a variable. |
| `motion-drift` | A duration, easing or spring not from the Motion collection | Use a preset, or a duration, easing or spring token. |
| `no-reduced-motion` | An animation with no Reduce Motion fallback | Add a cross-fade path. |
| `stale-description` | A variable description that names a source token it no longer aliases | Rewrite the description from the current value. |

### Platform. Pattern on the wrong platform.

| ID | Rule |
|---|---|
| `fab-on-ios` | A floating action button on an iOS screen. iOS puts the primary action in the toolbar or in content. |
| `snackbar-on-ios` | A Material snackbar with an action on iOS. Use a toast without an action. |
| `chevron-back-on-android` | A back chevron on Android where the system already provides back. |
| `shadow-on-ios-chrome` | A `dropShadow/*` style on iOS chrome. Liquid Glass carries its own lift. |
| `glass-on-material` | Liquid Glass on a Material surface. Material uses elevation. |
| `web-pattern` | Hover-only affordances, viewport units, or a breakpoint in a mobile file. |

## Output format

Report on canvas as a frame, or in chat as markdown. Same structure either way.

```
Appetite lint: Checkout flow, 3 frames, 214 nodes

BLOCKING            7
  raw-color         4   Buy button fill #155DFC on Checkout/CTA, 3 more
                        -> brand/base. Exact match, safe rebind.
  contrast-fail     2   "Saved" white on state/success/base-500, 2.28:1 Light
                        -> state/success/lighter-50 + state/success/dark-950
  touch-target      1   Close icon 32x32 on Checkout/Header
                        -> keep the 24 glyph, grow the target to 44

MAJOR              23
  off-scale-space  14   15, 18, 22, 30 in Checkout/Summary
                        -> spacing/4 (16), spacing/5 (20), spacing/6 (24), spacing/8 (32)
  hand-set-type     6   Inter 17/22 on four labels
                        -> base/default (16/24)
  detached          3   Button copies in Checkout/Actions
                        -> instance Button, Type=Brand, Style=Filled, Size=md

MINOR              41   default-name 38, magic-number 3

PLATFORM            1
  fab-on-ios        1   FAB on Checkout iOS variant
                        -> move the primary action to the bottom toolbar

Clean: 142 nodes fully bound. Dark mode resolves on every surface except the 4 raw-color hits.
```

Rules:

- Lead with the count, not with prose.
- Every line names the node or the file and line.
- Every line ends with the replacement token. No replacement, no finding.
- Close with what is clean. A lint report that only lists faults hides whether the file is
  5 percent or 95 percent on-system.

## What not to flag

- Country flags, brand icons and third-party marks. They must not be recolored.
- The GLASS effect parameters inside the `liquidGlass/*` styles, such as refraction, depth
  and dispersion. They are not colors.
- `static/static-black-1000` on a Dynamic Island, a notch or a punch-hole. A hardware cutout
  is pure black in both modes on purpose.
- Cover art and photography.
- Native platform metrics that have no Appetite equivalent, such as a 17pt system label or a
  13pt system radius inside a platform pattern. Flag them only if they leak into Appetite
  components.
- The native stroke weights on the Apple and Material mirror pages. Those glyphs belong to the
  operating system.
- Private building blocks prefixed `_`, unless the value also appears on a public component.
