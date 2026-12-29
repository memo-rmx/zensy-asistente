<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Trend Chip (`TrendChip`)

Figma: Trend Chip `15092:103`. Source: `src/components/TrendChip.tsx`.
`import { TrendChip } from '@appetite-ui/react-native';`

Trend Chip shows how a number moved, with an arrow for the direction and a color for whether that is good news.

## Figma property → prop

Direction → `direction` ('up' default); Tone → `tone` ('positive' default); Value → `value`; **not in Figma:** `accessibilityLabel`, `style`, `testID`; not interactive. ChartBar keeps its own internal copy (row 39)

## Usage

```tsx
import { TrendChip } from '@appetite-ui/react-native';

<TrendChip value="12.4%" />
<TrendChip value="3.1%" direction="up" tone="negative" />
```

Set `direction` from what the number did and `tone` from whether that is good: churn up is negative, cost down is positive.

**Do:** Set the direction from what the number did and the tone from whether that is good news.

**Don't:** Color a rise green by habit; churn up is negative.

SwiftUI (`AppetiteTrendChip`):

```swift
HStack(spacing: 8) {
    AppetiteTrendChip(value: "12.4%")
    AppetiteTrendChip(value: "3.1%", direction: .up, tone: .negative)
}
```

Jetpack Compose (`AppetiteTrendChip`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AppetiteTrendChip("12.4%")
    AppetiteTrendChip("3.1%", direction = TrendDirection.Up, tone = TrendTone.Negative)
}
```

Flutter (`TrendChip`):

```dart
const Row(
spacing: apSpace2,
children: <Widget>[
    TrendChip(value: '12.4%'),
    TrendChip(value: '3.1%', direction: TrendDirection.up, tone: TrendTone.negative),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | string |  | Figma Value text, for example "12.4%". |
| `direction` | 'up' \| 'down' \| 'flat' | "up" | Figma Direction. Default "up" (Figma's default). |
| `tone` | 'positive' \| 'negative' \| 'neutral' | "positive" | Figma Tone. Default "positive" (Figma's default). |
| `accessibilityLabel` | string |  | Defaults to "Up <value>", "Down <value>" or "No change <value>". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Trend Chip 15092:103 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Direction` Up, Down, Flat | `direction` (up default, as in Figma) |
| `Tone` Positive, Negative, Neutral | `tone` (positive default, as in Figma) |
| `Value` | `value` |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same pill on iOS and Material: 24 pt tall, a 12 pt arrow-up, arrow-down or minus and the value in xs/emphasized. Positive is state/success, Negative state/error, Neutral bg/weak-50 with fg/sub-700. Not interactive.

## Accessibility

Read as one text element, "Up 12.4%", "Down 12.4%" or "No change 12.4%" (`accessibilityLabel` replaces it). The tone is not spoken; say why in the label when it matters.
