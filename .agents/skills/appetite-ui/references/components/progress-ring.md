<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Progress Ring (`ProgressRing`)

Figma: Progress Ring `13265:392`. Source: `src/components/ProgressRing.tsx`.
`import { ProgressRing } from '@appetite-ui/react-native';`

Progress Ring shows how far something has got, such as an upload, a goal or a profile that is 75 percent complete.

## Figma property → prop

Value{0, 25, 50, 75, 100} → `value` (0 to 100, clamped; the label "N%" is built from it); Show label → `showLabel` (default true, as in Figma); also `accessibilityLabel` (required), `style`, `testID`

## Usage

```tsx
import { ProgressRing } from '@appetite-ui/react-native';

<ProgressRing value={75} accessibilityLabel="Profile completion" />

// The ring alone, without the percentage in the middle:
<ProgressRing value={uploaded} showLabel={false} accessibilityLabel="Upload progress" />
```

The ring is 48 pt square. Figma draws it at 0, 25, 50, 75 and 100; code takes any number from 0 to 100 and clamps
anything outside that range. The label shows the value rounded to a whole percent.

**Do:** Show a goal or a completion in a small space, in percent (0 to 100).

**Don't:** Draw your own ring with a stroke color.

SwiftUI (`AppetiteProgressRing`):

```swift
AppetiteProgressRing(value: 75, accessibilityLabel: "Daily goal")
```

Jetpack Compose (`AppetiteProgressRing`):

```kotlin
AppetiteProgressRing(value = 75f, accessibilityLabel = "Daily goal")
```

Flutter (`ProgressRing`):

```dart
const ProgressRing(value: 75, accessibilityLabel: 'Daily goal')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | number |  | Figma Value, as a number from 0 to 100 (Figma draws 0, 25, 50, 75 and 100; anything between works). Out of range values are clamped. |
| `showLabel` | boolean | true | Figma Show label: the percentage in the middle of the ring. Default true. |
| `accessibilityLabel` (required) | string |  | Required: what is progressing, for screen readers ("Upload progress"). The percentage is announced as the value. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignment). Size and colors come from the component and the theme. |
| `testID` | string |  |  |

## Figma mapping

Every property of Progress Ring 13265:392 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Value` 0, 25, 50, 75, 100 | `value` (a number from 0 to 100) |
| `Show label` | `showLabel` (default true, as in Figma) |
| none in Figma | `accessibilityLabel` (required), `style`, `testID` |

The label text ("25%") is not a Figma property: it is the value, so code builds it from `value`. At
Value 0 Figma hides the indicator arc, and so does code, because a round cap on an arc of zero length would draw a
dot.

## Platform

The same visuals on iOS and Material, as in the Figma component: a 40 pt circle with a 4 pt stroke, round caps, the
indicator starting at 12 o'clock and running clockwise. The ring is not interactive, so it has no touch target. The
label does not scale with the system font size, because the ring has a fixed size and a larger label would not fit
inside it; a screen reader announces the value through `accessibilityValue`.

## Motion

When `value` changes, the indicator sweeps to the new value in 320 ms
(`motion/duration/slow`) with `motion/easing/emphasized`, the transition Figma's prototype
uses between the Value variants (smart animate, custom curve 0.05, 0.7, 0.1, 1). The first render is never
animated, so a ring that mounts at 75 is drawn at 75 at once; this is also how parity screenshots get a still
frame. With Reduce Motion on in the system settings, the indicator jumps to the new value.

## Accessibility

One element with role `progressbar` and `accessibilityValue` of
`{'{ min: 0, max: 100, now, text: "25%" }'}`. The visible text is only the number, so
`accessibilityLabel` is required: say what is progressing, for example "Upload progress". The ring takes
no touches, so no hit area applies.
