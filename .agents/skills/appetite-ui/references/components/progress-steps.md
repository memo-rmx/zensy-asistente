<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Progress Steps (`ProgressSteps`)

Figma: Progress Steps `10058:246`. Source: `src/components/ProgressSteps.tsx`.
`import { ProgressSteps } from '@appetite-ui/react-native';`

Progress Steps shows where the user is in a short, fixed sequence, such as checkout or onboarding.

## Figma property → prop

Steps → `steps` (default 3); Current → `current` (1 based, default 1, clamped); also `accessibilityLabel` (required), `stepText` (spoken value, default "Step n of N"), `style`, `testID`

## Usage

```tsx
import { ProgressSteps } from '@appetite-ui/react-native';

<ProgressSteps steps={3} current={2} accessibilityLabel="Checkout progress" />
```

The row fills its parent's width; the connectors take what the markers leave. Steps before `current` show a check,
the current step a ring around its number, later steps a plain number. For a single value use Progress Bar.

**Do:** Use it for a short, fixed sequence of three to five steps, such as checkout, and say what progresses in its label.

**Don't:** Use it for more than five steps or for a single value; that is a Progress Bar.

SwiftUI (`AppetiteProgressSteps`):

```swift
AppetiteProgressSteps(steps: 3, current: 2, accessibilityLabel: "Checkout progress")
```

Jetpack Compose (`AppetiteProgressSteps`):

```kotlin
AppetiteProgressSteps("Checkout progress", steps = 3, current = 2)
```

Flutter (`ProgressSteps`):

```dart
const ProgressSteps(steps: 3, current: 2, accessibilityLabel: 'Checkout progress')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `steps` | number | 3 | Figma Steps: how many steps (Figma draws 3, 4 and 5; more than five belongs in a Progress Bar). Default 3. |
| `current` | number | 1 | Figma Current: the step the user is on, 1 based. Steps before it are done. Clamped to 1 ... steps. Default 1. |
| `accessibilityLabel` (required) | string |  | Required: what progresses, for screen readers ("Checkout progress"). The step is announced as the value. |
| `stepText` | (current: number, steps: number) => string | "Step <current> of <steps>" | Spoken value. Default "Step <current> of <steps>"; pass your own to localize it. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). The row fills its parent's width. |
| `testID` | string |  |  |

## Figma mapping

Every property of Progress Steps 10058:246 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Steps` 3, 4, 5 | `steps` (default 3) |
| `Current` 1 to 5 | `current` (1 based, default 1, clamped to 1 ... steps) |
| none in Figma | `accessibilityLabel` (required), `stepText`, `style`, `testID` |

## Platform

The same row on iOS and Material, as in the Figma component: 24 pt markers 8 pt apart, done in brand/base with a
check, current in bg/white-0 with a 2 pt brand/base ring, upcoming in bg/soft-100, joined by 2 pt connectors. Native
mode of the Platform Bridge changes nothing. In right to left the row mirrors, so step 1 sits on the right. It is not
interactive, so it has no touch target.

## Motion

When `current` changes, marker fills, the ring and the connectors crossfade (docs/motion.md M44,
state.color: 160 ms, motion/easing/standard); the check and the number swap at once. The same with Reduce Motion on:
nothing travels.

## Accessibility

One element with role `progressbar` and the value "Step 2 of 3" (min 1, max steps). The label is
required and says what progresses. Pass `stepText` to localize the value. State is never color alone:
done steps show a check, the current step a ring.
