<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Bullet (`ChartBullet`)

Figma: Chart / Bullet `15222:91`. Source: `src/components/ChartBullet.tsx`.
`import { ChartBullet } from '@appetite-ui/react-native';`

ChartBullet compares several measures with their targets.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); **not in Figma:** `data` { label, value, target, displayValue?, onTrack? } (default Figma's sample, percent of the track: Revenue 78 / 70, Signups 92 / 70, Retention 54 / 70, NPS 66 / 60, Churn 38 / 60; green when value >= target, red below, `onTrack` overrides for lower-is-better measures in all four stacks, Bob 20 Nov 2026), `max` (100), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M59 (PROPOSAL P9)

## Usage

Each row has a value and a target in the same units; the bar is green when value reaches target (value >= target), red when not; pass onTrack per row for lower-is-better measures (churn, refunds). Same in every stack.

```tsx
import { ChartBullet } from '@appetite-ui/react-native';

<ChartBullet
label="Against target" value="3 of 5 on track"
data={[
    { label: 'Revenue', value: 78, target: 70 },
    { label: 'Retention', value: 54, target: 70 },
]}
/>
```

**Do:** Compare several measures with their targets, one row each.

**Don't:** Use it for one value without a target; use Chart / Gauge.

SwiftUI (`AppetiteChartBullet`):

```swift
AppetiteChartBullet(label: "Against target", value: "1 of 2 on track",
                    data: [AppetiteChartBulletDatum(label: "Orders", value: 420, target: 500, displayValue: "420"),
                           AppetiteChartBulletDatum(label: "Refunds", value: 12, target: 20, displayValue: "12", onTrack: true)],
                    max: 600)
```

Jetpack Compose (`AppetiteChartBullet`):

```kotlin
AppetiteChartBullet(
    label = "Against target",
    value = "1 of 2 on track",
    data = listOf(
        ChartBulletDatum("Orders", 420f, 500f, displayValue = "420"),
        ChartBulletDatum("Refunds", 12f, 20f, displayValue = "12", onTrack = true),
    ),
    max = 600f,
)
```

Flutter (`ChartBullet`):

```dart
const ChartBullet(label: 'Against target', value: '2 of 3 on track', data: <ChartBulletDatum>[
ChartBulletDatum('Revenue', 78, 70),
ChartBulletDatum('Signups', 92, 70),
ChartBulletDatum('Retention', 54, 70),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value, for example "3 of 5 on track". |
| `context` | string |  | Figma Show Context + Context, for example "vs last quarter". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly ChartBulletDatum[] |  | Not in Figma: the rows, in the order drawn. Default: Figma's sample (Revenue, Signups, Retention, NPS, Churn). |
| `max` | number | 100 | Not in Figma: the value of a full track. Default 100. |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Bullet 15222:91 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| none in Figma | `data` { label, value, target, displayValue?, onTrack? }, `max`, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: bar and tick positions scale with the width and round to whole points. Without `data` it draws Figma's sample (Revenue, Signups, Retention, NPS, Churn).

## Motion

Figma times an entrance for this chart (docs/motion.md M59). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Bullet | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and each row with its value and target. Not interactive.
