<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Date Picker (`DatePicker`)

Figma: Date Picker `172:6275`. Source: `src/components/DatePicker.tsx`.
`import { DatePicker } from '@appetite-ui/react-native';`

Date Picker chooses one date from a month grid, when the shape of the month matters. It is controlled.

## Figma property → prop

Sixth Week → `sixthWeek` (default false; on: always six rows); Actions → `actions` (default true) with `onDismiss`, `onSubmit`, `dismissLabel`, `submitLabel`; Header → `header` (default true) with `month`, `onMonthChange`, `previousMonthLabel`, `nextMonthLabel`; Card → `card` (default true); Edit Date → `formatMonth(month)`; day Active → `value` / `onValueChange`; Disabled → outside the month or outside `minDate` / `maxDate`; Today → `today` (default the device date); Marked → `markedDates`; Pressed → touch state; also `weekStartsOn` (default 1), `weekdayLabels`, `formatDayLabel`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { DatePicker } from '@appetite-ui/react-native';

const [date, setDate] = useState<Date | null>(null);
<DatePicker value={date} onValueChange={setDate} markedDates={deliveries} minDate={new Date()} onSubmit={save} onDismiss={close} accessibilityLabel="Delivery date" />
<DatePicker value={date} onValueChange={setDate} card={false} actions={false} />
```

Put it in a `ModalSheet` or on a screen. For a compact inline choice of a date, the system picker is the platform's own answer (docs/platform-conventions.md P08).

**Do:** Choose one date when the shape of the month helps, such as a delivery or booking day.

**Don't:** Use it for a birth date or a date far from today; type it or use the system picker.

SwiftUI (`AppetiteDatePicker`):

```swift
AppetiteDatePicker(value: date, minDate: Date(), onDismiss: {}, onSubmit: {}, accessibilityLabel: "Delivery date") { date = $0 }
```

Jetpack Compose (`AppetiteDatePicker`):

```kotlin
AppetiteDatePicker(value = date, onValueChange = { date = it }, minDate = AppetiteDay.today(), onDismiss = {}, onSubmit = {}, accessibilityLabel = "Delivery date")
```

Flutter (`DatePicker`):

```dart
DatePicker(value: date, onValueChange: (DateTime d) => date = d, minDate: DateTime.now(), onDismiss: goBack, onSubmit: saveChanges, accessibilityLabel: 'Delivery date')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | Date \| null |  | The selected day (Figma _Day Cell State=Active). Controlled; `null` selects nothing. |
| `onValueChange` (required) | (date: Date) => void |  | Called with the tapped day (local midnight). |
| `month` | Date |  | The month shown (any day in it). Controlled with `onMonthChange`; leave out to start at `value` or `today`. |
| `onMonthChange` | (month: Date) => void |  | Called with the first day of the month the header buttons move to. |
| `markedDates` | readonly Date[] |  | Days that carry Figma's Marked dot (events, deliveries). |
| `minDate` | Date |  | Days before this one are drawn and announced Disabled. |
| `maxDate` | Date |  | Days after this one are drawn and announced Disabled. |
| `today` | Date |  | The day drawn as Figma's State=Today. Default: the device's today. |
| `weekStartsOn` | 0 \| 1 | 1 | First column: 1 Monday (Figma), 0 Sunday. Default 1. |
| `weekdayLabels` | readonly string[] | "SU" | Weekday initials from Sunday to Saturday. Default "SU", "MO", "TU", "WE", "TH", "FR", "SA". |
| `formatMonth` | (month: Date) => string | English | The header text (Figma Edit Date). Default English "June 2026". |
| `formatDayLabel` | (date: Date) => string | English | A day's screen reader name. Default English "Tuesday, 16 June 2026". |
| `sixthWeek` | boolean | false | Figma Sixth Week: always draw six weeks. Default false (six only when the month needs them). |
| `header` | boolean | true | Figma Header: the month and its buttons. Default true. |
| `card` | boolean | true | Figma Card: the raised fill and shadow. Off places the grid flat on the screen. Default true. |
| `actions` | boolean | true | Figma Actions: Dismiss and Submit. Default true. |
| `onDismiss` | () => void |  | Dismiss pressed. |
| `onSubmit` | () => void |  | Submit pressed. |
| `dismissLabel` | string | "Dismiss" | Default "Dismiss". |
| `submitLabel` | string | "Submit" | Default "Submit". |
| `previousMonthLabel` | string | "Previous month" | Screen reader name of the previous-month button. Default "Previous month". |
| `nextMonthLabel` | string | "Next month" | Screen reader name of the next-month button. Default "Next month". |
| `accessibilityLabel` | string |  | Names the picker for screen readers, for example "Delivery date". |
| `style` | StyleProp<ViewStyle> |  | Layout only. The picker fills the width it is given (Figma: 264 pt or wider). |
| `testID` | string |  |  |

## Figma mapping

Every property of Date Picker 172:6275 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Sixth Week` (boolean, off) | `sixthWeek` (default false); a month that needs six weeks always shows them |
| `Actions` (boolean, on) | `actions` (default true), with `onDismiss`, `onSubmit`, `dismissLabel`, `submitLabel` |
| `Header` (boolean, on) | `header` (default true) |
| `Card` (boolean, on) | `card` (default true): the raised fill and shadow |
| _Date Selector `Edit Date` (text) | `formatMonth` of the shown `month` (default English "June 2026"); its chevron buttons call `onMonthChange` |
| _Day Label `Text` | `weekdayLabels` (default "MO" to "SU"), first column from `weekStartsOn` (default Monday) |
| _Day Cell `Date` | the day of the month, from `month` |
| _Day Cell `State` Default, Pressed | runtime |
| _Day Cell `State` Active | `value` + `onValueChange` |
| _Day Cell `State` Disabled | days of the other months, and days outside `minDate` and `maxDate` |
| _Day Cell `State` Today | `today` (default the device's today) |
| _Day Cell `Marked` | `markedDates` |
| _Day Cell `State` Range Start, Range Middle, Range End | not used by the Date Picker in Figma, so not in code (2.7 question) |

The grid fills the width it is given; Figma allows 264 pt and wider. Figma's sample month draws 31 days for June 2026; code computes the month, so its parity screen draws December 2025 (also a Monday and 31 days) under Figma's title. Code shows six weeks whenever a month needs them, so no day is lost with Sixth Week off.

## Platform

The kit draws the same grid on iOS and Material: Figma binds no platform token to it. Day cells use Figma's Pressed fill on both, the selection crossfades (docs/motion.md M41) and choosing a day plays the selection haptic. The month changes at once. The system date pickers (UIDatePicker, the Material date dialog) remain the platform alternative; Platform Bridge Native does not change this kit-drawn control.

## Accessibility

Each day is a button named with the full date ("Tuesday, 16 June 2026"), with "today" and "marked" added to the name and the selected and disabled states announced, so no state depends on color alone. Each 36 pt cell grows to 44 pt (iOS) or 48 dp (Android). The month title is a header and is announced when it changes; the chevron buttons are named "Previous month" and "Next month". Pass `formatDayLabel`, `formatMonth` and `weekdayLabels` for other languages.
