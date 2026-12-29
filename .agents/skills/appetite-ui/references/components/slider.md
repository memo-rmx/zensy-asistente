<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Slider (`Slider`)

Figma: Slider `212:625`. Source: `src/components/Slider.tsx`.
`import { Slider } from '@appetite-ui/react-native';`

Slider picks one value on a known range, such as volume, brightness or a price limit.

## Figma property → prop

Percentage{0%, 25%, 50%, 75%, 100%} → `value` (a number between `min`, default 0, and `max`, default 100) + `onValueChange`; Label + Label Text → `label`; Amount Number → `showValue` (default false) with `formatValue` for its text; plus `step`, `accessibilityLabel` (required without `label`), `style`, `testID`

## Usage

```tsx
import { Slider } from '@appetite-ui/react-native';

const [volume, setVolume] = useState(40);
<Slider label="Volume" showValue value={volume} onValueChange={setVolume} />

// Without a label the screen reader needs one; a range, a step and your own value text:
<Slider
accessibilityLabel="Gain"
min={-12}
max={12}
step={0.5}
showValue
formatValue={(v) => `${v.toFixed(1)} dB`}
value={gain}
onValueChange={setGain}
/>
```

The slider fills the width of its parent. Figma draws it 340 pt wide; give the parent that width, or pass
`style` with a width, to match.

**Do:** Pick one value on a known range and show the value next to it when it matters.

**Don't:** Use it for exact numbers; a Stepper or Text Input fits better.

SwiftUI (`AppetiteSlider`):

```swift
AppetiteSlider(value: volume, label: "Volume", showValue: true) { volume = $0 }
```

Jetpack Compose (`AppetiteSlider`):

```kotlin
AppetiteSlider(value = volume, onValueChange = { volume = it }, label = "Volume", showValue = true)
```

Flutter (`AppetiteSlider`):

```dart
AppetiteSlider(value: volume, label: 'Volume', showValue: true, onValueChange: (double v) => volume = v)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` | string \| undefined |  | Figma Label + Label Text. / Figma Label=False. |
| `accessibilityLabel` | string |  | Screen reader label. Defaults to `label`. / Required: without a label the slider has no visible text. |
| `value` (required) | number |  | Figma Percentage, as a number between `min` and `max`. Controlled. |
| `onValueChange` (required) | (value: number) => void |  | Called with the new value while the user drags, nudges with an accessibility action, or taps the track. |
| `min` | number | 0 | Value at the left end. Default 0. |
| `max` | number | 100 | Value at the right end. Default 100. |
| `step` | number |  | Distance between the values the thumb can take, counted from `min`; make (max - min) a multiple of it. Without it the slider is continuous. |
| `showValue` | boolean | false | Figma Amount Number: shows the value at the right end of the label row. Default false. |
| `formatValue` | (value: number) => string |  | Text of the Amount Number (Figma: a text property). Default: the value rounded to two decimals. Also what a screen reader announces as the value text when you pass it. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). Colors come from the theme. |
| `testID` | string |  |  |

## Figma mapping

Every property of Slider 212:625 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Percentage` 0%, 25%, 50%, 75%, 100% | not a prop: it is `value` (with `min`, default 0, and `max`, default 100) and `onValueChange` |
| `Label` + `Label Text` | `label` |
| `Amount Number` (the text at the right end of the label row) | `showValue` shows it; `formatValue` sets its text |
| none in Figma | `step`, `accessibilityLabel`, `style`, `testID` |

Figma hides the whole label row with the Label boolean, including the amount number. In code the row shows when
`label` is given or `showValue` is true, so a value can show without a label. Like the other
components, optional parts appear only when their prop is passed: `showValue` is false by default although
Figma's default shows "Value". Figma has no Disabled variant, no Pressed state and no Focused state for Slider, so code has no
`disabled` prop yet (its colors would be a guess).

## Platform

The same visuals on iOS and Material, as in the Figma component: a 6 pt track, a 16 pt thumb with a 6 pt dot, the
label row above. The hit area of the track row grows to `platform/min-touch-target` (44 pt on iOS, 48 dp
on Android) with `hitSlop`. Touching near the thumb grabs it; touching elsewhere on the track moves the
thumb under the finger and keeps dragging. Once the drag starts a parent ScrollView does not take it over.
Dragging uses React Native's PanResponder, no gesture library.

`Platform behaviour.` A slider with `step` plays selection feedback once each time a drag or a tap lands on another step, never per pixel: the iOS selection haptic, Android Segment_Tick from API 34 (Segment_Frequent_Tick when the range has more than 20 steps; Context_Click from API 23 to 33 for coarse steps, nothing for dense ones); reaching the minimum or the maximum plays a firmer tick (iOS light impact, Android Gesture_End from API 30). A continuous slider and screen reader nudges play none. Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

The whole slider is one element with role `adjustable`, `accessibilityValue` of
`{'{ min, max, now }'}` (plus `text` when you pass `formatValue`) and the
`increment` and `decrement` actions, which move the value by `step`, or by a tenth of
the range when there is no step. Pass `label` or `accessibilityLabel`: the type requires one of
them.
