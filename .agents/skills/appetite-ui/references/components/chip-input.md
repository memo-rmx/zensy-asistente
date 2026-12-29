<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chip Input (`ChipInput`)

Figma: Chip Input `183:5055`. Source: `src/components/ChipInput.tsx`.
`import { ChipInput } from '@appetite-ui/react-native';`

Chip Input collects several short values in one field, such as tags, recipients or filters.

## Figma property → prop

State Placeholder / Filled → derived from `values` + `onValuesChange` and the typed text (`text` + `onChangeText`, optional); State Focused → runtime; State Error → `error`; State Disabled → `disabled`; Optional → `optional`; Input Label + Text → `label`; Input Placeholder Text → `placeholder`; Help + Help Text → `help`; Icon Left → `iconLeft` (tag glyph); Tooltip → `tooltip` + `onTooltipPress`; nested Chip Icon + Icon Swap → `chipIcon`; Close Button → always shown (removes); also `removeLabel`, `clearLabel`, `announcements`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { ChipInput } from '@appetite-ui/react-native';

const [tags, setTags] = useState<string[]>([]);

<ChipInput
label="Dietary tags"
placeholder="Add tags"
iconLeft
values={tags}
onValuesChange={setTags}
/>
```

Return adds the typed text as a chip (empty text and a value already in the list are ignored) and keeps the keyboard
up. Backspace in an empty field removes the last chip; each chip's x removes that chip. Pass `text` and `onChangeText`
to control the typed text too, for example to offer suggestions.

**Do:** Collect several short values that the reader recognizes at a glance, such as tags or recipients.

**Don't:** Use it for one value or for long text; a Text Input or Text Area reads better.

SwiftUI (`AppetiteChipInput`):

```swift
AppetiteChipInput(values: $tags, label: "Dietary tags", placeholder: "Add tags", iconLeft: true)
```

Jetpack Compose (`AppetiteChipInput`):

```kotlin
AppetiteChipInput(tags, { tags = it }, label = "Dietary tags", placeholder = "Add tags", iconLeft = true)
```

Flutter (`ChipInput`):

```dart
ChipInput(
values: tags,
onValuesChange: (List<String> v) => tags = v,
label: 'Dietary tags',
placeholder: 'Add tags',
iconLeft: true,
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `values` (required) | string[] |  | The committed values, one chip each (Figma State=Filled). Controlled. |
| `onValuesChange` (required) | (values: string[]) => void |  | Called with the new list when a chip is added or removed. |
| `text` | string |  | The typed text not yet committed. Controlled when set; pair it with `onChangeText`. |
| `onChangeText` | (text: string) => void |  | Called when the typed text changes. |
| `label` | string |  | Figma Input Label + Input Label Text. |
| `optional` | boolean | false | Figma Optional: shows "(Optional)" after the label. Default false. |
| `tooltip` | string |  | Figma Tooltip: shows the info icon at the end of the label row; the string is its screen reader label. |
| `onTooltipPress` | () => void |  | Called when the tooltip icon is pressed. |
| `placeholder` | string |  | Figma Input Placeholder Text (Figma shows "Add tags"). |
| `help` | string |  | Figma Help + Help Text. |
| `iconLeft` | boolean | false | Figma Icon Left: the tag glyph before the text. Default false. |
| `error` | boolean | false | Figma State=Error: red underline and help row. Default false. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `chipIcon` | IconSlot |  | The icon of every chip (Figma's nested Chip: Icon + Icon Swap, it shows "circle"). Leave it out for no icon. |
| `removeLabel` | (value: string) => string | Remove <value> | Screen reader label of a chip's remove button. Default `Remove <value>`. |
| `clearLabel` | string | "Clear text" | Screen reader label of the clear button shown while focused. Default "Clear text". |
| `announcements` | { added?: (value: string) => string; removed?: (value: string) => string } |  | What screen readers announce after a chip is added or removed. Defaults `Added <value>`, `Removed <value>`. |
| `accessibilityLabel` | string |  | Overrides the field's spoken label. Default: label, else placeholder. |
| `style` | StyleProp<ViewStyle> |  | Layout of the whole stack (margins, width). |
| `testID` | string |  |  |

## Figma mapping

Every property of Chip Input 183:5055 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Placeholder, Filled | derived from `values` and the typed text |
| `State` Focused | runtime: focus (brand underline, clear button while there is typed text) |
| `State` Error, Disabled | `error`, `disabled` |
| `Input Label` + `Input Label Text` | `label` |
| `Optional`, `Tooltip` | `optional`, `tooltip` + `onTooltipPress` |
| `Input Placeholder Text` | `placeholder` |
| `Help` + `Help Text` | `help` |
| `Icon Left` | `iconLeft` (the tag glyph) |
| nested Chip 171:2512 (Icon + Icon Swap, Close Button) | `chipIcon`; the x is always shown and removes the chip |
| none in Figma | `values` + `onValuesChange`, `text` + `onChangeText`, `removeLabel`, `clearLabel`, `announcements`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same field on iOS and Material, as in the Figma component: the 56 pt underline field of Text Input with 8 pt
padding and gap, and the library's Chip below it, 32 pt pills 4 pt apart that wrap onto more rows. Each chip keeps
its 44 pt (48 dp) touch target. Text and chips grow with the system text size (the field's text up to Text Input's
cap) and the row mirrors in right to left.

## Accessibility

The field is labelled with the label (else the placeholder) and reads the help text as its hint. The chips are a list;
each chip reads its text and has its own button, "Remove" and the text. Adding and removing a chip is announced.
Backspace on a hardware keyboard removes the last chip like the software key. Error is the red underline and the
help text: write the error in `help` so it is never color alone.
