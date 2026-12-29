<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Now Indicator (`NowIndicator`)

Figma: Now Indicator `18200:1094`. Source: `src/components/NowIndicator.tsx`.
`import { NowIndicator } from '@appetite-ui/react-native';`

Now Indicator marks the current minute across a Time Grid, with the time in the gutter.

## Figma property → prop

Time → `time`; **not in Figma:** `accessibilityLabel`, `style` (position in Time Grid's overlay), `testID`; not interactive, fills the parent

## Usage

```tsx
import { NowIndicator } from '@appetite-ui/react-native';

<NowIndicator time="10:41" style={{ position: 'absolute', top: minuteY - 8, start: -44, end: 0 }} />
```

Place it in Time Grid's overlay at the current minute, minus half its 16 pt height, with the start in the gutter so the label sits beside the hours and the line spans every column. Update `time` each minute.

**Do:** Show it only on today's view and move it every minute.

**Don't:** Use it to mark an event's start; that is Calendar Event.

SwiftUI (`AppetiteNowIndicator`):

```swift
let hour = AppetiteTimeGridView.day.rowHeight
AppetiteTimeGrid(view: .day) {
    AppetiteNowIndicator(time: "10:41").padding(.leading, -44).offset(y: 161 / 60 * hour - 8)
}
```

Jetpack Compose (`AppetiteNowIndicator`):

```kotlin
val hour = TimeGridView.Day.rowHeight
Box {
    AppetiteTimeGrid(view = TimeGridView.Day)
    // 10:41 is 161 minutes after 08:00; the grid's 8 dp top padding and half the indicator's height cancel out
    AppetiteNowIndicator("10:41", Modifier.offset(y = hour * (161f / 60f)))
}
```

Flutter (`NowIndicator`):

```dart
final double hour = TimeGridView.day.rowHeight;
return TimeGrid(
hours: const <String>['10:00', '11:00'],
children: <Widget>[
    // 41 minutes after the first hour; start in the 44 pt gutter, centered on the minute
    Positioned(top: 41 / 60 * hour - 8, left: -44, right: 0, child: const NowIndicator(time: '10:41')),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `time` (required) | string |  | Figma Time, for example "10:41". |
| `accessibilityLabel` | string |  | Defaults to "Now, <time>". |
| `style` | StyleProp<ViewStyle> |  | Layout only (position in the grid's overlay). |
| `testID` | string |  |  |

## Figma mapping

Every property of Now Indicator 18200:1094 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Time` | `time` |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

No native view on iOS or Android; the same drawing on both: a 44 pt state/error/base-500 pill with the time in xs/emphasized and a 2 pt line in the same color. Not interactive.

## Accessibility

Read as one text element, "Now, " and the time; `accessibilityLabel` replaces it.
