<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Timeline Step (`TimelineStep`)

Figma: Timeline Step `18175:394`. Source: `src/components/TimelineStep.tsx`.
`import { TimelineStep } from '@appetite-ui/react-native';`

Timeline Step shows one step of a trial, an order or an onboarding as done, current or upcoming.

## Figma property → prop

Size → `size` ('md' default); State → `state` ('done' default); Position → `position` ('default'; Flutter `defaultPosition`); Title → `title`; Show Detail + Detail → `detail`; Icon → `icon` ('check' default); **not in Figma:** `accessibilityLabel`, `style`, `testID`; not interactive

## Usage

```tsx
import { TimelineStep } from '@appetite-ui/react-native';

<TimelineStep title="Order placed" detail="Mon 12 May, 09:14" />
<TimelineStep title="Out for delivery" detail="Expected today by 18:00" state="current" icon="map-pin" />
<TimelineStep title="Delivered" state="upcoming" icon="package-check" position="last" />
```

Stack the steps with no gap so the connectors read as one line, and set `position="last"` on the final step. For a short sequence with a known count, use Progress Steps.

**Do:** Stack the steps with no gap and mark only the final one as last.

**Don't:** Use it for a short numbered sequence; that is Progress Steps.

SwiftUI (`AppetiteTimelineStep`):

```swift
VStack(spacing: 0) {
    AppetiteTimelineStep(title: "Order placed", detail: "Mon 12 May, 09:14")
    AppetiteTimelineStep(title: "Out for delivery", detail: "Expected today by 18:00", state: .current)
    AppetiteTimelineStep(title: "Delivered", state: .upcoming, position: .last)
}
```

Jetpack Compose (`AppetiteTimelineStep`):

```kotlin
Column {
    AppetiteTimelineStep("Order placed", detail = "Mon 12 May, 09:14")
    AppetiteTimelineStep("Out for delivery", detail = "Expected today by 18:00", state = TimelineStepState.Current)
    AppetiteTimelineStep("Delivered", state = TimelineStepState.Upcoming, position = TimelineStepPosition.Last)
}
```

Flutter (`TimelineStep`):

```dart
const Column(
children: <Widget>[
    TimelineStep(title: 'Order placed', detail: 'Mon 12 May, 09:14'),
    TimelineStep(title: 'Out for delivery', detail: 'Expected today by 18:00', state: TimelineStepState.current),
    TimelineStep(title: 'Delivered', state: TimelineStepState.upcoming, position: TimelineStepPosition.last),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title. |
| `detail` | string |  | Figma Show Detail + Detail. Omit to hide. |
| `icon` | IconSlot | "check" | Figma Icon (instance swap). Default "check". |
| `size` | 'md' \| 'sm' | "md" | Figma Size. Default "md". |
| `state` | 'done' \| 'current' \| 'upcoming' | "done" | Figma State. Default "done". |
| `position` | 'default' \| 'last' | "default" | Figma Position. "last" drops the connector. Default "default". |
| `accessibilityLabel` | string |  | Defaults to "<title>, <detail>, <state>". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Timeline Step 18175:394 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` md, sm | `size` (md default, as in Figma) |
| `State` Done, Current, Upcoming | `state` (done default, as in Figma) |
| `Position` Default, Last | `position` (default, as in Figma) |
| `Title` | `title` |
| `Show Detail` + `Detail` | `detail` (omit to hide) |
| `Icon` (instance swap, check) | `icon` (check default) |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

No native view on iOS or Android; the same drawing on both: a 40 pt node with a 20 pt icon at md, 24 and 16 pt at sm. Done and Current nodes are brand/base (Current adds a 4 pt brand/alpha-16 halo), Upcoming bg/soft-100. The connector is brand/base after a done step, border/sub-200 otherwise. Not interactive.

## Accessibility

Read as one text element: title, detail and the state ("completed", "current step", "upcoming"); `accessibilityLabel` replaces it. The icon is decorative.
