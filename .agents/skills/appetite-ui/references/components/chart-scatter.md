<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Scatter (`ChartScatter`)

Figma: Chart / Scatter `15224:49`. Source: `src/components/ChartScatter.tsx`.
`import { ChartScatter } from '@appetite-ui/react-native';`

ChartScatter shows how two measures relate across many points.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Show Gridlines → `showGridlines` (true default; the y and x labels stay); the highlight _Chart Point + _Chart Tooltip (Point=Below) → `highlight` { x, y, text }; **not in Figma:** `data` { label, color?, points: { x, y, size? }[] }[] (default Figma's sample: New 18 dots of 6 / 8 / 10 pt and Returning 12 dots of 8 / 12 pt, read back to data units; legend from the series), `trendLine` { from, to, band? } (dashed 1.5 pt brandAlpha72 line and brandAlpha10 band; default Figma's for the sample), `highlight` (default $5,600 at x 489, y 5,600 for the sample), `xMin` / `xMax` / `yMin` / `yMax` (0 to 800 and 0 to 8,000 for the sample, else 0 to the largest), `xLabels` / `yLabels` (default "$0" "$400" "$800" and "$0" "$4k" "$8k" for the sample, else min, middle, max; one gridline per y label), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M62 (PROPOSAL P9)

## Usage

Series are lists of points in data units; the axes map them onto the plot, and a dot can carry a third dimension as its size.

```tsx
import { ChartScatter } from '@appetite-ui/react-native';

<ChartScatter
label="Spend vs revenue" value="r = 0.82"
xMax={10} yMax={40} xLabels={['0', '5', '10']} yLabels={['0', '20', '40']}
data={[
    { label: 'Ride', points: [{ x: 2, y: 10 }, { x: 4, y: 18, size: 10 }, { x: 8, y: 31, size: 12 }] },
    { label: 'Walk', points: [{ x: 1, y: 6 }, { x: 3, y: 9 }] },
]}
highlight={{ x: 8, y: 31, text: '31 min' }}
/>
```

**Do:** Show how two measures relate across many points, with a trend line when the relation is the point.

**Don't:** Use it for a few categories; use Chart / Bar - Grouped.

SwiftUI (`AppetiteChartScatter`):

```swift
AppetiteChartScatter(showGridlines: false, label: "Spend vs revenue", value: "r = 0.82",
                     data: [AppetiteChartScatterSeries(label: "Ride", points: [AppetiteChartScatterPoint(x: 2, y: 10),
                                                                              AppetiteChartScatterPoint(x: 4, y: 18, size: 10),
                                                                              AppetiteChartScatterPoint(x: 8, y: 31, size: 12)]),
                            AppetiteChartScatterSeries(label: "Walk", points: [AppetiteChartScatterPoint(x: 1, y: 6),
                                                                              AppetiteChartScatterPoint(x: 7, y: 14, size: 6)])],
                     highlight: AppetiteChartScatterHighlight(x: 8, y: 31, text: "31 min"))
```

Jetpack Compose (`AppetiteChartScatter`):

```kotlin
AppetiteChartScatter(
    showGridlines = false,
    label = "Spend vs revenue",
    value = "r = 0.82",
    data = listOf(
        ChartScatterSeries("Ride", listOf(ChartScatterPoint(2f, 10f), ChartScatterPoint(4f, 18f, size = 10f), ChartScatterPoint(8f, 31f, size = 12f))),
        ChartScatterSeries("Walk", listOf(ChartScatterPoint(1f, 6f), ChartScatterPoint(7f, 14f, size = 6f))),
    ),
    highlight = ChartScatterHighlight(8f, 31f, "31 min"),
)
```

Flutter (`ChartScatter`):

```dart
const ChartScatter(label: 'Spend vs revenue', value: 'r = 0.82', data: <ChartScatterSeries>[
ChartScatterSeries('Ride', <ChartScatterPoint>[ChartScatterPoint(2, 10), ChartScatterPoint(5, 22, size: 10), ChartScatterPoint(8, 31)]),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `showGridlines` | boolean | true | Figma Show Gridlines. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value, for example "r = 0.82". |
| `context` | string |  | Figma Show Context + Context, for example "Strong correlation". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly ChartScatterSeries[] |  | Not in Figma: the series of dots. Default: Figma's sample (New and Returning). |
| `trendLine` | ChartScatterTrendLine |  | Not in Figma: the dashed trend line and band: Figma's when `data` is not passed, else none. |
| `highlight` | ChartScatterHighlight |  | Not in Figma: the highlighted point: Figma's ($5,600) when `data` is not passed, else none. |
| `xMin` | number | 0 | Not in Figma: the x value at the plot area's left edge. Default 0. |
| `xMax` | number |  | Not in Figma: the x value at the plot area's right edge: 800 when `data` is not passed, else the largest x. |
| `yMin` | number | 0 | Not in Figma: the y value at the bottom line. Default 0. |
| `yMax` | number |  | Not in Figma: the y value at the top line: 8000 when `data` is not passed, else the largest y. |
| `xLabels` | readonly string[] |  | Not in Figma: the x axis labels, spaced across the plot area. "$0", "$400", "$800" when `data` is not passed, else min, middle, max. |
| `yLabels` | readonly string[] |  | Not in Figma: the y axis labels, bottom to top, one gridline each. "$0", "$4k", "$8k" when `data` is not passed, else min, middle, max. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Scatter 15224:49 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Gridlines` | `showGridlines` (default true; the axis labels stay) |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| the highlight _Chart Point + _Chart Tooltip | `highlight` { x, y, text } |
| none in Figma | `data`, `trendLine`, `xMin`, `xMax`, `yMin`, `yMax`, `xLabels`, `yLabels`, `accessibilityLabel`, `style`, `testID` |

The plot fills its parent: x positions scale with the width from the plot area's left edge at 44, y is Figma's fixed 184. Without `data` it draws Figma's sample (New and Returning, the trend line and the $5,600 highlight); with your own data the trend line and highlight are off unless you pass them, and the axes run from 0 to the largest value.

## Motion

Figma times an entrance for this chart (docs/motion.md M62). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Scatter | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context, each series with its point count and the highlight. Not interactive.
