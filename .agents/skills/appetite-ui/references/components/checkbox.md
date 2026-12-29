<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Checkbox (`Checkbox`)

Figma: Checkbox `169:6573`. Source: `src/components/Checkbox.tsx`.
`import { Checkbox } from '@appetite-ui/react-native';`

Checkbox turns one option on or off, or shows that a group is partly selected. Like the Figma component it has no label of its own.

## Figma property → prop

Active → `checked` (false, true, 'mixed') + `onCheckedChange` (called with the new boolean; a mixed box turns on); State Pressed, Focused → runtime; State Disabled → `disabled`; State Error → `error`; required `accessibilityLabel`; also `style`, `testID`

## Usage

```tsx
import { Checkbox } from '@appetite-ui/react-native';

const [agreed, setAgreed] = useState(false);
<Checkbox checked={agreed} onCheckedChange={setAgreed} accessibilityLabel="I agree to the terms" />
```

A parent checkbox that shows a partly selected group uses `checked="mixed"`:

```tsx
const all = items.every(Boolean) ? true : items.some(Boolean) ? 'mixed' : false;
<Checkbox checked={all} onCheckedChange={(next) => setItems(items.map(() => next))} accessibilityLabel="Select all" />
```

**Do:** Put it in a List row or next to visible text that names it, or give it an accessibility label.

**Don't:** Use it for a setting that applies at once; that is a Toggle.

SwiftUI (`AppetiteCheckbox`):

```swift
AppetiteCheckbox(checked: .init(accepted), accessibilityLabel: "Accept terms") { accepted = $0 }
```

Jetpack Compose (`AppetiteCheckbox`):

```kotlin
AppetiteCheckbox(checked = if (accepted) CheckboxActive.True else CheckboxActive.False, onCheckedChange = { accepted = it },
    accessibilityLabel = "Accept terms")
```

Flutter (`AppetiteCheckbox`):

```dart
AppetiteCheckbox(checked: accepted, accessibilityLabel: 'Accept terms', onCheckedChange: (bool on) => accepted = on)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `checked` (required) | boolean \| 'mixed' |  | Figma Active: true = True, false = False, 'mixed' = Mixed. Controlled. |
| `onCheckedChange` (required) | (checked: boolean) => void |  | Called with the new value when the user presses the box. A mixed box turns on (true). |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `error` | boolean | false | Figma State=Error. Default false. Ignored while disabled, as in Figma. |
| `accessibilityLabel` (required) | string |  | Required: the checkbox has no visible text of its own (your own text or a List row labels it). |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Checkbox 169:6573 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Active` False | `checked` false |
| `Active` True | `checked` true |
| `Active` Mixed | `checked` `"mixed"` (+ `onCheckedChange`, called with the new boolean) |
| `State` Default, Pressed, Focused | runtime (press, keyboard focus) |
| `State` Disabled | `disabled` |
| `State` Error | `error` |

Figma has no label property: put your own text beside the box, or use a List row. Figma has no Pressed or Focused variant of Error, so an error box keeps its colors while pressed and shows the same brand focus ring as every other box.

## Platform

The same on iOS and Material, as in the Figma component: a 24 pt box with an 8 pt corner radius in a 44 pt frame. Hit area 44 pt, grown to 48 dp on Android.

`Platform behaviour.` Changing the box plays toggle feedback: the iOS selection haptic, Android Toggle_On or Toggle_Off from API 34 (Context_Click from API 23 to 33, nothing below). A List row with `trailing="checkbox"` plays it when the row is pressed. Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

Role checkbox with `checked` (true, false or mixed) and `disabled` state. `accessibilityLabel` is required, because the box has no visible text of its own. Pressing a mixed box turns it on. React Native has no accessibility state for an invalid field, so describe the error in the text next to the box.
