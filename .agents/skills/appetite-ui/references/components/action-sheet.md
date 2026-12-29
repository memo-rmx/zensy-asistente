<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Action Sheet (`ActionSheet`)

Figma: Action Sheet `124:4488`. Source: `src/components/ActionSheet.tsx`.
`import { ActionSheet } from '@appetite-ui/react-native';`

Action Sheet offers a few actions tied to the current task: a floating card with the action rows Figma draws in its Content Slot. It presents like Modal Sheet and has the same header and buttons.

## Figma property → prop

Title → `title`; Subheadline + Subheadline Text → `subheadline`; Content Slot (List rows) → `actions` ({ label, description?, icon?, destructive?, onPress }[]); row List Label, Description, Leading Icon → `actions[].label`, `.description`, `.icon`; destructive rows ("state/error tokens, sit last") → `actions[].destructive`; buttons Button lg Filled (no property) → `primaryAction`; Button lg Link (no property) → `cancelLabel` (calls `onClose`); close button → built in, `closeLabel`; plus `open`, `onClose`, `presentation`, `style`, `testID`

## Usage

```tsx
import { ActionSheet } from '@appetite-ui/react-native';

<ActionSheet
open={open}
onClose={() => setOpen(false)}
title="Add to your day"
subheadline="Pick how you want to log this session."
actions={[
    { label: 'Start a workout', description: 'Track live from your watch', icon: 'dumbbell', onPress: startWorkout },
    { label: 'Log a meal', description: 'Search the food library', icon: 'utensils', onPress: logMeal },
    { label: 'Delete session', icon: 'trash-2', destructive: true, onPress: deleteSession },
]}
primaryAction={{ text: 'Start workout', onPress: startWorkout }}
cancelLabel="Not now"
/>
```

The sheet does not close itself when a row is pressed: set `open` to false in `onPress`. Put destructive
actions last, as Figma's component description asks. `primaryAction` takes `{ text, onPress, loading?, disabled? }`
like Modal Sheet's.

**Do:** Offer two to six actions tied to the current task, with a destructive one last.

**Don't:** Use it for navigation or for a form; a form belongs in a Modal Sheet.

SwiftUI (`AppetiteActionSheet`):

```swift
AppetiteActionSheet(actions: [
    AppetiteActionSheetAction(label: "Share photo", icon: .glyph(.share2)) { open = false },
    AppetiteActionSheetAction(label: "Delete photo", icon: .glyph(.trash2), destructive: true) { open = false },
], open: open, onClose: { open = false }, title: "Photo options", cancelLabel: "Cancel")
```

Jetpack Compose (`AppetiteActionSheet`):

```kotlin
AppetiteActionSheet(actions = listOf(
    ActionSheetAction("Share photo", onPress = { sharePhoto() }, icon = AppetiteIconSlot.Named("share-2")),
    ActionSheetAction("Delete photo", onPress = { deletePhoto() }, icon = AppetiteIconSlot.Named("trash-2"), destructive = true),
), open = open, onClose = { open = false }, title = "Photo options", cancelLabel = "Cancel")
```

Flutter (`ActionSheet`):

```dart
ActionSheet(actions: const <ActionSheetAction>[
ActionSheetAction(label: 'Share photo', icon: AppetiteIconSlot.name('share-2'), onPress: sharePhoto),
ActionSheetAction(label: 'Delete photo', icon: AppetiteIconSlot.name('trash-2'), destructive: true, onPress: deletePhoto),
], open: open, onClose: () => open = false, title: 'Photo options', cancelLabel: 'Cancel')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` | string |  | Figma Title. |
| `subheadline` | string |  | Figma Subheadline + Subheadline Text. |
| `actions` (required) | readonly ActionSheetAction[] |  | The rows Figma draws inside Content Slot (List instances). |
| `primaryAction` | ModalSheetAction |  | Figma's "buttons" frame, first button (Button, Size lg, Style Filled). |
| `cancelLabel` | string |  | Text of Figma's second button (Button, Size lg, Style Link). Pressing it calls onClose. Hidden when not set. |
| `open` (required) | boolean |  | Shown or hidden. Controlled. Ignored with presentation "inline". |
| `onClose` (required) | () => void |  | Called by the close button, the cancel button, the scrim and Android's back button. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) presents the sheet over the app with a scrim. "inline" draws only the sheet where it is placed (custom navigators, docs, tests). |
| `closeLabel` | string | "Close" | Screen reader label of the close button. Default "Close". |
| `style` | StyleProp<ViewStyle> |  | Layout of the sheet surface. |
| `testID` | string |  |  |

