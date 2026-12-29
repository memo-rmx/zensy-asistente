<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Price Row (`PriceRow`)

Figma: Price Row `13325:119`. Source: `src/components/PriceRow.tsx`.
`import { PriceRow } from '@appetite-ui/react-native';`

Price Row lists the lines of an order summary, with the total in the strong style under a divider.

## Figma property → prop

Emphasis → `emphasis` ('default' default); Label → `label`; Value → `value` (formatted by the app); **not in Figma:** the row fills its parent (Figma 345 pt fixed), a long label wraps and the value keeps its width (V8)

## Usage

```tsx
import { Divider, PriceRow } from '@appetite-ui/react-native';

<PriceRow label="Subtotal" value="$412" />
<PriceRow label="Service fee" value="$68" />
<Divider />
<PriceRow label="Total" value="$480" emphasis="strong" />
```

Format the amount yourself (currency, locale) and pass it as `value`. The row fills its parent; a long label
wraps and the value keeps its width. The divider above the total is not part of the component.

**Do:** List the lines of an order summary and put the total in the Strong style under a Divider.

**Don't:** Use it for details that are not amounts; use Key Value Row there.

SwiftUI (`AppetitePriceRow`):

```swift
VStack(spacing: 8) {
    AppetitePriceRow(label: "Service fee", value: "$68")
    AppetitePriceRow(label: "Total", value: "$480", emphasis: .strong)
}
```

Jetpack Compose (`AppetitePriceRow`):

```kotlin
Column {
    AppetitePriceRow("Service fee", "\$68")
    AppetitePriceRow("Total", "\$480", emphasis = PriceRowEmphasis.Strong)
}
```

Flutter (`PriceRow`):

```dart
const Column(
children: <Widget>[
    PriceRow(label: 'Service fee', value: r'$68'),
    PriceRow(label: 'Total', value: r'$480', emphasis: PriceRowEmphasis.strong),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` (required) | string | "Service fee" | Figma Label. Default "Service fee" in Figma; required here. |
| `value` (required) | string |  | Figma Value, already formatted ("$68"). |
| `emphasis` | 'default' \| 'strong' | "default" | Figma Emphasis. Default "default". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Price Row 13325:119 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Emphasis` Default, Strong | `emphasis` ('default' default, as in Figma) |
| `Label` | `label` |
| `Value` | `value` |
| none in Figma | `style`, `testID` |

## Platform

The same on iOS and Material (the Figma component has no platform values). Default: the label in sm/default
text/sub-700 and the value in sm/default text/strong-950, 20 pt tall. Strong: both in base/emphasized text/strong-950,
24 pt tall. In a right-to-left layout the label starts at the right and the value sits at the left. Not interactive,
so it has no touch target.

## Accessibility

One element read as "Label, Value" (for example "Service fee, $68"), so a screen reader does not stop between the
two texts.
