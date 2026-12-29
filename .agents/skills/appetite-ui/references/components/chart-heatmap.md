<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Heatmap (`ChartHeatmap`)

Figma: Chart / Heatmap `15205:32`. Source: `src/components/ChartHeatmap.tsx`.
`import { ChartHeatmap } from '@appetite-ui/react-native';`

ChartHeatmap shows activity over weeks as a grid of cells, darker where there was more.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Level 0 to 4 of every _Chart Cell → the numbers 0 to 4 in `data`; **not in Figma:** `data` (weeks, oldest first, each up to seven levels Monday first; default Figma's sample, 13 weeks, 58 of 91 days above level 0; cells square, pitch = (width - 39 + 3) / weeks, 25 at 361), `months` { label, week } (default Jul 0, Aug 4, Sep 9 for the sample), `rowLabels` { label, row } (default Mon, Wed, Fri, Sun), `lessLabel` / `moreLabel` ("Less", "More"), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M61 (PROPOSAL P9)

## Usage

Each week is a column of up to seven levels, Monday first; the cells stay square and the grid fills the width.

```tsx
import { ChartHeatmap } from '@appetite-ui/react-native';

<ChartHeatmap
label="Active days" value="58 of 91" context="Longest streak 12 days"
months={[{ label: 'Oct', week: 0 }, { label: 'Nov', week: 4 }]}
data={[
    [1, 2, 0, 3, 4, 0, 0],
    [0, 1, 2, 2, 3, 1, 0],
    [2, 3, 3, 4, 4, 2, 1],
]}
/>
```

**Do:** Show activity over weeks as five levels of one brand color, with the busiest cells darkest.

**Don't:** Use it for exact values; use Chart / Bar, which can label them.

SwiftUI (`AppetiteChartHeatmap`):

```swift
AppetiteChartHeatmap(label: "Active days", value: "21 of 28", context: "Longest streak 6 days",
                     data: [[1, 2, 0, 3, 4, 0, 0], [0, 1, 2, 2, 3, 1, 0], [2, 3, 3, 4, 4, 2, 1], [0, 0, 1, 2, 1, 0, 0]],
                     months: [AppetiteChartHeatmapMonth(label: "Oct", week: 0)])
```

Jetpack Compose (`AppetiteChartHeatmap`):

```kotlin
// One list of seven levels (0 to 4, Monday first) per week, oldest week first; the cell size follows the width.
AppetiteChartHeatmap(
    label = "Active days",
    value = "Last 13 weeks",
    data = List(13) { week -> List(7) { day -> (week + day) % 5 } },
    months = listOf(ChartHeatmapMonth("Jul", 0), ChartHeatmapMonth("Aug", 4)),
)
```

Flutter (`ChartHeatmap`):

```dart
// One list of seven levels (0 to 4, Monday first) per week, oldest week first; the cell size follows the width.
return ChartHeatmap(
label: 'Active days',
value: 'Last 13 weeks',
data: <List<int>>[for (int week = 0; week < 13; week++) <int>[for (int day = 0; day < 7; day++) (week + day) % 5]],
months: const <ChartHeatmapMonth>[ChartHeatmapMonth('Jul', 0), ChartHeatmapMonth('Aug', 4)],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value, for example "58 of 91". |
| `context` | string |  | Figma Show Context + Context, for example "Longest streak 12 days". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly (readonly ChartHeatmapLevel[])[] |  | Not in Figma: the weeks, oldest first; each is up to seven levels, Monday first. Default: Figma's sample (13 weeks). |
| `months` | readonly ChartHeatmapMonth[] |  | Not in Figma: the month labels: Jul, Aug, Sep when `data` is not passed, else none. |
| `rowLabels` | readonly ChartHeatmapRowLabel[] | Mon | Not in Figma: the weekday labels. Default Mon, Wed, Fri, Sun. |
| `lessLabel` | string | "Less" | Not in Figma: the scale's start text. Default "Less". |
| `moreLabel` | string | "More" | Not in Figma: the scale's end text. Default "More". |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Heatmap 15205:32 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| _Chart Cell `Level` 0 to 4 | the numbers 0 to 4 in `data` |
| none in Figma | `data`, `months`, `rowLabels`, `lessLabel`, `moreLabel`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: the cell pitch is (width - 39 + 3) / weeks, so cells stay square (22 on 25 at 361). Without `data` it draws Figma's sample, 13 weeks from July (58 of 91 days with activity).

## Motion

Figma times an entrance for this chart (docs/motion.md M61). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Heatmap | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and how many days have activity. Not interactive.
