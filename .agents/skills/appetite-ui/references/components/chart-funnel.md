<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Funnel (`ChartFunnel`)

Figma: Chart / Funnel `15226:32`. Source: `src/components/ChartFunnel.tsx`.
`import { ChartFunnel } from '@appetite-ui/react-native';`

ChartFunnel shows how many people make it through each step of a flow.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); **not in Figma:** `data` { label, value, displayValue? } (default Figma's sample: Visited 12,480, Signed up 4,120, Activated 2,180, Subscribed 1,040; bar width = value / first value; the drop line between steps is computed, "↓ 67% drop"), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M60 (PROPOSAL P9)

## Usage

Steps are drawn widest first; each bar is its value over the first value and the drop line is computed from the previous step.

```tsx
import { ChartFunnel } from '@appetite-ui/react-native';

<ChartFunnel
label="Signup funnel" value="8.3% end to end" context="vs last month"
trend={{ value: '12.4%', direction: 'up', tone: 'positive' }}
data={[
    { label: 'Visited', value: 12480 },
    { label: 'Signed up', value: 4120 },
    { label: 'Activated', value: 2180 },
]}
/>
```

**Do:** Show the steps of a flow from the widest to the narrowest, with the drop between them.

**Don't:** Use it for categories that are not stages of one flow; use Chart / Bar - Horizontal.

SwiftUI (`AppetiteChartFunnel`):

```swift
AppetiteChartFunnel(label: "Order funnel", value: "23% end to end", context: "vs last month",
                    trend: AppetiteChartTrend(value: "4.1%", direction: .up, tone: .positive),
                    data: [AppetiteChartFunnelDatum(label: "Menu opened", value: 900), AppetiteChartFunnelDatum(label: "Added to basket", value: 360),
                           AppetiteChartFunnelDatum(label: "Ordered", value: 210)])
```

Jetpack Compose (`AppetiteChartFunnel`):

```kotlin
AppetiteChartFunnel(
    label = "Order funnel",
    value = "23% end to end",
    context = "vs last month",
    trend = ChartTrend("4.1%", TrendDirection.Up, TrendTone.Positive),
    data = listOf(ChartFunnelDatum("Menu opened", 900f), ChartFunnelDatum("Added to basket", 360f), ChartFunnelDatum("Ordered", 210f)),
)
```

Flutter (`ChartFunnel`):

```dart
const ChartFunnel(
label: 'Signup funnel',
value: '8.3% end to end',
context: 'vs last month',
trend: ChartTrend('12.4%', TrendDirection.up, TrendTone.positive),
data: <ChartFunnelDatum>[ChartFunnelDatum('Visited', 12480), ChartFunnelDatum('Signed up', 4120), ChartFunnelDatum('Subscribed', 1040)],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value, for example "8.3% end to end". |
| `context` | string |  | Figma Show Context + Context, for example "vs last month". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `data` | readonly ChartFunnelDatum[] |  | Not in Figma: the steps, widest first. Default: Figma's sample (Visited, Signed up, Activated, Subscribed). |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Funnel 15226:32 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| none in Figma | `data` { label, value, displayValue? }, `accessibilityLabel`, `style`, `testID` |

The chart fills its parent: bar widths scale with it. Without `data` it draws Figma's sample (Visited to Subscribed).

## Motion

Figma times an entrance for this chart (docs/motion.md M60). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Funnel | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context and each step with its value and drop. Not interactive.
