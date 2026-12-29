<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Sparkline (`Sparkline`)

Figma: Sparkline `15091:126`. Source: `src/components/Sparkline.tsx`.
`import { Sparkline } from '@appetite-ui/react-native';`

Sparkline shows the shape of a metric over time, next to the number it belongs to.

## Figma property → prop

Trend → `trend` ('up' default; native: the TrendDirection enum shared with Trend Chip); Show Dot → `showDot` (true default); **not in Figma:** `data` (values, oldest first; without it Figma's drawn shape per Trend), `min`, `max`, `accessibilityLabel`, `style`, `testID`; one image element, not interactive; 64 x 20, line 1.5, dot 4; smooth line is Figma's Catmull-Rom curve (shared chartCurve)

## Usage

```tsx
import { Sparkline } from '@appetite-ui/react-native';

<Sparkline />
<Sparkline trend="down" data={[4.1, 3.9, 4.0, 3.2, 3.4, 2.8, 2.5]} />
```

It carries shape, not values: put it next to the number it belongs to. Without `data` it draws Figma's line for the trend.

**Do:** Put it next to the number it belongs to, in a metric card or a table cell, with the trend from what the number did.

**Don't:** Use it alone to show values; it carries shape only, use a chart with axes for that.

SwiftUI (`AppetiteSparkline`):

```swift
HStack(spacing: 8) {
    AppetiteSparkline(trend: .up, data: [12, 14, 13, 17, 16, 19, 21])
    AppetiteSparkline(trend: .down, showDot: false)
}
```

Jetpack Compose (`AppetiteSparkline`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AppetiteSparkline(trend = TrendDirection.Up, data = listOf(12.0, 14.0, 13.0, 17.0, 16.0, 19.0, 21.0))
    AppetiteSparkline(trend = TrendDirection.Down, showDot = false)
}
```

Flutter (`Sparkline`):

```dart
const Row(
spacing: apSpace2,
children: <Widget>[
    Sparkline(trend: TrendDirection.up, data: <double>[12, 14, 13, 17, 16, 19, 21]),
    Sparkline(trend: TrendDirection.down, showDot: false),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `trend` | 'up' \| 'down' \| 'flat' | "up" | Figma Trend. Default "up" (Figma's default). Sets the color; the shape comes from `data`. |
| `showDot` | boolean | true | Figma Show Dot: the dot on the last point. Default true. |
| `data` | readonly number[] |  | Values, oldest first (two or more). Not in Figma: without it the line is Figma's drawn shape for the trend. |
| `min` | number |  | Domain bottom. Not in Figma. Default: the smallest value. |
| `max` | number |  | Domain top. Not in Figma. Default: the largest value. |
| `accessibilityLabel` | string |  | Defaults to "Trend up", "Trend down" or "Trend flat", plus "from <first> to <last>" when `data` is given. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Sparkline 15091:126 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Trend` Up, Down, Flat | `trend` (up default, as in Figma): the color |
| `Show Dot` | `showDot` (true default, as in Figma) |
| none in Figma | `data`, `min`, `max`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same line on iOS and Material: 64 x 20 pt, a 1.5 pt smooth line and a 4 pt dot on the last point. Up is state/success/base-500, Down state/error/base-500, Flat fg/sub-700. Not interactive.

## Accessibility

Read as one image, "Trend up", "Trend down" or "Trend flat", plus "from first to last" when `data` is given (`accessibilityLabel` replaces it). Say the metric in the label when the number next to it is not read first.
