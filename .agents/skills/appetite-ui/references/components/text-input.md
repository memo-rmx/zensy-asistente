<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Text Input (`TextInput`)

Figma: Text Input `179:3415`. Source: `src/components/TextInput.tsx`.
`import { TextInput } from '@appetite-ui/react-native';`

Text Input takes one line of text. It is the underline field from the Figma component, with an optional label, help text and the field types Default, Password, Prefix, Suffix and Left or Right Selection.

## Figma property → prop

Type → `type` ('default', 'leftSelection', 'rightSelection', 'password', 'prefix', 'suffix'); State Placeholder, Filled → from `value`; State Focused → runtime; State Error → `error`; State Disabled → `disabled`; State Read-only → `readOnly`; Input Label + Input Label Text → `label`; Optional → `optional` (default false); Tooltip → `tooltip` (+ `onTooltipPress`); Input Text → `placeholder` / `value`; Help + Help Text → `help`; Icon Left + swap → `iconLeft`; Icon Right + swap → `iconRight`; Password Text → masked `value`; Prefix Text → `prefix`; Suffix Text → `suffix`; Selection Wrapper → `selection` ({ text, flag, onPress }); plus `onChangeText` and every React Native TextInput prop except `selection`

## Usage

Controlled: pass value and onChangeText. The name shadows React Native's TextInput; import that one as RNTextInput if you need both.

```tsx
import { TextInput } from '@appetite-ui/react-native';

const [email, setEmail] = useState('');
<TextInput label="Email" placeholder="you@example.com" value={email} onChangeText={setEmail}
keyboardType="email-address" autoCapitalize="none" help="We never share it" />

<TextInput type="password" label="Password" iconLeft="lock" value={pw} onChangeText={setPw} />
<TextInput type="prefix" prefix="https://" iconLeft="globe" value={site} onChangeText={setSite} />
<TextInput type="suffix" suffix="kg" iconLeft="weight" value={weight} onChangeText={setWeight} keyboardType="decimal-pad" />
<TextInput type="leftSelection" selection={{ text: '+358', flag: <Flag />, onPress: pickCountry }}
iconLeft="phone" value={phone} onChangeText={setPhone} error={!valid} help="Check the number" />
```

**Do:** Give every field a label and chain fields with the return key.

**Don't:** Use a placeholder as the only label.

SwiftUI (`AppetiteTextField`):

```swift
AppetiteTextField(label: "Email", placeholder: "you@example.com", value: $email, iconLeft: .glyph(.atSign))
```

Jetpack Compose (`AppetiteTextInput`):

```kotlin
AppetiteTextInput(value = email, onChangeText = { email = it }, label = "Email", placeholder = "you@example.com",
    iconLeft = AppetiteIconSlot.Named("at-sign"))
```

Flutter (`TextInput`):

```dart
TextInput(label: 'Email', placeholder: 'you@example.com', value: email, onChangeText: (String text) => email = text,
    iconLeft: const AppetiteIconSlot.name('at-sign'))
```

## Props

