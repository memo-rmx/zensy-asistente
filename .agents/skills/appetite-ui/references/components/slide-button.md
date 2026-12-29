<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Slide Button (`SlideButton`)

Figma: Slide Button `18147:1422`. Source: `src/components/SlideButton.tsx`.
`import { SlideButton } from '@appetite-ui/react-native';`

Slide Button asks for a deliberate slide before an action that is hard to undo, such as ending a workout, paying or deleting.

## Figma property → prop

Type → `type` ('brand' default); State Sliding → runtime (the drag); Complete → `complete` (controlled) or after a slide; Disabled → `disabled`; Label → `label` ("Slide to finish"); Complete Label → `completeLabel` ("Finished"); Icon → `icon` (chevrons-right); **not in Figma:** `onComplete`, `accessibilityLabel`, `style`, `testID`; completes at 85 % (Figma's description), motion M46

## Usage

```tsx
import { SlideButton } from '@appetite-ui/react-native';

<SlideButton label="Slide to finish" completeLabel="Finished" onComplete={endWorkout} />
<SlideButton type="error" label="Slide to delete" completeLabel="Deleted" complete={deleted} onComplete={remove} />
```

Use it where an accidental tap would cost something; everywhere else use Button. Released at 85 % of the travel or more the thumb runs to the end and `onComplete` fires; below that it snaps back. Pass `complete` to control the state (for example to reset it).

**Do:** Use it for one action that is hard to undo, such as ending a workout, paying or deleting.

**Don't:** Use it for everyday actions; a tap on Button is quicker.

SwiftUI (`AppetiteSlideButton`):

```swift
AppetiteSlideButton(label: "Slide to delete", completeLabel: "Deleted", type: .error, complete: done) { done = true }
```

Jetpack Compose (`AppetiteSlideButton`):

```kotlin
var done by remember { mutableStateOf(false) }
AppetiteSlideButton(label = "Slide to delete", completeLabel = "Deleted", type = SlideButtonType.Error, complete = done, onComplete = { done = true })
```

Flutter (`SlideButton`):

```dart
bool done = false;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => SlideButton(
    label: 'Slide to delete',
    completeLabel: 'Deleted',
    type: SlideButtonType.error,
    complete: done,
    onComplete: () => setState(() => done = true),
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` | string | "Slide to finish" | Figma Label. Default "Slide to finish" (Figma's default). |
| `completeLabel` | string | "Finished" | Figma Complete Label. Default "Finished" (Figma's default). |
| `icon` | IconSlot | "chevrons-right" | Figma Icon Swap on the thumb. Default "chevrons-right" (Figma's default). |
| `type` | 'brand' \| 'error' | "brand" | Figma Type: brand commits, error destroys. Default "brand". |
| `disabled` | boolean |  | Figma State=Disabled. |
| `complete` | boolean |  | Figma State=Complete, controlled. Omitted: the button completes on its own after a slide and stays complete. |
| `onComplete` | () => void |  | Called once when a slide (or the accessibility activate action) completes. |
| `accessibilityLabel` | string |  | Defaults to the label shown. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). |
| `testID` | string |  |  |

## Figma mapping

Every property of Slide Button 18147:1422 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Brand, Error | `type` ('brand' default, as in Figma) |
| `State` Default, Sliding, Complete, Disabled | Default: rest; Sliding: runtime (the drag); Complete: `complete` (controlled) or after a slide; Disabled: `disabled` |
| `Label` | `label` ("Slide to finish" default) |
| `Complete Label` | `completeLabel` ("Finished" default) |
| `Icon` (swap) | `icon` (chevrons-right default) |
| none in Figma | `onComplete`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same control on iOS and Material: a 56 pt track with a 48 pt thumb 4 pt inside it. The thumb follows the finger,
then runs to the end or back in 320 ms (motion/duration/slow, motion/easing/emphasized; it jumps under Reduce Motion).
In a right to left layout it starts at the right. The width follows the parent (Figma draws 345 pt).

## Accessibility

One button with the label shown (Figma's description): activating it completes the action, so no one has to drag.
Disabled is announced. After completion the button reads the complete label.
