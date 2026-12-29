<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Area (`ChartArea`)

Figma: Chart / Area `15202:32`. Source: `src/components/ChartArea.tsx`.
`import { ChartArea } from '@appetite-ui/react-native';`

ChartArea shows channels that share one total: each band is a series, the top line is the total.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Show Gridlines → `showGridlines`; Show Labels → `showLabels`; Show Tooltip → `showTooltip` (cursor, point and tooltip); Show Range → `showRange` (all true default); Range tabs → `ranges` + `range` + `onRangeChange` (as ChartLine); **not in Figma:** `data` { label, values (bottom series first), displayValue? } (default Figma's week), `series` (Organic, Paid, Referral), `max` (3800 for the sample, else the largest total), `selectedIndex` (default the largest total), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element, the Range control outside it; motion M51 (PROPOSAL P9)

## Usage

values lists one number per series, bottom series first. Without data it draws Figma's sample week; with data the top of the grid is the largest total (pass max for headroom).

```tsx
import { ChartArea } from '@appetite-ui/react-native';

<ChartArea
label="Active users" value="2,940" context="vs last week"
trend={{ value: '8.1%', direction: 'up', tone: 'positive' }}
series={['Organic', 'Paid', 'Referral']}
data={[
    { label: 'Mon', values: [1100, 620, 380] }, { label: 'Tue', values: [1250, 700, 420] },
    { label: 'Wed', values: [1180, 650, 400] }, { label: 'Thu', values: [1400, 820, 520] },
]}
max={3800}
/>
```

**Do:** Show channels that add up to one total, bottom series the largest and steadiest.

**Don't:** Stack series that do not add up to a meaningful total.

SwiftUI (`AppetiteChartArea`):

```swift
AppetiteChartArea(label: "Active users", value: "2,940", showRange: false,
                  data: [AppetiteChartAreaDatum(label: "Q1", values: [40, 10]), AppetiteChartAreaDatum(label: "Q2", values: [52, 14]),
                         AppetiteChartAreaDatum(label: "Q3", values: [61, 22])],
                  series: ["Free", "Paid"])
```

Jetpack Compose (`AppetiteChartArea`):

```kotlin
AppetiteChartArea(
    label = "Active users",
    value = "2,940",
    showRange = false,
    data = listOf(ChartAreaDatum("Q1", listOf(40f, 10f)), ChartAreaDatum("Q2", listOf(52f, 14f)), ChartAreaDatum("Q3", listOf(61f, 22f))),
    series = listOf("Free", "Paid"),
)
```

Flutter (`ChartArea`):

```dart
const ChartArea(
label: 'Active users',
value: '2,940',
showRange: false,
data: <ChartAreaDatum>[
    ChartAreaDatum('Q1', <double>[40, 10]), ChartAreaDatum('Q2', <double>[52, 14]), ChartAreaDatum('Q3', <double>[61, 22]),
],
series: <String>['Free', 'Paid'],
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
| `showTooltip` | boolean | true | Figma Show Tooltip: the cursor, the point and the tooltip on the selected day. Default true. |
| `showRange` | boolean | true | Figma Show Range: the Range segmented control. Default true. |
| `data` | readonly ChartAreaDatum[] |  | Not in Figma: the days. Default: Figma's sample week (Organic, Paid, Referral). |
| `series` | readonly string[] | Organic | Not in Figma: the legend names, bottom series first. Default Organic, Paid, Referral. |
| `max` | number | 3800 | Not in Figma: the total at the grid top. Default 3800 for the sample, else the largest total. |
| `selectedIndex` | number |  | Not in Figma: the scrubbed day. Default: the day with the largest total. |
| `ranges` | readonly string[] | 1D | Not in Figma: the Range options. Default 1D, 1W, 1M, 3M, 1Y. |
| `range` | string |  | Not in Figma: the selected range (controlled). Default: internal, starting at "1W". |
| `onRangeChange` | (range: string) => void |  | Not in Figma: called with the range the user picks. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Area 15202:32 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| `Show Gridlines`, `Show Labels`, `Show Tooltip`, `Show Range` | `showGridlines`, `showLabels`, `showTooltip` (cursor, point and tooltip), `showRange` (all default true) |
| Range (Segmented Control, Size=Small) | `ranges`, `range`, `onRangeChange` (as ChartLine) |
| none in Figma | `data`, `series`, `max`, `selectedIndex` (default the largest total), `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M51). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Area | Same: the Figma component has no Platform mode difference |

## Accessibility

The header, plot and legend are one image for screen readers with a generated summary: the title, the value, the context, every series and the total day by day, and the selected day. The Range control stays outside it. Pass `accessibilityLabel` to replace the summary.
