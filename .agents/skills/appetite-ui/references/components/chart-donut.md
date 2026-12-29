<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Donut (`ChartDonut`)

Figma: Chart / Donut `15090:117`. Source: `src/components/ChartDonut.tsx`.
`import { ChartDonut } from '@appetite-ui/react-native';`

ChartDonut shows how a whole splits into a few parts. The last part is drawn muted, like the "Other" part in Figma.

## Figma property → prop

Show Legend → `showLegend` (default true); segments and legend rows → `data[]` { label, value, displayValue, color }; last datum muted like Figma's "Other" → `mutedLast` (default true); center texts → `centerValue`, `centerLabel`; also `accessibilityLabel`, `style`, `testID`

## Usage

Shares are value divided by the sum. Colors are chart series 1 to 4 in order, the last muted unless mutedLast is false.

```tsx
import { ChartDonut } from '@appetite-ui/react-native';

<ChartDonut
centerValue="18" centerLabel="Tasks"
data={[
    { label: 'To do', value: 4, displayValue: '22%' },
    { label: 'In progress', value: 3, displayValue: '17%' },
    { label: 'In review', value: 2, displayValue: '11%' },
    { label: 'Done', value: 9, displayValue: '50%' },
]}
/>
```

**Do:** Show how a whole splits into two to five parts, with the remainder last.

**Don't:** Use it for values over time; that is Chart Bar.

SwiftUI (`AppetiteChartDonut`):

```swift
AppetiteChartDonut(data: [
    AppetiteChartDonutDatum(label: "Groceries", value: 420), AppetiteChartDonutDatum(label: "Dining out", value: 260),
    AppetiteChartDonutDatum(label: "Other", value: 180),
], centerValue: "$860", centerLabel: "Spent")
```

Jetpack Compose (`AppetiteChartDonut`):

```kotlin
AppetiteChartDonut(data = listOf(
    ChartDonutDatum("Groceries", 420f), ChartDonutDatum("Dining out", 260f), ChartDonutDatum("Other", 180f),
), centerValue = "$860", centerLabel = "Spent")
```

Flutter (`ChartDonut`):

```dart
const ChartDonut(data: <ChartDonutDatum>[
ChartDonutDatum('Groceries', 420), ChartDonutDatum('Dining out', 260), ChartDonutDatum('Other', 180),
], centerValue: r'$860', centerLabel: 'Spent')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showLegend` | boolean | true | Figma Show Legend. Default true. |
| `data` (required) | readonly ChartDonutDatum[] |  |  |
| `mutedLast` | boolean | true | The last datum without its own color is drawn chartMuted, like Figma's "Other". Default true. |
| `centerValue` | string |  | Text in the ring's center, for example "1,240". |
| `centerLabel` | string |  | Text under centerValue, for example "Total". |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Donut 15090:117 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Legend` (Boolean, default true) | `showLegend` (default true) |
| ring segments, legend rows (content) | `data[]` { label, value, displayValue, color }; `mutedLast` (default true) |
| center texts (content) | `centerValue`, `centerLabel` |

Each segment spans its share of 360 degrees minus 2, starting 1 degree past 12 o clock, as measured in Figma. The donut draws its own legend with strong label text; the separate ChartLegend uses sub text, as in Figma.

## Platform

ChartDonut looks the same on both conventions.

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Donut | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image with a generated summary ("To do 22%, In progress 17%, ..."); pass `accessibilityLabel` to replace it. Not interactive.
