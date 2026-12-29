<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Key Value Row (`KeyValueRow`)

Figma: Key Value Row `15093:76`. Source: `src/components/KeyValueRow.tsx`.
`import { KeyValueRow } from '@appetite-ui/react-native';`

Key Value Row shows one pair: the label on the left, the value on the right. Stack rows for an order summary or a detail list.

## Figma property → prop

Label → `label`; Value → `value`; Divider → `divider` (default true, as in Figma); also `style`, `testID`

## Usage

```tsx
import { KeyValueRow } from '@appetite-ui/react-native';

// An order summary: stack the rows and switch the divider off on the last one.
<View>
<KeyValueRow label="Subtotal" value="1,248.00" />
<KeyValueRow label="Shipping" value="12.00" />
<KeyValueRow label="Tax" value="262.08" />
<KeyValueRow label="Total" value="1,522.08" divider={false} />
</View>
```

The row fills the width of its parent. Figma draws it 361 pt wide inside its frame. Use it for pairs, not for tabular
data: a table gives you columns, this gives you pairs. The row has no background; it sits on the surface your screen
draws.

**Do:** Stack rows for a summary or a detail list, with the total last.

**Don't:** Make it editable; a value the user changes needs a Text Input.

SwiftUI (`AppetiteKeyValueRow`):

```swift
AppetiteKeyValueRow(label: "Order total", value: "$42.00")
```

Jetpack Compose (`AppetiteKeyValueRow`):

```kotlin
AppetiteKeyValueRow(label = "Order total", value = "$42.00")
```

Flutter (`KeyValueRow`):

```dart
const KeyValueRow(label: 'Order total', value: r'$42.00')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` (required) | string |  | Figma Label. Shown on the left. |
| `value` (required) | string |  | Figma Value. Shown on the right in the emphasized weight. |
| `divider` | boolean | true | Figma Divider. A hairline along the bottom edge. Default true. |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Key Value Row 15093:76 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Label` (text, default "Subtotal") | `label` |
| `Value` (text, default "1,248.00") | `value` |
| `Divider` (boolean, default true) | `divider` (default true) |
| none in Figma | `style`, `testID` |

Key Value Row is a single component with no variants, so there is no Size, Type or State. Figma hugs both texts and
sets no gap between them; in code a long label or value wraps instead of leaving the row. Figma sets no OpenType
features on the value, so its digits are proportional, not tabular, and code sets none either.

## Platform

The same row on iOS and Material, as in the Figma component: 12 pt above and below the text (44 pt tall with one
line), the label in Inter Regular 14 and the value in Inter Semi Bold 14, the divider a 1 pt line pinned to the bottom
edge in `border/soft-100`. Colors come from the theme and follow light and dark.

## Accessibility

The row is not interactive, so it has no role, no state and no hit area. Its two texts are one accessible element
with the label "Label, Value", so a screen reader reads the pair in one go instead of stopping between them. If the
row opens something, wrap it in a pressable or use a List row instead.
