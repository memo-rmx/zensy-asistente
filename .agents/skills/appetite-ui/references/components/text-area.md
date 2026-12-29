<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Text Area (`TextArea`)

Figma: Text Area `12892:639`. Source: `src/components/TextArea.tsx`.
`import { TextArea } from '@appetite-ui/react-native';`

Text Area takes several lines of text. It is the multi-line sibling of Text Input: the same underline, label and help text, a field that grows with the text, and an optional character counter.

## Figma property → prop

State Placeholder, Filled → from `value`; State Focused → runtime (keyboard focus); State Error → `error`; State Disabled → `disabled`; Input Label + Input Label Text → `label`; Optional → `optional` (default false); Tooltip → `tooltip` (+ `onTooltipPress`); Input Text → `placeholder`; Value Text → `value`; Help + Help Text → `help`; Counter + Counter Text → `counter` (boolean; the text is built from the value and `maxLength`); plus `onChangeText`, `style` and every React Native TextInput prop except style, editable, placeholderTextColor, multiline, numberOfLines

## Usage

Controlled: pass value and onChangeText. The field is 56 pt tall when empty, grows one line at a time and scrolls after 5 lines (152 pt).

```tsx
import { TextArea } from '@appetite-ui/react-native';

const [note, setNote] = useState('');
<TextArea label="Note for the courier" placeholder="Add more detail" value={note} onChangeText={setNote}
help="Door codes, pets, where to leave it" counter maxLength={500} />

<TextArea label="Message" optional value={msg} onChangeText={setMsg} error={tooShort} help="Write at least 20 characters" />
<TextArea label="Notes" value={notes} onChangeText={setNotes} disabled />
```

**Do:** Take several lines with a label and help text, controlled.

**Don't:** Set a fixed height; the field grows with its text.

SwiftUI (`AppetiteTextArea`):

```swift
AppetiteTextArea(label: "Delivery notes", value: $notes, placeholder: "Gate code, floor, anything else",
                 counter: true, maxLength: 200)
```

Jetpack Compose (`AppetiteTextArea`):

```kotlin
AppetiteTextArea(value = notes, onChangeText = { notes = it }, label = "Delivery notes",
    placeholder = "Gate code, floor, anything else", counter = true, maxLength = 200)
```

Flutter (`TextArea`):

```dart
TextArea(label: 'Delivery notes', value: notes, onChangeText: (String text) => notes = text,
    placeholder: 'Gate code, floor, anything else', counter: true, maxLength: 200)
```

## Props

Generated from the TypeScript types. Every other React Native TextInput prop (keyboardType, autoComplete, returnKeyType…) passes through, except style, editable, placeholderTextColor, multiline and numberOfLines, which the component sets.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` | string |  | Figma Input Label + Input Label Text. |
| `optional` | boolean | false | Figma Optional: shows "(Optional)" after the label. Default false. |
| `tooltip` | string |  | Figma Tooltip: shows the info icon at the end of the label row; the string is its screen reader label. |
| `onTooltipPress` | () => void |  | Called when the tooltip icon is pressed (show a Tooltip or a sheet). |
| `placeholder` | string |  | Figma Input Text in State=Placeholder. |
| `value` (required) | string |  | Figma Value Text in State=Filled. Controlled. |
| `onChangeText` (required) | (text: string) => void |  |  |
| `help` | string |  | Figma Help + Help Text. |
| `counter` | boolean | false | Figma Counter + Counter Text: shows the length at the end of the help row, "12/500" when maxLength is set, "12" when not. Default false. |
| `maxLength` | number |  | The most characters the field accepts. Also the second number of the counter. |
| `error` | boolean | false | Figma State=Error: red underline and help row. Default false. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `style` | StyleProp<ViewStyle> |  | Layout of the whole stack (margins, width). |
| `ref` | Ref<TextInputInstance> |  | The native input, for focus() and blur() (for example to move to the next field). |

## Figma mapping

Every property of Text Area 12892:639 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Placeholder, Filled | derived from `value` |
| `State` Focused | runtime (keyboard focus) |
| `State` Error | `error` |
| `State` Disabled | `disabled` |
| `Input Label` + `Input Label Text` | `label` |
| `Optional` | `optional` |
| `Tooltip` | `tooltip` (+ `onTooltipPress`) |
| `Input Text` | `placeholder` |
| `Value Text` | `value` |
| `Help` + `Help Text` | `help` |
| `Counter` + `Counter Text` | `counter` + `maxLength` (the text is built from the value: "12/500") |

Figma shows every optional part by default (label, "(Optional)", tooltip, help, counter). In code a part appears only when you pass its prop. Figma's Counter Text is a fixed sample ("0/500"); in code the counter counts the real value, and `maxLength` also stops the native input at that length. Without `maxLength` the counter shows the length alone.

## Platform

The field looks the same on iOS and Material: Figma's Text Area has no platform-specific values. The whole field is the native input, so a tap anywhere in it, padding included, focuses it. The tooltip icon's hit area grows to `platform/min-touch-target` (44 pt, 48 dp). On iOS the text is moved up by half the leading (2.32 pt for Inter 16 in a 24 pt line) because UIKit draws multi-line text at the bottom of the line box where Figma centers it; Android is unverified.

`Platform behaviour.` Return inserts a new line on iOS and Android; leave it so, and put the action on a button. Only a chat input sends on Return: pass `submitBehavior="submit"` and `onSubmitEditing`. In a form, put the Text Area in a ScrollView with `keyboardShouldPersistTaps="handled"`. The native selection and context menu are untouched.

## Accessibility

The native multi-line input keeps its own role (text field on iOS, edit text on Android). Its label is `accessibilityLabel`, else `label`, else `placeholder`; `help` is its hint; `disabled` is reported. The counter is plain text next to the help text. The tooltip icon is a button that reads the `tooltip` string.
