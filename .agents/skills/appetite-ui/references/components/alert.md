<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Alert (`Alert`)

Figma: Alert `125:613`. Source: `src/components/Alert.tsx`.
`import { Alert } from '@appetite-ui/react-native';`

Alert asks for a decision that blocks the flow. Verified, Error, Success and Warning set the icon and the primary button. It is controlled.

## Figma property → prop

Type → `type` ('verified' default); Message → `message`; Alert Text → `alertText`; buttons → `secondaryAction` and `primaryAction` { text, onPress, loading, disabled }; also `open`, `onClose`, `presentation`, `typeLabel`, `style`, `testID`

## Usage

```tsx
import { Alert } from '@appetite-ui/react-native';

const [open, setOpen] = useState(false);
const close = () => setOpen(false);
<Alert
open={open}
onClose={close}
type="error"
message="Delete this trip?"
alertText="Its bookings and notes are removed from all your devices."
secondaryAction={{ text: 'Keep', onPress: close }}
primaryAction={{ text: 'Delete', onPress: deleteTrip }}
/>
```

The scrim does not close the alert: a button, Android Back, Escape or VoiceOver's escape does. The name shadows React Native's `Alert` API; import one of them under another name when a file needs both.

**Do:** Ask for a decision that blocks the flow, such as confirming a delete.

**Don't:** Use it for news or success; a Toast or an inline message does not stop the user.

SwiftUI (`AppetiteAlert`):

```swift
AppetiteAlert(message: "Delete this trip?", alertText: "Its bookings and notes are removed from all your devices.", type: .error,
              open: open, onClose: { open = false },
              primaryAction: AppetiteModalAction(text: "Delete") { open = false },
              secondaryAction: AppetiteModalAction(text: "Keep") { open = false })
```

Jetpack Compose (`AppetiteAlert`):

```kotlin
AppetiteAlert(
    message = "Delete this trip?", alertText = "Its bookings and notes are removed from all your devices.", type = AlertType.Error,
    open = open, onClose = { open = false },
    primaryAction = ModalAction("Delete", { open = false }), secondaryAction = ModalAction("Keep", { open = false }),
)
```

Flutter (`Alert`):

```dart
Alert(
message: 'Delete this trip?',
alertText: 'Its bookings and notes are removed from all your devices.',
type: AlertType.error,
open: open,
onClose: () => open = false,
primaryAction: ModalAction(text: 'Delete', onPress: () => open = false),
secondaryAction: ModalAction(text: 'Keep', onPress: () => open = false),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'verified' \| 'error' \| 'success' \| 'warning' | "verified" | Figma Type: the status icon and the color of the primary action. Default "verified". |
| `message` (required) | string |  | Figma Message: the heading (xl/emphasized). |
| `alertText` | string |  | Figma Alert Text: the line under the heading. |
| `primaryAction` | AlertAction |  | The second button (Button md Link, Type Error on type "error", Brand otherwise). |
| `secondaryAction` | AlertAction |  | The first button (Button md Link, Type Neutral; Figma's "Dismiss"). |
| `open` (required) | boolean |  | Shown or hidden. Controlled. Ignored with presentation "inline". |
| `onClose` (required) | () => void |  | Called by Android Back, Escape and VoiceOver's escape. A tap on the scrim does not close an alert. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) presents the alert over the app with a scrim. "inline" draws the card where it is placed. |
| `typeLabel` | string | the | Screen reader name of the status icon. Default the type in English ("Error", "Success", "Warning", "Verified"). |
| `style` | StyleProp<ViewStyle> |  | Layout of the card. |
| `testID` | string |  |  |

## Figma mapping

Every property of Alert 125:613 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Verified \| Error \| Success \| Warning | `type` ('verified' default) |
| `Message` | `message` |
| `Alert Text` | `alertText` |
| Buttons (Button md Link, no property) | `secondaryAction` (neutral, first) and `primaryAction` (error on Error, else brand) |

## Platform

The kit draws the same alert on iOS and Material, as Figma does. The system alert (React Native's Alert API) stays the alternative. It opens and closes with the dialog motions (docs/motion.md M23).

## Accessibility

The card has the alert role, so screen readers announce it when it opens; the status icon has a label ("Error", "Warning" and so on, or `typeLabel`), so the type is not told by color alone. Both buttons keep a 44 pt (iOS) or 48 dp (Android) touch area.
