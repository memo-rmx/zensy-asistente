<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Bar - Stacked (`ChartBarStacked`)

Figma: Chart / Bar - Stacked `15202:55`. Source: `src/components/ChartBarStacked.tsx`.
`import { ChartBarStacked } from '@appetite-ui/react-native';`

ChartBarStacked splits each column total into up to three parts.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Show Gridlines → `showGridlines` (true default); **not in Figma:** `data` { label, values (bottom first) } (default Figma's heights), `series` (Direct, Search, Social), `max` (132 for the sample, else the largest column total; segment height v / max x (136 - 2 (k - 1))), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M53 (PROPOSAL P9)

## Usage

values lists the parts bottom first. Use at most three: past that a reader cannot compare the middle bands. The tallest column total (or max) fills the grid, gaps included.

```tsx
import { ChartBarStacked } from '@appetite-ui/react-native';

<ChartBarStacked
label="Sessions by channel" value="48,120" context="vs last week"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
series={['Direct', 'Search', 'Social']}
data={[
    { label: 'Mon', values: [21, 13, 9] }, { label: 'Tue', values: [24, 31, 14] },
    { label: 'Wed', values: [47, 25, 13] }, { label: 'Thu', values: [18, 21, 13] },
]}
/>
```

**Do:** Split each column total into at most three parts.

**Don't:** Stack four or more parts; the middle bands cannot be compared.

SwiftUI (`AppetiteChartBarStacked`):

```swift
AppetiteChartBarStacked(label: "Visitors", value: "185",
                        data: [AppetiteChartBarStackedDatum(label: "Q1", values: [30, 50]), AppetiteChartBarStackedDatum(label: "Q2", values: [45, 60])],
                        series: ["New", "Returning"])
```

Jetpack Compose (`AppetiteChartBarStacked`):

```kotlin
AppetiteChartBarStacked(
    label = "Visitors",
    value = "185",
    data = listOf(ChartBarStackedDatum("Q1", listOf(30f, 50f)), ChartBarStackedDatum("Q2", listOf(45f, 60f))),
    series = listOf("New", "Returning"),
)
```

Flutter (`ChartBarStacked`):

```dart
const ChartBarStacked(
label: 'Visitors',
value: '185',
data: <ChartBarStackedDatum>[ChartBarStackedDatum('Q1', <double>[30, 50]), ChartBarStackedDatum('Q2', <double>[45, 60])],
series: <String>['New', 'Returning'],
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
| `data` | readonly ChartBarStackedDatum[] |  | Not in Figma: the columns. Default: Figma's sample week. |
| `series` | readonly string[] | Direct | Not in Figma: the legend names, bottom series first. Default Direct, Search, Social. |
| `max` | number | 132 | Not in Figma: the column total at the grid top. Default 132 for the sample, else the largest total. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Bar - Stacked 15202:55 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| `Show Gridlines` | `showGridlines` (default true); the legend is always shown, as in Figma |
| none in Figma | `data`, `series`, `max`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M53). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Bar - Stacked | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and each column's parts and total. Not interactive.
