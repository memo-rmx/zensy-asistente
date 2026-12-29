<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Range Slider (`RangeSlider`)

Figma: Range Slider `212:691`. Source: `src/components/RangeSlider.tsx`.
`import { RangeSlider } from '@appetite-ui/react-native';`

Range Slider picks a lower and an upper bound across a known range, with two thumbs on one track.

## Figma property → prop

Left Range, Right Range → `value` [lower, upper] + `onValueChange` (controlled, between `min` and `max`, 0 to 100 default); Label + Label Text → `label`; Amount Number → `showValue` + `formatValue`; **not in Figma:** `step`, `accessibilityLabel` (required without label), `style`, `testID`; one adjustable element per thumb, 44 / 48 target; thumbs do not cross

## Usage

```tsx
import { RangeSlider } from '@appetite-ui/react-native';

const [price, setPrice] = useState<RangeSliderValue>([20, 80]);
<RangeSlider label="Price" showValue step={5} value={price} onValueChange={setPrice} />
```

Controlled like Slider. A touch moves the nearer thumb; the thumbs stop at each other. Without `label`, `accessibilityLabel` is required.

**Do:** Use it to filter by a range, such as a price or a time window.

**Don't:** Use it for one value; that is Slider.

SwiftUI (`AppetiteRangeSlider`):

```swift
AppetiteRangeSlider(value: price, step: 5, label: "Price", showValue: true) { price = $0 }
```

Jetpack Compose (`AppetiteRangeSlider`):

```kotlin
var price by remember { mutableStateOf(20f..80f) }
AppetiteRangeSlider(price, { price = it }, step = 5f, label = "Price", showValue = true)
```

Flutter (`AppetiteRangeSlider`):

```dart
RangeSliderValue price = const RangeSliderValue(20, 80);
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => AppetiteRangeSlider(
    value: price,
    step: 5,
    label: 'Price',
    showValue: true,
    onValueChange: (RangeSliderValue v) => setState(() => price = v),
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` | string \| undefined |  | Figma Label + Label Text. / Figma Label=False. |
| `accessibilityLabel` | string |  | Screen reader name of the slider; the thumbs add ", minimum" and ", maximum". Defaults to `label`. / Required: without a label the slider has no visible text. |
| `value` (required) | RangeSliderValue |  | Figma Left Range and Right Range, as [lower, upper] between `min` and `max`. Controlled. |
| `onValueChange` (required) | (value: [number, number]) => void |  | Called with the new [lower, upper] while the user drags, taps the track or nudges a thumb. |
| `min` | number | 0 | Value at the left end. Default 0. |
| `max` | number | 100 | Value at the right end. Default 100. |
| `step` | number |  | Distance between the values a thumb can take, counted from `min`. Without it the slider is continuous. |
| `showValue` | boolean | false | Figma Amount Number: shows the range at the right end of the label row. Default false. |
| `formatValue` | (value: RangeSliderValue) => string | "<lower> to <upper>" | Text of the Amount Number. Default "<lower> to <upper>", each rounded to two decimals. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). |
| `testID` | string |  |  |

## Figma mapping

Every property of Range Slider 212:691 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Left Range` 0 to 75 % | `value[0]` (between `min` and `max`) |
| `Right Range` 0 to 100 % | `value[1]` |
| `Label` + `Label Text` | `label` |
| `Amount Number` | `showValue` + `formatValue` |
| none in Figma | `onValueChange`, `min`, `max`, `step`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material, drawn like Slider: a 6 pt bg/soft-100 track, the brand/base line between two 16 pt white thumbs with dropShadow/sm. Equal thumbs (an empty range) draw the line and dots in bg/soft-100. With a step, each new step plays selection feedback.

## Accessibility

Each thumb is its own adjustable element, "Price, minimum" and "Price, maximum", with a 44 pt (iOS) or 48 dp (Android) target. Swipe up or down moves it by a step, or a tenth of the range.
