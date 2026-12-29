<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Segmented Control (`SegmentedControl`)

Figma: Segmented Control `211:3084`. Source: `src/components/SegmentedControl.tsx`.
`import { SegmentedControl } from '@appetite-ui/react-native';`

Segmented Control switches between two to five views of the same content, such as Day, Week and Month. Beyond five options use Tabs.

## Figma property → prop

Size → `size` ('small' or 'default', default 'default'); Tabs → length of `options` (2 to 5); nested selector Active → `value` (the selected option) + `onValueChange`; nested selector text → `options[]` (each label is its value); plus `accessibilityLabel` (the group), `style`. **Native** (SwiftUI and Compose `AppetiteSegmentedControl`, Flutter `SegmentedControl`): Size → `size` (`AppetiteSegmentedControlSize` .default / .small, Flutter `SegmentedControlSize.defaultSize` / `small`, Compose `Default` / `Small`); Tabs → length of `options`; selector text → `options`; Active → `value` + `onValueChange`; also `accessibilityLabel` (Flutter `semanticLabel`, Compose `contentDescription`) and Compose `modifier`

## Usage

```tsx
import { SegmentedControl } from '@appetite-ui/react-native';

const [range, setRange] = useState('Week');
<SegmentedControl options={['Day', 'Week', 'Month']} value={range} onValueChange={setRange} />
<SegmentedControl size="small" options={['Mon', 'Tue', 'Wed', 'Thu', 'Fri']} value={day} onValueChange={setDay} accessibilityLabel="Day of the week" />
```

**Do:** Switch between two to five views of the same content.

**Don't:** Use it with more than five options; use Tabs.

SwiftUI (`AppetiteSegmentedControl`):

```swift
AppetiteSegmentedControl(options: ["Day", "Week", "Month"], value: period) { period = $0 }
```

Jetpack Compose (`AppetiteSegmentedControl`):

```kotlin
AppetiteSegmentedControl(options = listOf("Day", "Week", "Month"), value = period, onValueChange = { period = it })
```

Flutter (`SegmentedControl`):

```dart
SegmentedControl(options: const <String>['Day', 'Week', 'Month'], value: period, onValueChange: (String p) => period = p)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `options` (required) | readonly string[] |  | The segment labels, two to five (Figma Tabs{2, 3, 4, 5}; beyond five use Tabs). Each label is also its value, so labels must be unique. |
| `value` (required) | string |  | The selected option. Controlled. A value that is not in `options` selects nothing. |
| `onValueChange` (required) | (value: string) => void |  | Called with the tapped option. Not called when the selected segment is tapped again. |
| `size` | 'small' \| 'default' | 'default' | Figma Size. Default 'default'. |
| `accessibilityLabel` | string |  | Names the group for screen readers (for example "Sort by"). The segments are named by their labels. |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins, position). The control fills the width it is given. |
| `testID` | string |  |  |

## Figma mapping

Every property of Segmented Control 211:3084 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Small \| Default | `size` (`'small'` \| `'default'`, default `'default'`) |
| `Tabs` 2 \| 3 \| 4 \| 5 | the length of `options` |
| _SegmentedControl Selector `Active` | `value` (the selected option) + `onValueChange` |
| _SegmentedControl Selector text "Option" | `options[]`, the text of each segment, which is also its value |

Figma exposes only the size and the segment count; the labels live on the nested selector, so in code they are the options themselves. Labels are the values, so each must be unique. The nested selector also has an Icon switch and an Icon Swap, but the set hides the icon on every variant and does not expose it, so there is no icon prop.

## SwiftUI, Flutter and Compose

The same control as copy-in source in each native package.

| Figma property | SwiftUI `AppetiteSegmentedControl` | Flutter `SegmentedControl` | Compose `SegmentedControl` |
| --- | --- | --- | --- |
| `Size` | `size: AppetiteSegmentedControlSize` (.default, .small) | `size: SegmentedControlSize` (defaultSize, small) | `size: SegmentedControlSize` (Default, Small) |
| `Tabs` | length of `options` (2 to 5) | length of `options` | length of `options` |
| Selector text | `options: [String]` (each label is its value) | `options: List<String>` | `options: List<String>` |
| Selector Active | `value` + `onValueChange` | `value` + `onValueChange` | `value` + `onValueChange` |
| (screen reader) | `accessibilityLabel` (the group) | `semanticLabel` | `contentDescription`, `modifier` |

Fills the width it is given. The labels stop growing at 1.353 times the system text size, as in React Native; a label that does not fit wraps to 2 lines and the track grows, so nothing is clipped. Files: `packages/swiftui/components/AppetiteSegmentedControl.swift`, `packages/flutter/lib/components/segmented_control.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/SegmentedControl.kt`.

## Platform

The same control on iOS and Material, as in the Figma component, which binds no platform values. Segments are 40 pt (Default) or 30 pt (Small) tall; the hit area grows to `platform/min-touch-target` (44 pt on iOS, 48 dp on Android) with `hitSlop` on each segment and on the track.

`Platform behaviour.` On an Android device with convention `material` a segment draws a native ripple of its label color at M3's pressed opacity (10 %), clipped to the segment's pill; on an iOS device that previews `platform="material"` it shows the Material state layer, and iOS shows no pressed feedback (Figma draws none). Selecting another segment plays selection feedback: the iOS selection haptic, Android Segment_Tick from API 34 (Context_Click from API 23 to 33, nothing below); pressing the selected segment plays nothing. Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

The track is a tablist, optionally named with `accessibilityLabel`. Each segment has role tab, its option text as the label and the selected state. Tapping the selected segment again does nothing and does not call `onValueChange`.
