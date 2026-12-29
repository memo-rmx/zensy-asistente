<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# LiveCardBars (`LiveCardBars`)

Figma: LiveCardBars `18381:1944`. Source: `src/components/LiveCardBars.tsx`.
`import { LiveCardBars } from '@appetite-ui/react-native';`

LiveCardBars shows a live value with a 7 day bar chart under it and one highlighted day.

## Figma property → prop

Color → `color` ('brand' default); Style → `variant` ('surface' default); Icon → `icon` (an icon name, default flame); Label → `label`; Trailing → `trailing`; Show trailing → `showTrailing` (true default); Value → `value` (changed characters roll in); Unit → `unit`; Context → `context` (announced when it changes); **not in Figma:** `values` (7 numbers, default Figma's bars 25, 34, 40, 28, 56, 19, 15), `highlight` (0 to 6, default the largest), `days` (default M T W T F S S), `animated` (true default: entrance roll and draw, then 480 ms moves; false draws the rest state), `accessibilityLabel` (default: Label, Trailing), `style` (width, default 345), `testID`; one element, not interactive; motion M49; shared shell shared/LiveCard.tsx

## Usage

```tsx
import { LiveCardBars } from '@appetite-ui/react-native';

<LiveCardBars label="Active minutes" trailing="This week" value="382" unit="min" context="Best day Friday, 114 min" values={[25, 34, 40, 28, 56, 19, 15]} />
```

Use Style Surface on a screen background, Tint to accent one card, and Plain inside sheets and lists that already have a
surface; Color switches the accent. Bars are drawn relative to the largest value; the highlighted one takes the accent. It is 345 pt wide; set `width` in `style` for another width. For the Lock
Screen, use the iOS Live Activity.

**Do:** Use it for weekly activity, spending or screen time, with the highlighted day named in Context.

**Don't:** Use it for more or fewer than 7 bars; use Chart / Bar for other series.

SwiftUI (`AppetiteLiveCardBars`):

```swift
AppetiteLiveCardBars(variant: .tint, label: "Active minutes", trailing: "This week", value: "382", unit: "min",
                     context: "Best day Friday, 114 min")
```

Jetpack Compose (`AppetiteLiveCardBars`):

```kotlin
AppetiteLiveCardBars(variant = LiveCardVariant.Tint, label = "Active minutes", trailing = "This week", value = "382", unit = "min", context = "Best day Friday, 114 min")
```

Flutter (`LiveCardBars`):

```dart
const LiveCardBars(variant: LiveCardVariant.tint, label: 'Active minutes', trailing: 'This week', value: '382', unit: 'min', context: 'Best day Friday, 114 min')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `values` | readonly number[] | Figma's | Not in Figma as a property: the 7 bar values (any unit; drawn relative to the largest). Default Figma's bars. |
| `highlight` | number | the | Not in Figma as a property: the highlighted bar, 0 to 6. Default the largest value. |
| `days` | readonly string[] | M | Not in Figma as a property: the 7 day labels. Default M, T, W, T, F, S, S. |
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

Every property of Live Card / Bars 18381:1944 and the prop it maps to.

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
| none in Figma (Figma draws 7 sample bars, Friday highlighted) | `values` (7 numbers, default Figma's bars), `highlight` (0 to 6, default the largest), `days` (default M T W T F S S) |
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
