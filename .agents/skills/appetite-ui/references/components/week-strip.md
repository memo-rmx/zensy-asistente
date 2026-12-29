<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Week Strip (`WeekStrip`)

Figma: Week Strip `18177:912`. Source: `src/components/WeekStrip.tsx`.
`import { WeekStrip } from '@appetite-ui/react-native';`

Week Strip moves between the days of a week in a day or week view, with today and days that have events marked.

## Figma property → prop

_Week Day instances → `days` (one entry each); Weekday → `weekday`; Date → `date`; State → `state` ('default' default; Flutter `defaultState`); Marked → `marked` (false default); **not in Figma:** `onSelect` (index), per-day `accessibilityLabel`, `style`, `testID`; each day a button, fills the parent (Figma 345 pt); the 200 ms switch to Active is not animated

## Usage

```tsx
import { WeekStrip } from '@appetite-ui/react-native';

<WeekStrip
days={[
    { weekday: 'M', date: '9', marked: true },
    { weekday: 'T', date: '10', state: 'today' },
    { weekday: 'W', date: '11', state: 'active' },
    { weekday: 'T', date: '12' },
    { weekday: 'F', date: '13' },
    { weekday: 'S', date: '14' },
    { weekday: 'S', date: '15' },
]}
onSelect={(index) => setSelected(index)}
/>
```

Set exactly one day Active, mark today with `state="today"` only while another day is selected, and pass the full weekday name in each day's `accessibilityLabel`. The days share the width equally. To pick a date across a month, use Date Picker.

**Do:** Keep one day Active and mark today only while another day is selected.

**Don't:** Use it to pick a date across months; that is Date Picker.

SwiftUI (`AppetiteWeekStrip`):

```swift
AppetiteWeekStrip(
    days: ["M", "T", "W", "T", "F", "S", "S"].enumerated().map { i, weekday in
        AppetiteWeekStripDay(weekday: weekday, date: String(9 + i), state: i == selected ? .active : i == 1 ? .today : .default, marked: i < 3)
    },
    onSelect: { selected = $0 }
)
```

Jetpack Compose (`AppetiteWeekStrip`):

```kotlin
var selected by remember { mutableStateOf(3) }
AppetiteWeekStrip(
    days = listOf("M", "T", "W", "T", "F", "S", "S").mapIndexed { i, weekday ->
        WeekStripDay(weekday, (9 + i).toString(), state = if (i == selected) WeekStripDayState.Active else if (i == 1) WeekStripDayState.Today else WeekStripDayState.Default, marked = i < 3)
    },
    onSelect = { selected = it },
)
```

Flutter (`WeekStrip`):

```dart
int selected = 3;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => WeekStrip(
    days: <WeekStripDay>[
      for (final (int i, String weekday) in <String>['M', 'T', 'W', 'T', 'F', 'S', 'S'].indexed)
        WeekStripDay(
          weekday: weekday,
          date: '${9 + i}',
          state: i == selected ? WeekStripDayState.active : (i == 1 ? WeekStripDayState.today : WeekStripDayState.defaultState),
          marked: i < 3,
        ),
    ],
    onSelect: (int i) => setState(() => selected = i),
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `days` (required) | WeekStripDay[] |  | The days, usually seven, left to right. |
| `onSelect` | (index: number) => void |  | Called with the tapped day's index (not called for the Active day). |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Week Strip 18177:912 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| none on Week Strip itself (seven _Week Day instances) | `days` (one entry per day) |
| `Weekday` (_Week Day) | `weekday` |
| `Date` (_Week Day) | `date` |
| `State` Default, Active, Today | `state` (default default, as in Figma) |
| `Marked` | `marked` (false default) |
| none in Figma | `onSelect`, `accessibilityLabel` per day, `style`, `testID` |

## Platform

No native view on iOS or Android; the same drawing on both. The Active day is a brand/base capsule, Today draws its texts and dot in brand/base. A marked day is 70 pt tall, an unmarked one 60 pt; the strip is as tall as its tallest day. Figma's 200 ms switch to Active is not animated: the state changes at once.

## Accessibility

Each day is a button read as weekday and date, then "today" and "has events" when they apply, and is selected when Active. Pass the full weekday name in `accessibilityLabel`, since one letter reads poorly. Tapping a day plays selection feedback.
