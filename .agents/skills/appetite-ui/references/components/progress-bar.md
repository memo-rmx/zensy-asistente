<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Progress Bar (`ProgressBar`)

Figma: Progress Bar `10056:167`. Source: `src/components/ProgressBar.tsx`.
`import { ProgressBar } from '@appetite-ui/react-native';`

Progress Bar shows how far a task has got, such as an upload, a download or a step of onboarding.

## Figma property → prop

Value{0, 25, 50, 75, 100} → `value` (a number from 0 to 100, clamped; not a prop list); required `accessibilityLabel`; also `style`, `testID`

## Usage

```tsx
import { ProgressBar } from '@appetite-ui/react-native';

<ProgressBar value={uploaded} accessibilityLabel="Upload" />

// Figma draws the bar 320 pt wide; the bar fills its parent, so give it that width to match:
<ProgressBar value={75} accessibilityLabel="Profile completion" style={{ width: 320 }} />
```

Figma's Value variants (0, 25, 50, 75, 100) are not a list of options: pass any number from 0 to 100 as
`value`. A number outside the range is clamped, and NaN counts as 0.

When `value` changes after the first render, the fill grows or shrinks to it
(`motion/duration/slow`, `motion/easing/emphasized`); with Reduce Motion on it jumps.

**Do:** Show the progress of a task with a known end, in percent (0 to 100).

**Don't:** Use it for an unknown duration; a Button in loading state shows that.

SwiftUI (`AppetiteProgressBar`):

```swift
AppetiteProgressBar(value: 60, accessibilityLabel: "Upload progress")
```

Jetpack Compose (`AppetiteProgressBar`):

```kotlin
AppetiteProgressBar(value = 60f, accessibilityLabel = "Upload progress")
```

Flutter (`ProgressBar`):

```dart
const ProgressBar(value: 60, accessibilityLabel: 'Upload progress')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | number |  | Figma Value (0, 25, 50, 75, 100), as any number from 0 to 100. Values outside the range are clamped, NaN counts as 0. |
| `accessibilityLabel` (required) | string |  | Required: the bar has no visible text. Say what is progressing ("Upload"), not the number. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). Colors come from the theme. |
| `testID` | string |  |  |

## Figma mapping

Every property of Progress Bar 10056:167 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Value` 0, 25, 50, 75, 100 | not a prop list: it is `value`, a number from 0 to 100 |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

The component has one property in Figma. The track is 8 pt high with a full radius in `bg/soft-100`;
the indicator has the same height and radius in `brand/base`, from the left edge to
`value` percent of the track. Figma draws the indicator 0.01 pt wide at Value 0; code draws no
indicator at 0. Figma has no Disabled, Error or Loading state, no label and no value text, so code has none.

## Platform

The same visuals on iOS and Material, as in the Figma component (it has no platform values). The bar takes no
touches, so there is no hit area, press state or focus ring. Colors follow the light and dark scheme through the
tokens.

## Accessibility

The bar is one element with role `progressbar` and `accessibilityValue` of
`{'{ min: 0, max: 100, now }'}`, where `now` is the clamped value. It has no visible text, so
`accessibilityLabel` is required: say what is progressing ("Upload"), not the number, which the screen
reader reads from the value.