Generated from the TypeScript types. Every other React Native TextInput prop (keyboardType, autoComplete, returnKeyType…) passes through, except selection.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'default' \| 'password' \| 'leftSelection' \| 'rightSelection' \| 'prefix' \| 'suffix' | "default" | Figma Type. Default "default" (the underline field). |
| `label` | string |  | Figma Input Label + Input Label Text. |
| `optional` | boolean | false | Figma Optional: shows "(Optional)" after the label. Default false. |
| `tooltip` | string |  | Figma Tooltip: shows the info icon at the end of the label row; the string is its screen reader label. |
| `onTooltipPress` | () => void |  | Called when the tooltip icon is pressed (show a Tooltip or a sheet). |
| `placeholder` | string |  | Figma Input Text in State=Placeholder. |
| `value` (required) | string |  | Figma Input Text in State=Filled. Controlled. |
| `onChangeText` (required) | (text: string) => void |  |  |
| `help` | string |  | Figma Help + Help Text. |
| `error` | boolean | false | Figma State=Error: red underline and help row. Default false. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `readOnly` | boolean | false | Figma State=Read-only (2.6): shown on a bg/weak-50 field, selectable, not editable. Default false. |
| `iconLeft` | IconSlot |  | Figma Icon Left + Icon Left Swap. |
| `iconRight` | IconSlot |  | Figma Icon Right + Icon Right Swap. |
| `style` | StyleProp<ViewStyle> |  | Layout of the whole stack (margins, width). |
| `clearLabel` | string | "Clear text" | Screen reader label of the clear button shown while focused. Default "Clear text". |
| `ref` | Ref<TextInputInstance> |  | The native input, for focus() and blur() (for example to move to the next field). |
| `selection` | TextInputSelection |  | The selection part (Figma: Selection Wrapper). |
| `prefix` | string |  | Figma Prefix Text, for example "https://". |
| `suffix` | string |  | Figma Suffix Text, for example "kg". |

## Figma mapping

Every property of Text Input 179:3415 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Default \| Left Selection \| Right Selection \| Password \| Prefix \| Suffix | `type` 'default' \| 'leftSelection' \| 'rightSelection' \| 'password' \| 'prefix' \| 'suffix' |
| `State` Placeholder, Filled | derived from `value` |
| `State` Focused | runtime (keyboard focus) |
| `State` Error | `error` |
| `State` Disabled | `disabled` |
| `State` Read-only (2.6) | `readOnly` (selectable, not editable) |
| `Input Label` + `Input Label Text` | `label` |
| `Optional` | `optional` |
| `Tooltip` | `tooltip` (+ `onTooltipPress`) |
| `Input Text` | `placeholder`, `value` |
| `Help` + `Help Text` | `help` |
| `Icon Left` + `Icon Left Swap` | `iconLeft` |
| `Icon Right` + `Icon Right Swap` | `iconRight` |
| `Password Text` | the masked `value` (type password) |
| `Prefix Text` | `prefix` (type prefix) |
| `Suffix Text` | `suffix` (type suffix) |
| Selection Wrapper (Country Flags, code or currency) | `selection` (type leftSelection, rightSelection) |

Figma shows every optional part by default (label, "(Optional)", tooltip, both icons, help). In code a part appears only when you pass its prop. Focused with a value shows the clear button; type password shows the show and hide button.

## Platform

The field looks the same on iOS and Material: Figma's Text Input has no platform-specific values. Hit areas of the clear, password, tooltip and selection buttons grow to `platform/min-touch-target` (44 pt, 48 dp).

`Platform behaviour.` The field is identical on both platforms; the keyboard is not. Type password defaults to `autoCapitalize="none"`, `autoCorrect` and `spellCheck` off, `autoComplete="current-password"` and, on iOS, `textContentType="password"` (override all of them; a sign-up field wants `autoComplete="new-password"` and `textContentType="newPassword"`). Other autofill hints: `username` and `email`, and `one-time-code` (`sms-otp` on Android) for codes. Form recipe: `returnKeyType="next"` on every field but the last and `"done"` on the last, `onSubmitEditing` focuses the next field through `ref`, and `submitBehavior="submit"` keeps the keyboard open between fields (single-line inputs blur on submit otherwise). Put the form in a ScrollView with `keyboardShouldPersistTaps="handled"` and `keyboardDismissMode="on-drag"`. iOS number-pad, decimal-pad and phone-pad have no Return key: let a tap outside dismiss the keyboard. Do not set `contextMenuHidden`: the native selection menu stays.

## Accessibility

The input's label is `accessibilityLabel`, else `label`, else `placeholder`; `help` is its hint; `disabled` is reported. The clear button reads "Clear text", the password button "Show password" or "Hide password", the tooltip icon reads the `tooltip` string.
