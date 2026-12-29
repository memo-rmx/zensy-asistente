<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Toggle (`Toggle`)

Figma: Toggle `216:449`. Source: `src/components/Toggle.tsx`.
`import { Toggle } from '@appetite-ui/react-native';`

Toggle turns one setting on or off and takes effect at once.

## Figma property → prop

Active → `checked` (+ `onCheckedChange`); State Pressed, Focused → runtime; State Disabled → `disabled`; State Error → `error`; required `accessibilityLabel`

## Usage

```tsx
import { Toggle } from '@appetite-ui/react-native';

const [dark, setDark] = useState(false);
<Toggle checked={dark} onCheckedChange={setDark} accessibilityLabel="Dark mode" />
```

**Do:** Turn a setting on or off that takes effect at once, with visible text or a label.

**Don't:** Use it for a choice that needs a Save button; that is a Checkbox.

SwiftUI (`AppetiteToggle`):

```swift
AppetiteToggle(checked: notifications, accessibilityLabel: "Push notifications") { notifications = $0 }
```

Jetpack Compose (`AppetiteToggle`):

```kotlin
AppetiteToggle(checked = notifications, onCheckedChange = { notifications = it }, accessibilityLabel = "Push notifications")
```

Flutter (`Toggle`):

```dart
Toggle(checked: notifications, accessibilityLabel: 'Push notifications', onCheckedChange: (bool on) => notifications = on)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `checked` (required) | boolean |  | Figma Active. Controlled. |
| `onCheckedChange` (required) | (checked: boolean) => void |  | Called with the new value when the user flips the switch. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `error` | boolean | false | Figma State=Error (2.6). Default false. Ignored while disabled. |
| `accessibilityLabel` (required) | string |  | Required: the switch has no visible text of its own (a List row passes its label). |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Toggle 216:449 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Active` True \| False | `checked` (+ `onCheckedChange`) |
| `State` Default, Pressed, Focused | runtime (press, keyboard focus) |
| `State` Disabled | `disabled` |
| `State` Error (2.6) | `error` (Disabled wins) |

In a settings row use List with trailing toggle; it labels the switch with the row text.

## Platform

The same 44 x 28 pt track on iOS and Material, as in the Figma component. Hit area grows to `platform/min-touch-target` (48 dp on Android).

`Platform behaviour.` Flipping the switch plays toggle feedback: the iOS selection haptic, Android Toggle_On or Toggle_Off from API 34 (Context_Click from API 23 to 33, nothing below). A List row with `trailing="toggle"` plays it when the row is pressed. Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

Role switch with `checked` and `disabled` state. The switch has no visible text, so `accessibilityLabel` is required; in a List row pass the row label.