## Figma mapping

Every property of Action Sheet 124:4488 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Title` | `title` |
| `Subheadline` + `Subheadline Text` | `subheadline` |
| `Content Slot` (List rows) | `actions` |
| Row: List `Label` | `actions[].label` |
| Row: List `Description` + `Supporting Text` | `actions[].description` |
| Row: List `Leading Icon` + `Icon Swap` | `actions[].icon` |
| Row: destructive (component description: "state/error tokens, sit last") | `actions[].destructive` |
| Buttons: Button lg Filled (no property) | `primaryAction` |
| Buttons: Button lg Link (no property) | `cancelLabel`, calls `onClose` |
| Close button (Compact Button, no property) | always shown; calls `onClose` |
| (presentation, not in Figma) | `open`, `onClose`, `presentation` 'modal' \| 'inline', `closeLabel` |

The surface is Figma's own, not Modal Sheet's: a floating card inset 16 pt from the screen sides and bottom, radius 48 on all four corners, fill bg/raised, the dropShadow/2xl effect style (two drop shadows), padding 24 / 20 / 20 / 20, no drag handle and no back sheet. Modal Sheet is a bottom-attached sheet (radius 40 on top, bg/white-0, drag handle, back sheet, scrim bg/scrim), so the code draws each surface separately and shares only the presentation, the header and the button conventions. The scrim is static/static-black-950 at 45 % and does not blur: the Figma Scrim layer links the effect style backdropBlur/sm (8 pt), but its fill is opaque and the 45 % is layer opacity, so the blur sits under an opaque fill and Figma's own render shows the app behind it sharp (measured: pixels behind are 0.55 x the app plus 0.45 x black, text unblurred). Scrims dim and glass surfaces blur, so the code draws the plain dim on iOS and Android and no `BlurTarget` is needed for this component. The rows have no fill, so they show the card's bg/raised in Light and Dark.

## Platform

The same card on iOS and Material (the card binds no platform values). Figma's component description calls Action Sheet an iOS pattern and suggests Modal Sheet on Android; the code does not branch on it. Enter 200 ms and exit 120 ms with the sheet motion tokens. Android Back closes it.

`Platform behaviour.` Back on Android (also the predictive back gesture) and VoiceOver's two-finger Z on iOS call `onClose`; keep `open` true to refuse, because the sheet is controlled. Dragging the header, or the whole card while the rows do not scroll (Figma draws no handle), down dismisses the same way, as a request to `onClose`: a release past 25 % of the height or faster than 0.5 px per ms asks, and the sheet springs back if you keep `open` true (use it to confirm unsaved changes). The card keeps the larger of 16 pt and the device's bottom inset from the screen edge, so the actions clear the navigation or gesture bar: pass the insets once with `{'<AppetiteProvider safeAreaInsets={{ top, bottom }}>'}` (default: Figma's safe areas, 34 pt on iOS, 24 dp on Material). The sheet is at most the screen height minus the top inset and 16 pt, the list of rows scrolls when it would overflow, and the sheet rises with the keyboard. With Reduce Motion on it fades in instead of sliding. Inline presentation does none of this and is exactly Figma. Test with `android.predictiveBackGestureEnabled` before turning it on in your app.

`Patterns.` Use an Action Sheet for choices tied to the action the user just took (HIG: at most four buttons including Cancel, destructive rows last and Cancel last); Figma's own guidance is that Android apps prefer Modal Sheet. For picking a value from a list use Modal Sheet with radio List rows instead.

## Accessibility

The sheet is modal for screen readers, the title is a header and the close button reads "Close" (closeLabel to localize). Every row is a button announced as "label, description". Rows are 56 pt tall or more, above the 44 pt (iOS) and 48 dp (Android) minimum. The scrim, the close button and the cancel button all call onClose.
