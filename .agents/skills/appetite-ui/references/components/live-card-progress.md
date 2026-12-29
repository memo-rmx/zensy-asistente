<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# LiveCardProgress (`LiveCardProgress`)

Figma: LiveCardProgress `18380:904`. Source: `src/components/LiveCardProgress.tsx`.
`import { LiveCardProgress } from '@appetite-ui/react-native';`

LiveCardProgress shows one value that changes within minutes, with a progress bar under it.

## Figma property → prop

Color → `color` ('brand' default); Style → `variant` ('surface' default); Icon → `icon` (an icon name, default timer); Label → `label`; Trailing → `trailing`; Show trailing → `showTrailing` (true default); Value → `value` (changed characters roll in); Unit → `unit`; Context → `context` (announced when it changes); **not in Figma:** `progress` (0 to 1, default 0.6 as Figma draws it), `animated` (true default: entrance roll and draw, then 480 ms moves; false draws the rest state), `accessibilityLabel` (default: Label, Trailing), `style` (width, default 345), `testID`; one element, not interactive; motion M49; shared shell shared/LiveCard.tsx

## Usage

```tsx
import { LiveCardProgress } from '@appetite-ui/react-native';

<LiveCardProgress label="Rest timer" trailing="Set 3 of 4" value="1:24" unit="left" context="Next up: bench press, 8 reps" progress={0.6} />
<LiveCardProgress color="success" variant="tint" label="Upload" value="64" unit="%" context="12 of 19 photos" progress={0.64} />
```

Use Style Surface on a screen background, Tint to accent one card, and Plain inside sheets and lists that already have a
surface; Color switches the accent. The bar is 6 pt with round ends; `progress` (0 to 1) sets its fill. It is 345 pt wide; set `width` in `style` for another width. For the Lock
Screen, use the iOS Live Activity.

**Do:** Use it for one value that changes within minutes, like a timer or an upload, and keep the value short.

**Don't:** Put several numbers in Value or update the Context text on every tick.

SwiftUI (`AppetiteLiveCardProgress`):

```swift
AppetiteLiveCardProgress(label: "Rest timer", trailing: "Set 3 of 4", value: "1:24", unit: "left",
                         context: "Next up: bench press, 8 reps", progress: 0.6)
```

Jetpack Compose (`AppetiteLiveCardProgress`):

```kotlin
AppetiteLiveCardProgress(label = "Rest timer", trailing = "Set 3 of 4", value = "1:24", unit = "left", context = "Next up: bench press, 8 reps", progress = 0.6f)
```

Flutter (`LiveCardProgress`):

```dart
const LiveCardProgress(label: 'Rest timer', trailing: 'Set 3 of 4', value: '1:24', unit: 'left', context: 'Next up: bench press, 8 reps', progress: 0.6)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `progress` | number | 0.6 | Not in Figma: the filled share of the bar, 0 to 1, as Figma draws it by default. |
| `color` | 'brand' \| 'success' \| 'warning' \| 'feature' | "brand" | Figma Color: the accent of the icon and the visual. Default "brand". |
| `variant` | 'surface' \| 'tint' \| 'plain' | "surface" | Figma Style: "surface" on a screen background, "tint" to accent one card, "plain" inside a sheet or list. Default "surface". |
| `icon` | IconName |  | Figma Icon (instance swap): an icon name from the registry. Each card defaults to Figma's icon. |
| `label` (required) | string |  | Figma Label. |
| `trailing` | string |  | Figma Trailing, right of the label. |
| `showTrailing` | boolean | true | Figma Show trailing. Default true. |
| `value` (required) | string |  | Figma Value: the number that changes, as shown ("1:24"). Changed characters roll in. |
| `unit` | string |  | Figma Unit, after the value. |
| `context` | string |  | Figma Context, under the value. Announced to VoiceOver / TalkBack when it changes. |
| `animated` | boolean | true | Plays the entrance (roll and draw) on mount and moves to new values. false draws the rest state. Default true. |
| `accessibilityLabel` | string |  | Overrides the spoken label. Default: label and trailing. |
| `style` | StyleProp<ViewStyle> |  | Layout (margins, width). 345 pt wide as in Figma. |
| `testID` | string |  |  |

## Figma mapping

Every property of Live Card / Progress 18380:904 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| Color (Brand, Success, Warning, Feature) | `color` ('brand' default) |
| Style (Surface, Tint, Plain) | `variant` ('surface' default) |
| Icon (instance swap) | `icon` (an icon name) |
| Label | `label` |
| Trailing, Show trailing | `trailing`, `showTrailing` (true default) |
| Value | `value` |
| Unit | `unit` |
| Context | `context` |
| none in Figma (Figma draws 0.6) | `progress` (0 to 1, default 0.6) |
| none in Figma | `animated`, `accessibilityLabel`, `style`, `testID` |

## Motion

On mount the value rolls in per character, right to left, and the visual draws (docs/motion.md M49, Figma's
timeline). When `value` changes only the changed characters roll; a new fraction moves there in 480 ms. With Reduce
Motion on, or `animated={false}`, everything stands at rest at once.

## Platform

The same on iOS and Material: an in-app card, drawn from tokens. On the Lock Screen and in the Dynamic Island use the
iOS Live Activity (ActivityKit); on Android a live notification. Not interactive: wrap it in a pressable to open details.

## Accessibility

One element: the label is Label and Trailing, the value is Value, Unit, the visual's state and Context. A ticking
value is not announced; when Context (or the current stage) changes, it is announced once, politely.
