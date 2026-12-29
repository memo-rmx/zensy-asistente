<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Gauge (`ChartGauge`)

Figma: Chart / Gauge `15222:32`. Source: `src/components/ChartGauge.tsx`.
`import { ChartGauge } from '@appetite-ui/react-native';`

ChartGauge shows one reading against a scale, such as storage used.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); **not in Figma:** `reading` (default 64 of `min` 0 to `max` 100: Figma's sample, the arc ends at 0.64 of the half circle), `readout` (default the share, "64%"), `readoutLabel` ("of 100 GB" for the sample), `minLabel`, `maxLabel` ("0", "100 GB" for the sample, else min and max), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M58 (PROPOSAL P9)

## Usage

reading sits between min and max (default 0 to 100); the middle text defaults to the share of the scale.

```tsx
import { ChartGauge } from '@appetite-ui/react-native';

<ChartGauge
label="Storage used" value="64.2 GB" context="of 100 GB"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
reading={64}
/>
```

**Do:** Show one reading against a fixed scale, with the unit in the middle.

**Don't:** Use it for a trend over time; use Chart / Line.

SwiftUI (`AppetiteChartGauge`):

```swift
AppetiteChartGauge(label: "Calories", value: "1,240 kcal", context: "today",
                   trend: AppetiteChartTrend(value: "6.2%", direction: .up, tone: .positive),
                   reading: 1240, max: 2000, readoutLabel: "of 2,000 kcal")
```

Jetpack Compose (`AppetiteChartGauge`):

```kotlin
AppetiteChartGauge(
    label = "Calories",
    value = "1,240 kcal",
    context = "today",
    trend = ChartTrend("6.2%", TrendDirection.Up, TrendTone.Positive),
    reading = 1240f,
    max = 2000f,
    readoutLabel = "of 2,000 kcal",
)
```

Flutter (`ChartGauge`):

```dart
const ChartGauge(label: 'Calories', value: '1,240 kcal', reading: 1240, max: 2000, readoutLabel: 'of 2,000 kcal')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value, for example "64.2 GB". |
| `context` | string |  | Figma Show Context + Context, for example "of 100 GB". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `reading` | number | Figma's | Not in Figma: where the arc ends, between min and max. Default Figma's sample, 64 of 0 to 100. |
| `min` | number | 0 | Not in Figma: the scale's start. Default 0. |
| `max` | number | 100 | Not in Figma: the scale's end. Default 100. |
| `readout` | string | the | Not in Figma: the text in the middle (Figma's readout Value). Default the share of the scale, "64%". |
| `readoutLabel` | string | "of 100 GB" | Not in Figma: the small text under the readout (Figma's Range). Default "of 100 GB" for the sample, else none. |
| `minLabel` | string | "0" | Not in Figma: the text under the arc's start (Figma's Min). Default "0" for the sample, else min. |
| `maxLabel` | string | "100 GB" | Not in Figma: the text under the arc's end (Figma's Max). Default "100 GB" for the sample, else max. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Gauge 15222:32 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| none in Figma (the readout, range and scale ends are text layers) | `reading`, `min`, `max`, `readout`, `readoutLabel`, `minLabel`, `maxLabel`, `accessibilityLabel`, `style`, `testID` |

The gauge fills its parent's width and centers its 240 wide arc. Without `reading` it draws Figma's sample (64 of 0 to 100 with the texts "64%", "of 100 GB", "0" and "100 GB").

## Motion

Figma times an entrance for this chart (docs/motion.md M58). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Gauge | Same: the Figma component has no Platform mode difference |

## Accessibility

The gauge is one image for screen readers with a generated summary: the title, the value, the context, the readout and the scale. Not interactive.
