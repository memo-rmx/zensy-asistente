<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Bar - Grouped (`ChartBarGrouped`)

Figma: Chart / Bar - Grouped `15222:45`. Source: `src/components/ChartBarGrouped.tsx`.
`import { ChartBarGrouped } from '@appetite-ui/react-native';`

ChartBarGrouped compares this period with the last, two bars per category.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Show Gridlines → `showGridlines`; Show Legend → `showLegend` (true default); **not in Figma:** `data` { label, value, compare } (default Figma's heights), `max` (136 for the sample, else the largest value or compare), `seriesLabel` (This week), `compareLabel` (Last week), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M52 (PROPOSAL P9)

## Usage

Never more than two series: a third bar in a column is too thin to read. Bar height is value divided by max (default the largest value or compare).

```tsx
import { ChartBarGrouped } from '@appetite-ui/react-native';

<ChartBarGrouped
label="Orders this week vs last" value="1,284" context="vs last week"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
data={[
    { label: 'Mon', value: 62, compare: 48 }, { label: 'Tue', value: 78, compare: 66 },
    { label: 'Wed', value: 54, compare: 60 }, { label: 'Thu', value: 96, compare: 72 },
]}
/>
```

**Do:** Compare this period against the last, two bars per category.

**Don't:** Group more than two series; a third bar is too thin to read.

SwiftUI (`AppetiteChartBarGrouped`):

```swift
AppetiteChartBarGrouped(label: "Orders this year vs last", value: "630",
                        data: [AppetiteChartBarGroupedDatum(label: "Q1", value: 120, compare: 90),
                               AppetiteChartBarGroupedDatum(label: "Q2", value: 140, compare: 150)],
                        seriesLabel: "2026", compareLabel: "2025")
```

Jetpack Compose (`AppetiteChartBarGrouped`):

```kotlin
AppetiteChartBarGrouped(
    label = "Orders this year vs last",
    value = "630",
    data = listOf(ChartBarGroupedDatum("Q1", 120f, 90f), ChartBarGroupedDatum("Q2", 140f, 150f)),
    seriesLabel = "2026",
    compareLabel = "2025",
)
```

Flutter (`ChartBarGrouped`):

```dart
const ChartBarGrouped(
label: 'Orders this year vs last',
value: '630',
data: <ChartBarGroupedDatum>[ChartBarGroupedDatum('Q1', 120, 90), ChartBarGroupedDatum('Q2', 140, 150)],
seriesLabel: '2026',
compareLabel: '2025',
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
| `showLegend` | boolean | true | Figma Show Legend. Default true. |
| `data` | readonly ChartBarGroupedDatum[] |  | Not in Figma: the categories. Default: Figma's sample week. |
| `max` | number | 136 | Not in Figma: the value at the grid top. Default 136 for the sample, else the largest value or compare. |
| `seriesLabel` | string | "This week" | Not in Figma: the legend name of this period. Default "This week". |
| `compareLabel` | string | "Last week" | Not in Figma: the legend name of the comparison period. Default "Last week". |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Bar - Grouped 15222:45 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| `Show Gridlines`, `Show Legend` | `showGridlines`, `showLegend` (both default true) |
| none in Figma | `data`, `max`, `seriesLabel`, `compareLabel`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M52). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Bar - Grouped | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and each category with both values. Not interactive.
