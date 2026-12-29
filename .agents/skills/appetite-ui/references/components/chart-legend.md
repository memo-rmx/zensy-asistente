<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Legend (`ChartLegend`)

Figma: Chart / Legend `15205:192`. Source: `src/components/ChartLegend.tsx`.
`import { ChartLegend } from '@appetite-ui/react-native';`

ChartLegend names the series of a chart next to it. Horizontal wraps onto more rows; vertical stacks full-width rows.

## Figma property → prop

Orientation → `orientation` ('horizontal' default, 'vertical'); items → `items[]` { label, value, color }; `mutedLast` (default true); also `accessibilityLabel`, `style`, `testID`

## Usage

Orientation defaults to horizontal, like the Figma component.

```tsx
import { ChartLegend } from '@appetite-ui/react-native';

<ChartLegend
orientation="vertical"
items={[{ label: 'Groceries', value: '45%' }, { label: 'Transport', value: '25%' }, { label: 'Other', value: '30%' }]}
/>
```

**Do:** Place it next to the chart it names, in the chart's series order.

**Don't:** Build a legend from loose dots and text.

SwiftUI (`AppetiteChartLegend`):

```swift
AppetiteChartLegend(items: [
    AppetiteChartLegendItem(label: "Groceries", value: "49%"), AppetiteChartLegendItem(label: "Other", value: "51%"),
])
```

Jetpack Compose (`AppetiteChartLegend`):

```kotlin
AppetiteChartLegend(items = listOf(ChartLegendItem("Groceries", value = "49%"), ChartLegendItem("Other", value = "51%")))
```

Flutter (`ChartLegend`):

```dart
const ChartLegend(items: <ChartLegendItem>[
ChartLegendItem('Groceries', value: '49%'), ChartLegendItem('Other', value: '51%'),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `orientation` | 'horizontal' \| 'vertical' | "horizontal" | Figma Orientation. Default "horizontal". |
| `items` (required) | readonly ChartLegendItem[] |  |  |
| `mutedLast` | boolean | true | The last item without its own color is drawn chartMuted, like Figma's "Other". Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Legend 15205:192 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Orientation` Horizontal \| Vertical | `orientation` 'horizontal' \| 'vertical' (default 'horizontal') |
| items (content) | `items[]` { label, value, color }; `mutedLast` (default true) |

Dot colors default to chart series 1 to 4 by position; the last item is muted like the "Other" item in Figma unless mutedLast is false.

## Platform

ChartLegend looks the same on both conventions.

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Legend | Same: the Figma component has no Platform mode difference |

## Accessibility

The legend reads as one summary of its items; pass `accessibilityLabel` to replace it. Not interactive.
