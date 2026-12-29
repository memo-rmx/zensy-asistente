<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Radar (`ChartRadar`)

Figma: Chart / Radar `15225:32`. Source: `src/components/ChartRadar.tsx`.
`import { ChartRadar } from '@appetite-ui/react-native';`

ChartRadar compares one profile across several axes that share a scale.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); **not in Figma:** `data` { label, value, displayValue? } (axes clockwise from the top, three or more; default Figma's sample: Pace 86, Shot 78, Pass 81, Drib 84, Def 62, Phys 74), `max` (100: the outer ring; rings at 25 / 50 / 75 / 100 %, radius 96, centre 126 down), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M63 (PROPOSAL P9)

## Usage

Axes run clockwise from the top; each value is drawn as its share of max on that axis.

```tsx
import { ChartRadar } from '@appetite-ui/react-native';

<ChartRadar
label="Squad profile" value="78 overall" context="vs last season"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
data={[
    { label: 'Pace', value: 86 }, { label: 'Shot', value: 78 }, { label: 'Pass', value: 81 },
    { label: 'Drib', value: 84 }, { label: 'Def', value: 62 }, { label: 'Phys', value: 74 },
]}
/>
```

**Do:** Compare one profile across five to seven axes that share a scale.

**Don't:** Use it for a trend over time; use Chart / Line.

SwiftUI (`AppetiteChartRadar`):

```swift
AppetiteChartRadar(label: "Review scores", value: "7 out of 10",
                   data: [AppetiteChartRadarDatum(label: "Taste", value: 9), AppetiteChartRadarDatum(label: "Speed", value: 6),
                          AppetiteChartRadarDatum(label: "Price", value: 7), AppetiteChartRadarDatum(label: "Size", value: 5),
                          AppetiteChartRadarDatum(label: "Look", value: 8)],
                   max: 10)
```

Jetpack Compose (`AppetiteChartRadar`):

```kotlin
AppetiteChartRadar(
    label = "Review scores",
    value = "7 out of 10",
    data = listOf(
        ChartRadarDatum("Taste", 9f), ChartRadarDatum("Speed", 6f), ChartRadarDatum("Price", 7f),
        ChartRadarDatum("Size", 5f), ChartRadarDatum("Look", 8f),
    ),
    max = 10f,
)
```

Flutter (`ChartRadar`):

```dart
const ChartRadar(label: 'Squad profile', value: '78 overall', data: <ChartRadarDatum>[
ChartRadarDatum('Pace', 86), ChartRadarDatum('Shot', 78), ChartRadarDatum('Pass', 81),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value, for example "78 overall". |
| `context` | string |  | Figma Show Context + Context, for example "vs last season". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly ChartRadarDatum[] |  | Not in Figma: the axes, clockwise from the top (three or more). Default: Figma's sample (Pace, Shot, Pass, Drib, Def, Phys). |
| `max` | number | 100 | Not in Figma: the value at the outer ring. Default 100. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Radar 15225:32 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| none in Figma | `data` { label, value, displayValue? }, `max`, `accessibilityLabel`, `style`, `testID` |

The web is 192 wide (outer radius 96) and centered on the chart's width; it has as many sides as there are axes (three or more). Without `data` it draws Figma's sample, a hexagon.

## Motion

Figma times an entrance for this chart (docs/motion.md M63). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Radar | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and every axis with its value. Not interactive.
