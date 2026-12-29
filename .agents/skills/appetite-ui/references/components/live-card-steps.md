<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# LiveCardSteps (`LiveCardSteps`)

Figma: LiveCardSteps `18380:1138`. Source: `src/components/LiveCardSteps.tsx`.
`import { LiveCardSteps } from '@appetite-ui/react-native';`

LiveCardSteps shows a live value with three stages: done, current and next.

## Figma property → prop

Color → `color` ('brand' default); Style → `variant` ('surface' default); Icon → `icon` (an icon name, default utensils); Label → `label`; Trailing → `trailing`; Show trailing → `showTrailing` (true default); Value → `value` (changed characters roll in); Unit → `unit`; Context → `context` (announced when it changes); Step 1 → `step1`; Step 2 → `step2`; Step 3 → `step3`; **not in Figma:** `current` (0 to 2, default 1), `currentProgress` (0 to 1, default 0.6), `animated` (true default: entrance roll and draw, then 480 ms moves; false draws the rest state), `accessibilityLabel` (default: Label, Trailing), `style` (width, default 345), `testID`; one element, not interactive; motion M49; shared shell shared/LiveCard.tsx

## Usage

```tsx
import { LiveCardSteps } from '@appetite-ui/react-native';

<LiveCardSteps label="Sakura Ramen" trailing="Order 862" value="12" unit="min" context="Courier is 2 stops away" step1="Preparing" step2="On the way" step3="Delivered" current={1} />
```

Use Style Surface on a screen background, Tint to accent one card, and Plain inside sheets and lists that already have a
surface; Color switches the accent. Stages before `current` are full, the current one fills to `currentProgress`, the next ones are empty. It is 345 pt wide; set `width` in `style` for another width. For the Lock
Screen, use the iOS Live Activity.

**Do:** Use it for a process with exactly three named stages, like a delivery or a laundry cycle.

**Don't:** Use it for more than three stages or for a form wizard; use Progress Steps there.

SwiftUI (`AppetiteLiveCardSteps`):

```swift
AppetiteLiveCardSteps(label: "Sakura Ramen", trailing: "Order 862", value: "12", unit: "min", context: "Courier is 2 stops away",
                      step1: "Preparing", step2: "On the way", step3: "Delivered", current: 1)
```

Jetpack Compose (`AppetiteLiveCardSteps`):

```kotlin
AppetiteLiveCardSteps(
    label = "Sakura Ramen",
    trailing = "Order 862",
    value = "12",
    unit = "min",
    context = "Courier is 2 stops away",
    step1 = "Preparing",
    step2 = "On the way",
    step3 = "Delivered",
    current = 1,
)
```

Flutter (`LiveCardSteps`):

```dart
const LiveCardSteps(
label: 'Sakura Ramen',
trailing: 'Order 862',
value: '12',
unit: 'min',
context: 'Courier is 2 stops away',
step1: 'Preparing',
step2: 'On the way',
step3: 'Delivered',
current: 1,
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `step1` (required) | string |  | Figma Step 1: the first stage's name. |
| `step2` (required) | string |  | Figma Step 2. |
| `step3` (required) | string |  | Figma Step 3. |
| `current` | 0 \| 1 \| 2 | 1 | Not in Figma: the current stage, 0 to 2 (stages before it are done). Default 1, as Figma draws it. |
| `currentProgress` | number | 0.6 | Not in Figma: how far the current stage is, 0 to 1, as Figma draws it by default. |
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

Every property of Live Card / Steps 18380:1138 and the prop it maps to.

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
| Step 1, Step 2, Step 3 | `step1`, `step2`, `step3` |
| none in Figma (Figma draws step 2 at 0.6) | `current` (0 to 2, default 1), `currentProgress` (0 to 1, default 0.6) |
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
