<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Counter Input (`CounterInput`)

Figma: Counter Input `183:6004`. Source: `src/components/CounterInput.tsx`.
`import { CounterInput } from '@appetite-ui/react-native';`

Counter Input sets a small whole number, such as guests or portions, with minus and plus or by typing.

## Figma property → prop

State Placeholder / Filled → `value` undefined (shows `placeholder`) or a number, with `onValueChange`; State Focused → runtime; State Error → `error`; State Disabled → `disabled`; Optional → `optional`; Input Label + Text → `label`; Input Number → `value` (`placeholder` in State=Placeholder); Help + Help Text → `help`; Tooltip → `tooltip` + `onTooltipPress`; Compact Buttons → always shown, disabled at `min` / `max`; also `min`, `max`, `step`, `decrementLabel`, `incrementLabel`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { CounterInput } from '@appetite-ui/react-native';

const [guests, setGuests] = useState<number | undefined>(2);

<CounterInput label="Guests" min={1} max={12} value={guests} onValueChange={setGuests} help="Up to 12 guests" />
```

Minus and plus step by `step` and are disabled at `min` and `max`. Typing accepts digits only; the number is clamped to
`min` and `max` when the field is left or Return is pressed, and an empty entry keeps the value. Leave `value` undefined
for Figma's Placeholder state; either button then starts at `min`.

**Do:** Use it for a small whole-number quantity with a known minimum and maximum, such as guests or portions.

**Don't:** Use it for free-form numbers like a price or a phone number; use a Text Input with the number keyboard.

SwiftUI (`AppetiteCounterInput`):

```swift
AppetiteCounterInput(value: $guests, min: 1, max: 12, label: "Guests", help: "Up to 12 guests")
```

Jetpack Compose (`AppetiteCounterInput`):

```kotlin
AppetiteCounterInput(guests, { guests = it }, min = 1, max = 12, label = "Guests", help = "Up to 12 guests")
```

Flutter (`CounterInput`):

```dart
CounterInput(value: guests, onValueChange: (int v) => guests = v, min: 1, max: 12, label: 'Guests', help: 'Up to 12 guests')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | number \| undefined |  | The number (Figma Input Number in State=Filled). `undefined` is State=Placeholder. Controlled. |
| `onValueChange` (required) | (value: number) => void |  | Called with the next value, always a whole number within min and max. |
| `min` | number | 0 | Smallest value; the minus button is disabled at it. Not a Figma property. Default 0. |
| `max` | number | 99 | Largest value; the plus button is disabled at it. Not a Figma property. Default 99. |
| `step` | number | 1 | How much one press changes the value. Default 1. |
| `placeholder` | string |  | Figma Input Number in State=Placeholder (Figma shows "24"): the text shown while `value` is undefined. |
| `label` | string |  | Figma Input Label + Input Label Text. |
| `optional` | boolean | false | Figma Optional: shows "(Optional)" after the label. Default false. |
| `tooltip` | string |  | Figma Tooltip: shows the info icon at the end of the label row; the string is its screen reader label. |
| `onTooltipPress` | () => void |  | Called when the tooltip icon is pressed. |
| `help` | string |  | Figma Help + Help Text. |
| `error` | boolean | false | Figma State=Error: red stroke and help row. Write the error in `help`. Default false. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `decrementLabel` | string | "Decrease" | Screen reader label of the minus button. Default "Decrease". |
| `incrementLabel` | string | "Increase" | Screen reader label of the plus button. Default "Increase". |
| `accessibilityLabel` | string |  | Overrides the number's spoken label. Default: label, else "Number". |
| `style` | StyleProp<ViewStyle> |  | Layout of the whole stack (margins, width). |
| `testID` | string |  |  |

## Figma mapping

Every property of Counter Input 183:6004 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Placeholder, Filled | `value` undefined (shows `placeholder`) or a number |
| `State` Focused | runtime: focus on the number (brand stroke and focus ring) |
| `State` Error, Disabled | `error`, `disabled` |
| `Input Number` | `value`; in State=Placeholder `placeholder` |
| `Input Label` + `Input Label Text` | `label` |
| `Optional`, `Tooltip` | `optional`, `tooltip` + `onTooltipPress` |
| `Help` + `Help Text` | `help` |
| nested Compact Button 209:1779 (minus, plus) | always shown; disabled at `min` and `max` |
| none in Figma | `onValueChange`, `min`, `max`, `step`, `decrementLabel`, `incrementLabel`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same pill on iOS and Material, as in the Figma component: 56 pt tall, the 32 pt outline Compact Buttons at both
ends with a 44 pt (48 dp) touch area, and the number in the middle. The number grows with the system text size up to
Text Input's cap. In right to left the row mirrors, so minus stays at the start.

## Accessibility

The number is one adjustable element: swipe up or down (or use the increment and decrement actions) to change it.
Its hint names the minimum and the maximum, and a typed number outside them is clamped and announced. The minus and
plus buttons are their own buttons and are disabled at the limits. Error is the red stroke and the help text: write
the error in `help` so it is never color alone.
