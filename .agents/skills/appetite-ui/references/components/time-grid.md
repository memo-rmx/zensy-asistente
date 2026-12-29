<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Time Grid (`TimeGrid`)

Figma: Time Grid `18200:1093`. Source: `src/components/TimeGrid.tsx`.
`import { TimeGrid } from '@appetite-ui/react-native';`

Time Grid draws the hours behind a day or week view; Calendar Event blocks and the Now Indicator sit on top of it.

## Figma property → prop

View → `view` ('day' default); the rows' Time → `hours` (08:00 to 19:00 default); the Events frame over the grid → `children` (absolute overlay); **not in Figma:** `style`, `testID`, the points-per-hour export (`timeGridRowHeight`; SwiftUI `AppetiteTimeGridView.rowHeight`); not interactive, fills the parent

## Usage

```tsx
import { CalendarEvent, NowIndicator, TimeGrid, timeGridRowHeight } from '@appetite-ui/react-native';

const at = (minutes: number) => (minutes / 60) * timeGridRowHeight.day; // minutes after the first hour

<TimeGrid>
<CalendarEvent title="Design review" time="09:30 to 10:30" style={{ position: 'absolute', top: at(90), height: at(60), start: 4, end: 4 }} />
<NowIndicator time="10:41" style={{ position: 'absolute', top: at(161) - 8, start: -44, end: 0 }} />
</TimeGrid>
```

Children go in an overlay over the cells, from the gutter to the end and from the first hour line down, so place them absolutely with `timeGridRowHeight[view]` points per hour. Pass `hours` to start at another hour. In the Week view, columns 6 and 7 are tinted as the weekend.

**Do:** Place events and the Now Indicator in its overlay at their minutes.

**Don't:** Draw your own hour lines around it; it already has them.

SwiftUI (`AppetiteTimeGrid`):

```swift
let hour = AppetiteTimeGridView.day.rowHeight
AppetiteTimeGrid(view: .day) {
    AppetiteCalendarEvent(title: "Design review", time: "09:30 to 10:30")
        .frame(height: hour).padding(.horizontal, 4).offset(y: 1.5 * hour)
}
```

Jetpack Compose (`AppetiteTimeGrid`):

```kotlin
val hour = TimeGridView.Day.rowHeight
AppetiteTimeGrid(view = TimeGridView.Day) {
    AppetiteCalendarEvent(Modifier.offset(y = hour * 1.5f).padding(horizontal = 4.dp).height(hour), title = "Design review", time = "09:30 to 10:30")
}
```

Flutter (`TimeGrid`):

```dart
final double hour = TimeGridView.day.rowHeight;
return TimeGrid(
hours: const <String>['09:00', '10:00', '11:00'],
children: <Widget>[
    Positioned(top: 0.5 * hour, height: hour, left: 4, right: 4, child: const CalendarEvent(title: 'Design review', time: '09:30 to 10:30')),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `view` | 'day' \| 'week' | "day" | Figma View. Default "day". |
| `hours` | string[] | the | Figma Time per row. Default the twelve hours 08:00 to 19:00. |
| `children` | ReactNode |  | Calendar Event and Now Indicator instances, absolutely positioned over the cells (one hour = timeGridRowHeight[view] pt). |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Time Grid 18200:1093 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `View` Day, Week | `view` (day default, as in Figma) |
| `Time` (each _Time Row) | `hours` (08:00 to 19:00 default) |
| Events frame over the grid | `children` (absolute overlay) |
| none in Figma | `style`, `testID`; `timeGridRowHeight` export |

## Platform

No native view on iOS or Android; the same drawing on both: 64 pt per hour in Day, 52 pt in Week, a 44 pt label gutter, 1 pt border/soft-100 hour lines (and column lines in Week), the weekend columns in bg/weak-50. Not interactive.

## Accessibility

The hour labels are read as text; the grid itself has no role. Give events and the Now Indicator their own labels.
