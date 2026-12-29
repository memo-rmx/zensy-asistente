<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Candlestick (`ChartCandlestick`)

Figma: Chart / Candlestick `15223:96`. Source: `src/components/ChartCandlestick.tsx`.
`import { ChartCandlestick } from '@appetite-ui/react-native';`

ChartCandlestick shows daily open, high, low and close, with a 7-day average and the last price.

## Figma property → prop

Show Header → `showHeader` (true default); Label → `label`; Value → `value`; Show Context + Context → `context` (the row shows when `context` or `trend` is set); nested Trend Chip `15092:103` Value, Direction, Tone → `trend` { value, direction, tone } (the exported TrendChip); Show Gridlines → `showGridlines` (true default: the price lines; the axis texts stay); **not in Figma:** `data` { open, high, low, close, label? } (default Figma's 24 candles), `ticks` (56000 to 59000), `formatValue` (default compact k, ".0" dropped), 7-day average window (constant), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M56 (PROPOSAL P9)

## Usage

ticks sets the price axis (lowest first; the first and last are its ends). label on a candle puts a date under it. formatValue sets the axis and tag texts.

```tsx
import { ChartCandlestick } from '@appetite-ui/react-native';

<ChartCandlestick
label="BTC / EUR" value="58,420" context="this month"
trend={{ value: '4.5%', direction: 'up', tone: 'positive' }}
data={candles} // { open, high, low, close, label? }[], oldest first
ticks={[56000, 57000, 58000, 59000]}
/>
```

**Do:** Show daily open, high, low and close of a price, with the last price tagged.

**Don't:** Use it for a single value per day; use Chart / Line.

SwiftUI (`AppetiteChartCandlestick`):

```swift
AppetiteChartCandlestick(label: "BTC / EUR", value: "58,420", context: "this month",
                         trend: AppetiteChartTrend(value: "4.5%", direction: .up, tone: .positive))
```

Jetpack Compose (`AppetiteChartCandlestick`):

```kotlin
AppetiteChartCandlestick(label = "BTC / EUR", value = "58,420", context = "this month", trend = ChartTrend("4.5%", TrendDirection.Up, TrendTone.Positive))
```

Flutter (`ChartCandlestick`):

```dart
const ChartCandlestick(label: 'BTC / EUR', value: '58,420', context: 'this month', trend: ChartTrend('4.5%', TrendDirection.up, TrendTone.positive))
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showHeader` | boolean | true | Figma Show Header. Default true. |
| `label` | string |  | Figma Label: the title. |
| `value` | string |  | Figma Value: the big value. |
| `context` | string |  | Figma Show Context + Context, for example "this month". |
| `trend` | ChartTrend |  | The Trend Chip in the header's context row (Figma Trend Chip Value, Direction, Tone). |
| `showGridlines` | boolean | true | Figma Show Gridlines: the price lines (the axis texts stay). Default true. |
| `data` | readonly ChartCandlestickDatum[] |  | Not in Figma: the candles, oldest first. Default: Figma's 24 September candles. |
| `ticks` | readonly number[] | 56000 | Not in Figma: the axis prices, lowest first; the first and last are the axis ends. Default 56000 to 59000. |
| `formatValue` | (price: number) => string | compact | Not in Figma: price text for the axis and the tag. Default compact thousands ("58.4k"). |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Candlestick 15223:96 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Header`, `Label`, `Value` | `showHeader` (default true), `label`, `value` |
| `Show Context` + `Context`; nested Trend Chip `Value`, `Direction`, `Tone` | `context`; `trend` { value, direction 'up' \| 'down' \| 'flat', tone 'positive' \| 'negative' \| 'neutral' } (the row shows when either is set) |
| `Show Gridlines` | `showGridlines` (default true): the price lines; the axis texts stay |
| none in Figma | `data`, `ticks`, `formatValue`, `accessibilityLabel`, `style`, `testID`; the 7-day average window is fixed |

The chart fills its parent: x positions scale with the width, heights follow Figma. Without `data` it draws Figma's sample. Colors come from the theme; there is no color prop.

## Motion

Figma times an entrance for this chart (docs/motion.md M56). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Candlestick | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value, the context, the number of candles, first and last price, low and high, and the last price. Not interactive.
