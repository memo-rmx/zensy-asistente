<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Calendar Event (`CalendarEvent`)

Figma: Calendar Event `18162:1201`. Source: `src/components/CalendarEvent.tsx`.
`import { CalendarEvent } from '@appetite-ui/react-native';`

Calendar Event shows one event as a block on a day grid, a compact block on a week grid or a row in an agenda.

## Figma property → prop

Color → `color` ('brand' default); Layout → `layout` ('block' default); Show Title + Title → `title`; Show Time + Time → `time`; Start, End, Detail → `start`, `end`, `detail` (Row); **not in Figma:** `onPress` (makes it a button), `accessibilityLabel`, `style` (the grid sizes Block and Compact), `testID`

## Usage

```tsx
import { CalendarEvent } from '@appetite-ui/react-native';

<CalendarEvent title="Design review" time="09:30 to 10:30" style={{ position: 'absolute', top: 608, left: 56, width: 160, height: 64 }} />
<CalendarEvent title="Design review" time="09:30 to 10:30" layout="compact" color="feature" style={{ width: 56, height: 64 }} />
<CalendarEvent title="Design review" start="09:30" end="10:30" detail="Room 2" layout="row" onPress={openEvent} />
```

Block sits on a day grid at 64 pt per hour and Compact on a week grid with columns under 60 pt: the grid gives them their size through `style`. Leave out `time` on blocks shorter than 30 minutes. Row fills the agenda width.

**Do:** Let the grid size Block and Compact, and pick the color from the event's calendar.

**Don't:** Use the color to say how important an event is.

SwiftUI (`AppetiteCalendarEvent`):

```swift
VStack(alignment: .leading, spacing: 12) {
    AppetiteCalendarEvent(title: "Design review", time: "09:30 to 10:30").frame(width: 160, height: 64)
    AppetiteCalendarEvent(title: "Design review", time: "09:30 to 10:30", color: .feature, layout: .compact).frame(width: 56, height: 64)
    AppetiteCalendarEvent(title: "Design review", start: "09:30", end: "10:30", detail: "Room 2", layout: .row) {}
}
```

Jetpack Compose (`AppetiteCalendarEvent`):

```kotlin
Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    AppetiteCalendarEvent(Modifier.size(160.dp, 64.dp), title = "Design review", time = "09:30 to 10:30")
    AppetiteCalendarEvent(Modifier.size(56.dp, 64.dp), title = "Design review", time = "09:30 to 10:30", color = CalendarEventColor.Feature, layout = CalendarEventLayout.Compact)
    AppetiteCalendarEvent(title = "Design review", start = "09:30", end = "10:30", detail = "Room 2", layout = CalendarEventLayout.Row, onPress = {})
}
```

Flutter (`CalendarEvent`):

```dart
Column(
crossAxisAlignment: CrossAxisAlignment.start,
spacing: apSpace3,
children: <Widget>[
    const SizedBox(width: 160, height: 64, child: CalendarEvent(title: 'Design review', time: '09:30 to 10:30')),
    const SizedBox(width: 56, height: 64, child: CalendarEvent(title: 'Design review', time: '09:30 to 10:30', color: CalendarEventColor.feature, layout: CalendarEventLayout.compact)),
    CalendarEvent(title: 'Design review', start: '09:30', end: '10:30', detail: 'Room 2', layout: CalendarEventLayout.row, onPress: () {}),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` | string |  | Figma Show Title + Title (Block, Compact, Row). Omit to hide on Block and Compact. |
| `time` | string |  | Figma Show Time + Time ("09:30 to 10:30"), Block and Compact. Omit on blocks shorter than 30 minutes. |
| `start` | string |  | Figma Start ("09:30"), Row. |
| `end` | string |  | Figma End ("10:30"), Row. |
| `detail` | string |  | Figma Detail ("Room 2"), Row. |
| `color` | 'brand' \| 'feature' \| 'success' \| 'warning' \| 'information' \| 'error' \| 'highlighted' \| 'stable' \| 'verified' \| 'away' \| 'faded' | "brand" | Figma Color. Default "brand". |
| `layout` | 'block' \| 'compact' \| 'row' | "block" | Figma Layout. Default "block". |
| `onPress` | () => void |  | Not in Figma: makes the event a button. |
| `accessibilityLabel` | string |  | Defaults to the visible texts. |
| `style` | StyleProp<ViewStyle> |  | Block and Compact: the grid gives width and height here. |
| `testID` | string |  |  |

## Figma mapping

Every property of Calendar Event 18162:1201 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Color` Brand, Feature, Success, Warning, Information, Error, Highlighted, Stable, Verified, Away, Faded | `color` (brand default, as in Figma) |
| `Layout` Block, Compact, Row | `layout` (block default, as in Figma) |
| `Show Title` + `Title` | `title` |
| `Show Time` + `Time` | `time` (Block, Compact) |
| `Start`, `End`, `Detail` | `start`, `end`, `detail` (Row) |
| none in Figma | `onPress`, `accessibilityLabel`, `style`, `testID` |

## Platform

No native view on iOS or Android; the same drawing on both. Block and Compact: the calendar's lighter-50 tint, a 3 pt base-500 edge at the start side, radius md. Row: no fill, a 4 pt base-500 bar between the times and the copy. Brand uses brand/lighter and brand/base. Light and Dark follow the tokens.

## Accessibility

One element: title and time (Row: title, start to end, detail). With `onPress` it is a button; without, text. On a dense week grid give the grid cell the touch target, since a Compact block can be narrower than 44 pt.
