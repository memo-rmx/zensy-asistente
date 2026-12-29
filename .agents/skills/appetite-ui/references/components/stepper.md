<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Stepper (`Stepper`)

Figma: Stepper `13325:110`. Source: `src/components/Stepper.tsx`.
`import { Stepper } from '@appetite-ui/react-native';`

Stepper changes a whole number by one: the quantity of a cart line, a guest count. It is controlled.

## Figma property → prop

Size → `size` ('sm' default, 'md'); State Default → free; State Min (minus Button disabled) → `value` at or below `min`; State Max (plus Button disabled) → `value` at or above `max`; Value → `value` (a number, controlled) + `onValueChange`; nested Buttons (Neutral Outline icon-only, minus and plus) → the library Button, `decrementLabel`, `incrementLabel`; also `accessibilityLabel` (required), `style`, `testID`

## Usage

```tsx
import { Stepper } from '@appetite-ui/react-native';

const [quantity, setQuantity] = useState(2);
<Stepper value={quantity} onValueChange={setQuantity} min={1} max={9} accessibilityLabel="Quantity of Shoyu ramen" />
<Stepper size="md" value={guests} onValueChange={setGuests} accessibilityLabel="Guests" />
```

Pressing minus at `min` or plus at `max` does nothing: that button is drawn disabled, which is Figma's State Min and State Max.

**Do:** Change a small whole number by one, such as a quantity.

**Don't:** Use it for large ranges; that is a Slider.

SwiftUI (`AppetiteStepper`):

```swift
AppetiteStepper(value: guests, accessibilityLabel: "Guests") { guests = $0 }
```

Jetpack Compose (`AppetiteStepper`):

```kotlin
AppetiteStepper(value = guests, onValueChange = { guests = it }, accessibilityLabel = "Guests")
```

Flutter (`AppetiteStepper`):

```dart
AppetiteStepper(value: guests, accessibilityLabel: 'Guests', onValueChange: (int n) => guests = n)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | number |  | Figma Value (text property), as a number. Controlled. |
| `onValueChange` (required) | (value: number) => void |  | Called with the next value when the user presses minus or plus (or uses the accessibility actions). |
| `min` | number | 1 | Figma State=Min: the minus button is disabled when `value` reaches it. Not a Figma property (Figma draws the state, code needs the bound). Default 1. |
| `max` | number | 9 | Figma State=Max: the plus button is disabled when `value` reaches it. Not a Figma property. Default 9. |
| `size` | 'sm' \| 'md' | "sm" | Figma Size. Default "sm" (the Figma default). |
| `accessibilityLabel` (required) | string |  | Required: names what the number counts for screen readers, for example "Quantity of Shoyu ramen". |
| `decrementLabel` | string | "Remove one" | Screen reader label of the minus button. Default "Remove one". |
| `incrementLabel` | string | "Add one" | Screen reader label of the plus button. Default "Add one". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Stepper 13325:110 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` sm \| md | `size` 'sm' \| 'md' (default 'sm') |
| `State` Default | both bounds free |
| `State` Min (minus Button disabled) | `value` at or below `min` (default 1) |
| `State` Max (plus Button disabled) | `value` at or above `max` (default 9) |
| `Value` (text) | `value`, a number |
| nested Button, Neutral Outline, icon minus and plus | the library `Button`; `decrementLabel` and `incrementLabel` name them for screen readers |

Figma draws the Min and Max states but has no property for the bounds, so `min` and `max` are the only props that are not in Figma; the defaults 1 and 9 are code's. Figma's Value is text; code takes a number so the buttons can add and subtract. The row hugs its content like Figma's: 107 x 36 pt at Size sm and 123 x 44 pt at Size md with a one-digit value. React Native lays the digit 2 out 10 pt wide where Figma's text box is 11, so the value sits in a box at least 11 pt wide; a one-digit value gives Figma's row and the row keeps its width from 1 to 9. Figma draws only the value 2, so its box for the other digits is not verified.

## Platform

The same layout on iOS and Material. Each button is a library Button, so it shows Figma's Pressed fill on iOS and the Material state layer on Material, and its hit area grows to 44 pt (iOS) or 48 dp (Material) around the 36 pt Small button.

## Accessibility

The row is one adjustable element: a screen reader announces `accessibilityLabel` and the value with its range, and swiping up or down (or the increment and decrement actions) changes it within `min` and `max`. The two buttons stay pressable by touch, labelled "Remove one" and "Add one" by default.
