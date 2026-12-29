<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Bar - Horizontal (`ChartBarHorizontal`)

Figma: Chart / Bar - Horizontal `15203:43`. Source: `src/components/ChartBarHorizontal.tsx`.
`import { ChartBarHorizontal } from '@appetite-ui/react-native';`

ChartBarHorizontal ranks categories whose names are words, one row each.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); **not in Figma:** `data` { label, value, displayValue? } (default Figma's rows Direct to Email), `max` (229 for the sample, else the largest value), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M54 (PROPOSAL P9)

## Usage

Rows are drawn in the order given; sort them. The fill is value divided by max (default the largest value); displayValue sets the text at the row end.

```tsx
import { ChartBarHorizontal } from '@appetite-ui/react-native';

<ChartBarHorizontal
label="Top sources" value="9,410" context="vs last month"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
data={[
    { label: 'Direct', value: 3820 }, { label: 'Search', value: 2640 },
    { label: 'Social', value: 1480 }, { label: 'Referral', value: 940 },
]}
/>
```

**Do:** Rank categories whose names are words, sorted largest first.

**Don't:** Use it for dates or a time series; that is Chart / Bar.

SwiftUI (`AppetiteChartBarHorizontal`):

```swift
AppetiteChartBarHorizontal(label: "Top dishes", value: "2,510",
                           data: [AppetiteChartBarHorizontalDatum(label: "Pasta", value: 1240),
                                  AppetiteChartBarHorizontalDatum(label: "Salads", value: 860),
                                  AppetiteChartBarHorizontalDatum(label: "Soups", value: 410)])
```

Jetpack Compose (`AppetiteChartBarHorizontal`):

```kotlin
AppetiteChartBarHorizontal(
    label = "Top dishes",
    value = "2,510",
    data = listOf(ChartBarHorizontalDatum("Pasta", 1240f), ChartBarHorizontalDatum("Salads", 860f), ChartBarHorizontalDatum("Soups", 410f)),
)
```

Flutter (`ChartBarHorizontal`):

```dart
const ChartBarHorizontal(label: 'Top dishes', value: '2,510', data: <ChartBarHorizontalDatum>[
ChartBarHorizontalDatum('Pasta', 1240), ChartBarHorizontalDatum('Salads', 860), ChartBarHorizontalDatum('Soups', 410),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value. |
| `context` | string |  | Figma Show Context + Context, for example "vs last month". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly ChartBarHorizontalDatum[] |  | Not in Figma: the rows, in the order drawn. Default: Figma's sample (Direct, Search, Social, Referral, Email). |
| `max` | number | 229 | Not in Figma: the value of a full track. Default 229 for the sample, else the largest value. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Bar - Horizontal 15203:43 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| none in Figma | `data`, `max`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M54). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Bar - Horizontal | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and each row with its value. Not interactive.
