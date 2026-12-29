<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Waterfall (`ChartWaterfall`)

Figma: Chart / Waterfall `15225:49`. Source: `src/components/ChartWaterfall.tsx`.
`import { ChartWaterfall } from '@appetite-ui/react-native';`

ChartWaterfall bridges a start total to an end total through its gains and losses.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); **not in Figma:** `data` { label, value, total?, displayValue? } (default Figma's MRR bridge; texts compact k, changes signed, U+2212 minus), `max` (10000 for the sample, else the highest running level), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M55 (PROPOSAL P9)

## Usage

Mark the start and end with total: true; every other step is a change (negative for a loss). Texts default to compact thousands, changes signed.

```tsx
import { ChartWaterfall } from '@appetite-ui/react-native';

<ChartWaterfall
label="Net change" value="+1,860" context="MRR this quarter"
trend={{ value: '38.8%', direction: 'up', tone: 'positive' }}
data={[
    { label: 'Start', value: 4800, total: true }, { label: 'New', value: 3600 },
    { label: 'Churn', value: -2000 }, { label: 'End', value: 6400, total: true },
]}
/>
```

**Do:** Bridge a start total to an end total through its gains and losses.

**Don't:** Use it for values that do not add up from start to end.

SwiftUI (`AppetiteChartWaterfall`):

```swift
AppetiteChartWaterfall(label: "Net change", value: "3,700",
                       data: [AppetiteChartWaterfallDatum(label: "Start", value: 5200, total: true),
                              AppetiteChartWaterfallDatum(label: "New", value: 900),
                              AppetiteChartWaterfallDatum(label: "Churn", value: -2400),
                              AppetiteChartWaterfallDatum(label: "End", value: 3700, total: true)])
```

Jetpack Compose (`AppetiteChartWaterfall`):

```kotlin
AppetiteChartWaterfall(
    label = "Net change",
    value = "3,700",
    data = listOf(
        ChartWaterfallDatum("Start", 5200f, total = true),
        ChartWaterfallDatum("New", 900f),
        ChartWaterfallDatum("Churn", -2400f),
        ChartWaterfallDatum("End", 3700f, total = true),
    ),
)
```

Flutter (`ChartWaterfall`):

```dart
const ChartWaterfall(label: 'Net change', value: '3,700', data: <ChartWaterfallDatum>[
ChartWaterfallDatum('Start', 5200, total: true),
ChartWaterfallDatum('New', 900),
ChartWaterfallDatum('Churn', -2400),
ChartWaterfallDatum('End', 3700, total: true),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value. |
| `context` | string |  | Figma Show Context + Context, for example "MRR this quarter". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly ChartWaterfallDatum[] |  | Not in Figma: the steps. Default: Figma's MRR bridge (Start, New, Upsell, Downsell, Churn, End). |
| `max` | number | 10000 | Not in Figma: the level at the grid top. Default 10000 for the sample, else the highest running level. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Waterfall 15225:49 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| _Chart Grid (always shown) | always drawn |
| none in Figma | `data`, `max`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M55). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Waterfall | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and every step with its amount. Not interactive.
