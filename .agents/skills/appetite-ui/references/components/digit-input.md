<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Digit Input (`DigitInput`)

Figma: Digit Input `179:5380`. Source: `src/components/DigitInput.tsx`.
`import { DigitInput } from '@appetite-ui/react-native';`

Digit Input takes a short one-time code or PIN, one digit per cell.

## Figma property → prop

State Default / Filled → per cell from `value` + `onValueChange`; State Focused → runtime (the next empty cell); State Error → `error`; State Disabled → `disabled`; the digit → the cell's digit of `value`; also `length` (required), `onComplete`, `help`, `accessibilityLabel` (required), `autoFocus`, `style`, `testID`

## Usage

```tsx
import { DigitInput } from '@appetite-ui/react-native';

const [code, setCode] = useState('');

<DigitInput length={6} value={code} onValueChange={setCode} onComplete={verify} accessibilityLabel="Verification code" />
```

The cells sit over one text field: typing, paste and the system's one-time-code suggestion fill them in order, and
Backspace clears the last digit. Only digits are kept, up to `length`; `onComplete` fires when the last cell is filled.
The cells shrink below 64 pt when the row does not fit, and the digits stay left to right in right-to-left layouts.

**Do:** Use it for a short one-time code or PIN, with the code length the server sends.

**Don't:** Use it for a password or for codes longer than eight characters; a Text Input is easier to correct.

SwiftUI (`AppetiteDigitInput`):

```swift
AppetiteDigitInput(length: 6, value: $code, accessibilityLabel: "Verification code") { entered in print(entered) }
```

Jetpack Compose (`AppetiteDigitInput`):

```kotlin
AppetiteDigitInput(6, code, { code = it }, "Verification code", onComplete = { entered -> println(entered) })
```

Flutter (`DigitInput`):

```dart
DigitInput(length: 6, value: code, onValueChange: (String v) => code = v, accessibilityLabel: 'Verification code', onComplete: print)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `length` (required) | number |  | Number of cells (the code length). Not a Figma property: Figma draws one cell. |
| `value` (required) | string |  | The digits entered, at most `length`. Controlled. |
| `onValueChange` (required) | (value: string) => void |  | Called with the digits after typing, paste, autofill or Backspace. |
| `onComplete` | (value: string) => void |  | Called with the code when the last cell is filled. |
| `error` | boolean | false | Figma State=Error on every cell. Write the error in `help`. Default false. |
| `disabled` | boolean | false | Figma State=Disabled on every cell. Default false. |
| `help` | string |  | Text under the cells (the error or a hint), drawn as the field help row. Not in Figma's Digit Input. |
| `accessibilityLabel` (required) | string |  | Required: what the code is, for screen readers, for example "Verification code". |
| `autoFocus` | boolean | false | Focuses the field on mount (the code screen usually opens with the keyboard up). Default false. |
| `style` | StyleProp<ViewStyle> |  | Layout of the whole row (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Digit Input 179:5380 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Default, Filled | per cell, from `value` |
| `State` Focused | runtime: the next empty cell while the field has focus |
| `State` Error, Disabled | `error`, `disabled` (every cell) |
| the digit text | the cell's digit of `value` |
| none in Figma | `length`, `onValueChange`, `onComplete`, `help`, `accessibilityLabel`, `autoFocus`, `style`, `testID` |

## Platform

The same cells on iOS and Material: 64 pt squares with the xl radius, 8 pt apart. The field asks for the number pad
and offers one-time-code autofill (iOS `oneTimeCode`, Android `sms-otp`). The digit grows with the system text size up
to Text Input's cap; the row keeps its left-to-right order in right-to-left layouts.

## Accessibility

Screen readers find one text field, labelled with `accessibilityLabel`, whose value reads the digits entered and how
many of the total ("2 4, 2 of 6 digits"); the cells are not separate stops. Error is the red stroke and the `help`
text: write the error in `help` so it is never color alone.
