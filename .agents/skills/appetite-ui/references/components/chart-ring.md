<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chart / Ring (`ChartRing`)

Figma: Chart / Ring `15204:38`. Source: `src/components/ChartRing.tsx`.
`import { ChartRing } from '@appetite-ui/react-native';`

ChartRing shows progress toward a few daily goals as concentric rings.

## Figma property → prop

Show Legend → `showLegend` (true default); Title, Value text layers → `label`, `value` (the header shows when either is set); **not in Figma:** `data` { label, value, max, displayValue?, color?, trackColor? } (default Figma's sample: Move 780 / 1,000, Exercise 33 / 60 min, Stand 8 / 12 h; up to four rings, ring i radius 72 - 18 i, stroke 16, arcs from 12 o'clock; colors brandBase, stateSuccessBase500, stateWarningBase500, stateErrorBase500), `accessibilityLabel` (default: a generated summary), `style` (fills the parent; x geometry scales with the width, y fixed), `testID`; one image element; motion M57 (PROPOSAL P9)

## Usage

Each ring is one goal: value over max sets how far the arc runs. The first ring is the brand color, then success and warning.

```tsx
import { ChartRing } from '@appetite-ui/react-native';

<ChartRing
label="Daily goals" value="67%"
data={[
    { label: 'Move', value: 780, max: 1000, displayValue: '780 / 1,000' },
    { label: 'Exercise', value: 33, max: 60, displayValue: '33 / 60 min' },
]}
/>
```

**Do:** Show progress toward two to four goals, each as a share of its own target.

**Don't:** Use it for parts of one whole; that is Chart / Donut.

SwiftUI (`AppetiteChartRing`):

```swift
AppetiteChartRing(label: "Daily goals", value: "67%",
                  data: [AppetiteChartRingDatum(label: "Move", value: 780, max: 1000, displayValue: "780 / 1,000"),
                         AppetiteChartRingDatum(label: "Exercise", value: 33, max: 60, displayValue: "33 / 60 min")])
```

Jetpack Compose (`AppetiteChartRing`):

```kotlin
AppetiteChartRing(
    label = "Daily goals",
    value = "67%",
    data = listOf(
        ChartRingDatum("Move", 780f, 1000f, displayValue = "780 / 1,000"),
        ChartRingDatum("Exercise", 33f, 60f, displayValue = "33 / 60 min"),
    ),
)
```

Flutter (`ChartRing`):

```dart
const ChartRing(label: 'Daily goals', value: '67%', data: <ChartRingDatum>[
ChartRingDatum('Move', 780, 1000, displayValue: '780 / 1,000'),
ChartRingDatum('Exercise', 33, 60, displayValue: '33 / 60 min'),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showLegend` | boolean | true | Figma Show Legend. Default true. |
| `label` | string |  | Not in Figma as a property (a text layer): the title above the rings. |
| `value` | string |  | Not in Figma as a property (a text layer): the big value above the rings, for example "67%". |
| `data` | readonly ChartRingDatum[] |  | Not in Figma: up to four rings, outermost first. Default: Figma's sample (Move, Exercise, Stand). |
| `animated` | boolean | true | Plays the entrance once on mount (Reduce Motion: none). false draws the final state. Default true. |
| `accessibilityLabel` | string |  | Replaces the generated spoken summary. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Chart / Ring 15204:38 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show Legend` | `showLegend` (default true) |
| Title and Value text layers (not component properties in Figma) | `label`, `value` (the header shows when either is set) |
| none in Figma | `data` { label, value, max, displayValue?, color?, trackColor? }, `accessibilityLabel`, `style`, `testID` |

Rings are 160 x 160 and the legend fills the rest of the width. Without `data` it draws Figma's sample (Move, Exercise, Stand). At most four rings are drawn.

## Motion

Figma times an entrance for this chart (docs/motion.md M57). It is a proposal (P9: its timings are outside the motion tokens), so the code draws the chart at rest, like Chart / Bar and Chart / Donut, until Bob decides.

## Platform

| | ios | material |
| --- | --- | --- |
| Look | Figma Chart / Ring | Same: the Figma component has no Platform mode difference |

## Accessibility

The chart is one image for screen readers with a generated summary: the title, the value and each ring with its legend text. Not interactive.
