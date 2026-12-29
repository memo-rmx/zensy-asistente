<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# LiveCardRoute (`LiveCardRoute`)

Figma: LiveCardRoute `18380:1364`. Source: `src/components/LiveCardRoute.tsx`.
`import { LiveCardRoute } from '@appetite-ui/react-native';`

LiveCardRoute shows a live value with a route arc between two places and a marker at the current position.

## Figma property → prop

Color → `color` ('brand' default); Style → `variant` ('surface' default); Icon → `icon` (an icon name, default plane); Label → `label`; Trailing → `trailing`; Show trailing → `showTrailing` (true default); Value → `value` (changed characters roll in); Unit → `unit`; Context → `context` (announced when it changes); From → `from`; To → `to`; **not in Figma:** `progress` (0 to 1, default 0.62 as Figma draws it), `animated` (true default: entrance roll and draw, then 480 ms moves; false draws the rest state), `accessibilityLabel` (default: Label, Trailing), `style` (width, default 345), `testID`; one element, not interactive; motion M49; shared shell shared/LiveCard.tsx

## Usage

```tsx
import { LiveCardRoute } from '@appetite-ui/react-native';

<LiveCardRoute label="Flight to Lisbon" trailing="SK 214" value="2:45" unit="h left" context="Lands 11:40 PM at gate B12" from="PRG" to="LIS" progress={0.62} />
```

Use Style Surface on a screen background, Tint to accent one card, and Plain inside sheets and lists that already have a
surface; Color switches the accent. The arc stretches between the two place codes; `progress` (0 to 1) moves the marker along it. It is 345 pt wide; set `width` in `style` for another width. For the Lock
Screen, use the iOS Live Activity.

**Do:** Use it for flights, rides and deliveries when there is no map on screen, with short place codes.

**Don't:** Use it next to a map that already shows the route.

SwiftUI (`AppetiteLiveCardRoute`):

```swift
AppetiteLiveCardRoute(label: "Flight to Lisbon", trailing: "SK 214", value: "2:45", unit: "h left",
                      context: "Lands 11:40 PM at gate B12", from: "PRG", to: "LIS", progress: 0.62)
```

Jetpack Compose (`AppetiteLiveCardRoute`):

```kotlin
AppetiteLiveCardRoute(label = "Flight to Lisbon", trailing = "SK 214", value = "2:45", unit = "h left", context = "Lands 11:40 PM at gate B12", from = "PRG", to = "LIS", progress = 0.62f)
```

Flutter (`LiveCardRoute`):

```dart
const LiveCardRoute(label: 'Flight to Lisbon', trailing: 'SK 214', value: '2:45', unit: 'h left', context: 'Lands 11:40 PM at gate B12', from: 'PRG', to: 'LIS', progress: 0.62)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `from` (required) | string |  | Figma From: the start place code ("PRG"). |
| `to` (required) | string |  | Figma To: the destination code ("LIS"). |
| `progress` | number | 0.62 | Not in Figma: how far along the route, 0 to 1, as Figma draws it by default. |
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

Every property of Live Card / Route 18380:1364 and the prop it maps to.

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
| From, To | `from`, `to` |
| none in Figma (Figma draws 0.62) | `progress` (0 to 1, default 0.62) |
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
