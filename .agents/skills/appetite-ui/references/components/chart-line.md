<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Line (`ChartLine`)

Figma: Chart / Line `15088:105`. Source: `src/components/ChartLine.tsx`.
`import { ChartLine } from '@appetite-ui/react-native';`

ChartLine compares this period with the last on one axis: a solid line, a dashed comparison, and a tooltip on one day.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Show Gridlines → `showGridlines`; Show Labels → `showLabels`; Show Points → `showPoints`; Show Tooltip → `showTooltip` (cursor + tooltip); Show Range → `showRange` (all true default); Range tabs → `ranges` (1D 1W 1M 3M 1Y) + `range` (controlled; internal from 1W) + `onRangeChange`; **not in Figma:** `data` { label, value, compare?, displayValue? } (default Figma's week), `min` / `max` (1400 / 3600 for the sample, else the smallest / largest value or compare), `selectedIndex` (default the largest value), `seriesLabel` (This week), `compareLabel` (Last week), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element, the Range control outside it; motion M50 (PROPOSAL P9, none in code)

## Usage

Without data it draws Figma's sample week. With data, the axis runs from the smallest to the largest value or compare; pass min and max for headroom, since the tooltip of the top point rises above the plot.

```tsx
import { ChartLine } from '@appetite-ui/react-native';

<ChartLine
label="Sessions" value="18,204" context="vs last week"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
data={[
    { label: 'Mon', value: 2100, compare: 1900 }, { label: 'Tue', value: 2600, compare: 2200 },
    { label: 'Wed', value: 2300, compare: 2400 }, { label: 'Thu', value: 2900, compare: 2300 },
]}
min={1400} max={3600}
range={range} onRangeChange={setRange}
/>
```

**Do:** Compare this period with the last on one axis, and pass min and max with headroom above the top value.

**Don't:** Draw more than two lines; use Chart / Area or small multiples.

SwiftUI (`AppetiteChartLine`):

```swift
AppetiteChartLine(label: "Sessions", value: "18,204", context: "vs last week",
                  trend: AppetiteChartTrend(value: "12.4%", direction: .up, tone: .positive),
                  data: [AppetiteChartLineDatum(label: "Mon", value: 2100, compare: 1900),
                         AppetiteChartLineDatum(label: "Tue", value: 2600, compare: 2200),
                         AppetiteChartLineDatum(label: "Wed", value: 2300, compare: 2400)],
                  onRangeChange: { range in print(range) })
```

Jetpack Compose (`AppetiteChartLine`):

```kotlin
AppetiteChartLine(
    label = "Sessions",
    value = "18,204",
    context = "vs last week",
    trend = ChartTrend("12.4%", TrendDirection.Up, TrendTone.Positive),
    data = listOf(
        ChartLineDatum("Mon", 2100f, compare = 1900f),
        ChartLineDatum("Tue", 2600f, compare = 2200f),
        ChartLineDatum("Wed", 2300f, compare = 2400f),
    ),
    onRangeChange = { range -> println(range) },
)
```

Flutter (`ChartLine`):

```dart
ChartLine(
label: 'Sessions',
value: '18,204',
context: 'vs last week',
trend: const ChartTrend('12.4%', TrendDirection.up, TrendTone.positive),
data: const <ChartLineDatum>[
    ChartLineDatum('Mon', 2100, compare: 1900),
    ChartLineDatum('Tue', 2600, compare: 2200),
    ChartLineDatum('Wed', 2300, compare: 2400),
],
onRangeChange: (String range) => debugPrint(range),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value. |
| `context` | string |  | Figma Show Context + Context, for example "vs last week". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `showGridlines` | boolean | true | Figma Show Gridlines. Default true. |
| `showLabels` | boolean | true | Figma Show Labels. Default true. |
| `showPoints` | boolean | true | Figma Show Points: the point on the selected day. Default true. |
| `showTooltip` | boolean | true | Figma Show Tooltip: the cursor and the tooltip on the selected day. Default true. |
| `showRange` | boolean | true | Figma Show Range: the Range segmented control. Default true. |
| `data` | readonly ChartLineDatum[] |  | Not in Figma: the days. Default: Figma's sample week (Mon to Sun, this week and last week). |
| `min` | number | 1400 | Not in Figma: the value at the grid bottom. Default 1400 for the sample, else the smallest value or compare. |
| `max` | number | 3600 | Not in Figma: the value at the grid top. Default 3600 for the sample, else the largest value or compare. |
| `selectedIndex` | number |  | Not in Figma: the scrubbed day. Default: the day with the largest value. |
| `seriesLabel` | string | "This week" | Not in Figma: the legend name of this period. Default "This week". |
| `compareLabel` | string | "Last week" | Not in Figma: the legend name of the comparison period. Default "Last week". |
| `ranges` | readonly string[] | 1D | Not in Figma: the Range options. Default 1D, 1W, 1M, 3M, 1Y. |
| `range` | string |  | Not in Figma: the selected range (controlled). Default: internal, starting at "1W". |
| `onRangeChange` | (range: string) => void |  | Not in Figma: called with the range the user picks. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Line 15088:105 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| `Show Gridlines`, `Show Labels`, `Show Points`, `Show Tooltip`, `Show Range` | `showGridlines`, `showLabels`, `showPoints` (the point only), `showTooltip` (cursor and tooltip), `showRange` (all default true) |
| Range (Segmented Control, Size=Small, 1D 1W 1M 3M 1Y) | `ranges`, `range` (controlled; internal from 1W), `onRangeChange` |
| none in Figma | `data`, `min`, `max`, `selectedIndex` (default the largest value), `seriesLabel`, `compareLabel`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M50). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Line | Same: the Figma component has no Platform mode difference |

## Accessibility

The header, plot and legend are one image for screen readers with a generated summary: the title, the value, the context, both series day by day and the selected day. The Range control stays outside it, a normal segmented control. Pass `accessibilityLabel` to replace the summary.
