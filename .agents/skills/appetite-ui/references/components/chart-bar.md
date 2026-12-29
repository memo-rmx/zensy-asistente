<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Bar (`ChartBar`)

Figma: Chart / Bar `15086:72`. Source: `src/components/ChartBar.tsx`.
`import { ChartBar } from '@appetite-ui/react-native';`

ChartBar compares a few values side by side, one column each, with an optional average line. Data comes from props; colors come from the theme.

## Figma property → prop

Show Header → `showHeader` (default true); Label → `label`; Value → `value`; Show Context + Context → `context`; Trend Chip → `trend` { value, direction, tone }; Show Gridlines → `showGridlines` (default true); Show Track → `showTrack` (default false); Average + Average Value → `average` (number, data units) + `averageLabel`; columns → `data[]` { label, value (number), displayValue, showValue, tone ('brand' default), emphasis ('soft' default) }; also `max`, `accessibilityLabel`, `style`, `testID`

## Usage

Columns default to Tone brand and Emphasis soft; mark the one to stand out as solid. Bar height is value divided by max (default the largest value).

```tsx
import { ChartBar } from '@appetite-ui/react-native';

<ChartBar
label="Hours logged" value="41 h" context="vs last week"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
average={6} averageLabel="Avg 6"
data={[
    { label: 'Mon', value: 3 }, { label: 'Tue', value: 6 }, { label: 'Wed', value: 2 },
    { label: 'Thu', value: 8 }, { label: 'Fri', value: 7 },
    { label: 'Sat', value: 11, emphasis: 'solid', showValue: true }, { label: 'Sun', value: 4 },
]}
/>
```

**Do:** Compare a few values side by side and give the chart an accessibility summary.

**Don't:** Pass series colors; the theme colors every series.

SwiftUI (`AppetiteChartBar`):

```swift
AppetiteChartBar(data: [
    AppetiteChartBarDatum(label: "Mon", value: 3), AppetiteChartBarDatum(label: "Tue", value: 5),
    AppetiteChartBarDatum(label: "Wed", value: 2), AppetiteChartBarDatum(label: "Thu", value: 6),
], label: "Workouts", value: "16")
```

Jetpack Compose (`AppetiteChartBar`):

```kotlin
AppetiteChartBar(data = listOf(
    ChartBarDatum("Mon", 3f), ChartBarDatum("Tue", 5f), ChartBarDatum("Wed", 2f), ChartBarDatum("Thu", 6f),
), label = "Workouts", value = "16")
```

Flutter (`ChartBar`):

```dart
const ChartBar(data: <ChartBarDatum>[
ChartBarDatum('Mon', 3), ChartBarDatum('Tue', 5), ChartBarDatum('Wed', 2), ChartBarDatum('Thu', 6),
], label: 'Workouts', value: '16')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `showGridlines` | boolean | true | Figma Show Gridlines. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value. |
| `showTrack` | boolean | false | Figma Show Track. Default false. |
| `average` | number |  | Figma Average: where the average line sits, in the columns' units. The line shows when this is set. |
| `averageLabel` | string |  | Figma Average Value, for example "Avg 1.7k". |
| `context` | string |  | Figma Show Context + Context, for example "vs last week". |
| `trend` | ChartBarTrend |  | The Trend Chip in the header's context row. |
| `data` (required) | readonly ChartBarDatum[] |  |  |
| `max` | number |  | The value at the top of the grid. Default: the largest value in data. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Bar 15086:72 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } |
| `Show Gridlines`, `Show Track` | `showGridlines` (default true), `showTrack` (default false) |
| `Average` + `Average Value` | `average` (a number in the data units: the line shows when set) + `averageLabel` |
| _Chart Column `Label`, `Value`, `Show Value` | `data[].label`, `data[].value` (number) and `data[].displayValue`, `data[].showValue` |
| _Chart Column `Tone` Brand \| Neutral \| Success \| Error, `Emphasis` Solid \| Soft | `data[].tone` (default 'brand'), `data[].emphasis` (default 'soft') |

In Figma the bar heights and the average line are placed by hand; in code they follow the data. Trend Chip is drawn inside ChartBar and is not a separate component in 1.0. Brand bars use chart/series-1, which follows the brand color.

## Platform

ChartBar looks the same on both conventions.

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Bar | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context, every column ("Mon 1.2k") and the average. Pass `accessibilityLabel` to replace it. Not interactive, so it has no touch target.
