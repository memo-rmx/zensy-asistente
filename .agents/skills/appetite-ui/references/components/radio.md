<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Radio (`Radio`)

Figma: Radio `211:4275`. Source: `src/components/Radio.tsx`.
`import { Radio } from '@appetite-ui/react-native';`

Radio picks one option of a group. Like the Figma component it has no label of its own.

## Figma property → prop

Active → `checked` (+ `onCheckedChange`); State Pressed, Focused → runtime; State Disabled → `disabled`; State Error → `error`; required `accessibilityLabel`

## Usage

```tsx
import { Radio } from '@appetite-ui/react-native';

const [plan, setPlan] = useState('monthly');
<Radio checked={plan === 'monthly'} onCheckedChange={() => setPlan('monthly')} accessibilityLabel="Monthly" />
<Radio checked={plan === 'yearly'} onCheckedChange={() => setPlan('yearly')} accessibilityLabel="Yearly" />
```

**Do:** Group two or more radios for one choice, each with visible text or an accessibility label.

**Don't:** Use a single Radio as an on and off switch; that is a Checkbox or Toggle.

SwiftUI (`AppetiteRadio`):

```swift
AppetiteRadio(checked: payment == "card", accessibilityLabel: "Pay by card") { if $0 { payment = "card" } }
```

Jetpack Compose (`AppetiteRadio`):

```kotlin
AppetiteRadio(checked = payment == "card", onCheckedChange = { payment = "card" }, accessibilityLabel = "Pay by card")
```

Flutter (`AppetiteRadio`):

```dart
AppetiteRadio(checked: payment == 'card', accessibilityLabel: 'Pay by card', onCheckedChange: (bool on) => payment = 'card')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `checked` (required) | boolean |  | Figma Active. Controlled. |
| `onCheckedChange` (required) | (checked: boolean) => void |  | Called with true when the user selects this radio. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `error` | boolean | false | Figma State=Error (2.6). Default false. Ignored while disabled. |
| `accessibilityLabel` (required) | string |  | Required: the radio has no visible text of its own. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Radio 211:4275 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Active` True \| False | `checked` (+ `onCheckedChange`, called with true) |
| `State` Default, Pressed, Focused | runtime (press, keyboard focus) |
| `State` Disabled | `disabled` |
| `State` Error (2.6) | `error` (Disabled wins) |

Grouping is yours: keep the selected value in state and pass checked to each radio, or use List rows with trailing radio.

## Platform

The same on iOS and Material, as in the Figma component. Hit area 44 pt, grown to 48 dp on Android.

`Platform behaviour.` Selecting it plays toggle feedback: the iOS selection haptic, Android Toggle_On from API 34 (Context_Click from API 23 to 33, nothing below). Pressing the radio that is already on plays nothing. A List row with `trailing="radio"` plays it when the row is pressed. Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

Role radio with `checked` and `disabled` state. `accessibilityLabel` is required; a List row with trailing radio labels it with the row text.
