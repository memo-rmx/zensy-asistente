<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Spinner (`Spinner`)

Figma: Spinner `10056:156`. Source: `src/components/Spinner.tsx`.
`import { Spinner } from '@appetite-ui/react-native';`

Spinner shows that work is in progress when the wait has no measurable end: a network call, sign in, a sync.

## Figma property → prop

Size → `size` ('sm' default: 16, 20, 24, 32 pt); Frame → not a prop (the animation, one turn 1280 ms; `animated={false}` draws Frame 1); also `accessibilityLabel` (default "Loading"), `style`, `testID`

## Usage

```tsx
import { Spinner } from '@appetite-ui/react-native';

<Spinner size="base" accessibilityLabel="Loading messages" />

// A still frame, for example in a screenshot test:
<Spinner animated={false} />
```

Use it when the wait has no known end. For a known total use Progress Bar or Progress Ring, and never pair a Spinner
with a percentage. Inside a Button, use the Button's `loading` state instead.

**Do:** Show it while work with no known end runs, such as a network call or a sync, and say what loads in its label.

**Don't:** Pair it with a percentage; a known total is a Progress Bar or Progress Ring.

SwiftUI (`AppetiteSpinner`):

```swift
AppetiteSpinner(size: .base, accessibilityLabel: "Loading messages")
```

Jetpack Compose (`AppetiteSpinner`):

```kotlin
AppetiteSpinner(size = SpinnerSize.Base, accessibilityLabel = "Loading messages")
```

Flutter (`Spinner`):

```dart
const Spinner(size: SpinnerSize.base, accessibilityLabel: 'Loading messages')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `size` | 'sm' \| 'md' \| 'base' \| 'lg' | "sm" | Figma Size: sm 16, md 20, base 24, lg 32 pt. Default "sm". |
| `animated` | boolean | true | Turns the indicator (the Figma Frame 1 to 8 loop). Set false for the still Frame 1 (screenshots). Default true. |
| `accessibilityLabel` | string | "Loading" | Read by screen readers. Default "Loading"; say what loads ("Loading messages") and localize it. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignment). |
| `testID` | string |  |  |

## Figma mapping

Every property of Spinner 10056:156 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` sm, md, base, lg | `size` ('sm' default, as in Figma): 16, 20, 24, 32 pt |
| `Frame` 1 to 8 | not a prop: the animation. `animated={'{false}'}` draws Frame 1 |
| none in Figma | `animated` (default true), `accessibilityLabel` (default "Loading"), `style`, `testID` |

## Platform

The same ring on iOS and Material, as in the Figma component: a track in bg/soft-100 and a 270 degree arc in
brand/base with flat ends, 0.14 of the size thick. Figma's description names the system controls (ProgressView,
CircularProgressIndicator) as the native alternative; the kit draws its own so the look follows the brand. Native mode
of the Platform Bridge changes nothing (Figma binds no Bridge variable). Not interactive, so it has no touch target.

## Motion

The arc turns once every 1280 ms at a constant speed (motion/easing/linear): Figma's eight frames, each an 80 ms hold
plus an 80 ms move (docs/motion.md M43, the same turn as the Button's loading arc, M35). With Reduce Motion on it keeps
turning, like the system indicators, because the turn is the only sign that work goes on. Set
`animated={'{false}'}` for a still Frame 1.

## Accessibility

One element with role `progressbar`, busy while it turns, labelled "Loading" by default. Pass
`accessibilityLabel` to say what loads and to localize it. There is no value: the wait has no known end.
