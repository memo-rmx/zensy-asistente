<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Time Picker (`TimePicker`)

Figma: Time Picker `15756:979`. Source: `src/components/TimePicker.tsx`.
`import { TimePicker } from '@appetite-ui/react-native';`

Time Picker chooses a time slot and a duration from the slots a service offers. It is controlled.

## Figma property → prop

Format → `format` ('12-hour' default, '24-hour'); selected item → `value` / `onValueChange` (null clears); slots → `minuteStep` (default 30); chips → `durations`, `duration`, `onDurationChange`; header clock → `onClockPress` (default: scroll to `now`); header x → clears, `clearLabel`; empty value → `placeholder` ('--:--'); Actions (code only, Figma draws them) → `actions` (default true), `onDismiss`, `onSubmit`, `dismissLabel`, `submitLabel`; also `formatTime`, `clockLabel`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { TimePicker, type TimeOfDay } from '@appetite-ui/react-native';

const [time, setTime] = useState<TimeOfDay | null>({ hour: 10, minute: 30 });
const [minutes, setMinutes] = useState<number | null>(30);
<TimePicker value={time} onValueChange={setTime} duration={minutes} onDurationChange={setMinutes} onSubmit={save} accessibilityLabel="Start time" />
<TimePicker format="24-hour" minuteStep={15} durations={[]} value={time} onValueChange={setTime} />
```

The clear button sets the value to `null`; the clock button scrolls the list to the current time unless you pass `onClockPress`. For an exact time to the minute, the system time picker is the platform's own answer (docs/platform-conventions.md P08).

**Do:** Offer the time slots a service really has, with the quick durations it sells.

**Don't:** Use it for an exact time to the minute; that is the system time picker.

SwiftUI (`AppetiteTimePicker`):

```swift
AppetiteTimePicker(value: time, duration: minutes, onDurationChange: { minutes = $0 }, accessibilityLabel: "Start time") { time = $0 }
```

Jetpack Compose (`AppetiteTimePicker`):

```kotlin
AppetiteTimePicker(value = time, onValueChange = { time = it }, duration = minutes, onDurationChange = { minutes = it }, accessibilityLabel = "Start time")
```

Flutter (`TimePicker`):

```dart
TimePicker(value: time, onValueChange: (TimeOfDayValue? t) => time = t, duration: minutes, onDurationChange: (int m) => minutes = m, accessibilityLabel: 'Start time')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | TimeOfDay \| null |  | The chosen slot (Figma _Time Picker Item State=Active). Controlled; `null` chooses none. |
| `onValueChange` (required) | (time: TimeOfDay \| null) => void |  | Called with the tapped slot, and with `null` when the clear button is pressed. |
| `format` | '12-hour' \| '24-hour' | "12-hour" | Figma Format. Default "12-hour". |
| `minuteStep` | number | 30 | Minutes between slots, from midnight. Default 30. |
| `durations` | readonly TimePickerDuration[] | 15 | The quick durations (Figma Durations row). Default 15 min, 30 min, 1 hour; an empty list hides the row. |
| `duration` | number \| null |  | The chosen duration in minutes (Figma _Duration Chip State=Selected). |
| `onDurationChange` | (minutes: number) => void |  | Called with the tapped duration's minutes. |
| `onClockPress` | () => void |  | The header's clock button. Default: scrolls the list to the slot nearest `now`. |
| `now` | TimeOfDay |  | "Now" for the clock button. Default: the device's time. |
| `formatTime` | (time: TimeOfDay, format: TimePickerFormat) => readonly [string, string] | "10:30" | Formats a slot as [time, period]. Default "10:30" + "AM" (12-hour) or "10:30" (24-hour). |
| `placeholder` | string | "--:--" | Shown in the header when nothing is chosen. Default "--:--". |
| `actions` | boolean | true | Figma Buttons: Dismiss and Submit. Default true. |
| `onDismiss` | () => void |  |  |
| `onSubmit` | () => void |  |  |
| `dismissLabel` | string | "Dismiss" | Default "Dismiss". |
| `submitLabel` | string | "Submit" | Default "Submit". |
| `clockLabel` | string | "Now" | Screen reader name of the clock button. Default "Now". |
| `clearLabel` | string | "Clear time" | Screen reader name of the clear button. Default "Clear time". |
| `accessibilityLabel` | string |  | Names the picker for screen readers, for example "Start time". |
| `style` | StyleProp<ViewStyle> |  | Layout only. The picker fills the width it is given (Figma 340 pt). |
| `testID` | string |  |  |

## Figma mapping

Every property of Time Picker 15756:979 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Format` 12-hour \| 24-hour | `format` '12-hour' \| '24-hour' (default '12-hour') |
| Header value (text) | `value` formatted by `formatTime`; `placeholder` when it is null |
| Header Clock, Clear (Compact Button) | `onClockPress` (default: scroll to now), clear sets `value` to null; `clockLabel`, `clearLabel` |
| _Duration Chip `Label`, `State` Selected | `durations` (default 15 min, 30 min, 1 hour), `duration` + `onDurationChange` |
| _Time Picker Item `Time`, `Period`, `Show Period` | the slots every `minuteStep` minutes (default 30), period shown in 12-hour |
| _Time Picker Item `State` Active | `value` + `onValueChange` |
| Buttons Dismiss, Submit | `actions` (default true), `onDismiss`, `onSubmit`, `dismissLabel`, `submitLabel` |

Figma's Time Picker has no Actions boolean; code's `actions` matches the Date Picker's. Figma draws its scrollbar thumb 72 pt at the top whatever the list shows; code sizes and places the thumb from the scroll position. Six slots show; the active one starts on the third row, as Figma draws 10:30.

## Platform

The kit draws the same list on iOS and Material: Figma binds no platform token. Slots and chips have no Figma Pressed state, so Material shows its state layer or ripple and iOS shows none; the selection crossfades (docs/motion.md M41) and plays the selection haptic.

## Accessibility

Each slot and duration is a button with its selected state announced, and the active slot also carries a check mark, so the state does not depend on color alone. Slots (36 pt) and chips (32 pt) grow to 44 pt (iOS) or 48 dp (Android). The header value is announced when it changes.
