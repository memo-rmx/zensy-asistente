<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# LiveCardRing (`LiveCardRing`)

Figma: LiveCardRing `18381:1518`. Source: `src/components/LiveCardRing.tsx`.
`import { LiveCardRing } from '@appetite-ui/react-native';`

LiveCardRing shows a live value with a ring that shows the share of a goal.

## Figma property → prop

Color → `color` ('brand' default); Style → `variant` ('surface' default); Icon → `icon` (an icon name, default footprints); Label → `label`; Trailing → `trailing`; Show trailing → `showTrailing` (true default); Value → `value` (changed characters roll in); Unit → `unit`; Context → `context` (announced when it changes); Percent → `percent` (0 to 100; the ring draws it and its label shows "N%"); **not in Figma:** `animated` (true default: entrance roll and draw, then 480 ms moves; false draws the rest state), `accessibilityLabel` (default: Label, Trailing), `style` (width, default 345), `testID`; one element, not interactive; motion M49; shared shell shared/LiveCard.tsx

## Usage

```tsx
import { LiveCardRing } from '@appetite-ui/react-native';

<LiveCardRing label="Steps" trailing="Today" value="7,842" unit="/ 10k" context="2,158 to go, about 20 min" percent={78} />
```

Use Style Surface on a screen background, Tint to accent one card, and Plain inside sheets and lists that already have a
surface; Color switches the accent. The 64 pt ring sits right of the texts; `percent` (0 to 100) draws it and fills its label. It is 345 pt wide; set `width` in `style` for another width. For the Lock
Screen, use the iOS Live Activity.

**Do:** Use it when the number needs its target next to it, like steps, water or savings.

**Don't:** Use it for a value without a goal; use LiveCardProgress or LiveCardBars there.

SwiftUI (`AppetiteLiveCardRing`):

```swift
AppetiteLiveCardRing(color: .success, label: "Steps", trailing: "Today", value: "7,842", unit: "/ 10k",
                     context: "2,158 to go", percent: 78)
```

Jetpack Compose (`AppetiteLiveCardRing`):

```kotlin
AppetiteLiveCardRing(color = LiveCardColor.Success, label = "Steps", trailing = "Today", value = "7,842", unit = "/ 10k", context = "2,158 to go", percent = 78f)
```

Flutter (`LiveCardRing`):

```dart
const LiveCardRing(color: LiveCardColor.success, label: 'Steps', trailing: 'Today', value: '7,842', unit: '/ 10k', context: '2,158 to go', percent: 78)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `percent` (required) | number |  | Figma Percent: the share of the goal, 0 to 100. The ring draws it and the center shows it as "N%". |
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

Every property of Live Card / Ring 18381:1518 and the prop it maps to.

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
| Percent ("78%") | `percent` (0 to 100; the ring draws it and the center shows "N%") |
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
