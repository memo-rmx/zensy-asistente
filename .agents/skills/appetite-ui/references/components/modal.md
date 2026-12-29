<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Modal (`Modal`)

Figma: Modal `209:1676`. Source: `src/components/Modal.tsx`.
`import { Modal } from '@appetite-ui/react-native';`

Modal is the centered dialog that interrupts the flow and asks for a decision: one primary and one secondary action.

## Figma property → prop

Title → `title`; Content Slot → `children` (a column, gap spacing/2); buttons frame (Button md Filled, Button md Link; no property) → `primaryAction`, `secondaryAction` ({ text, onPress, loading?, disabled? }); close button (Compact Button Transparent; no property) → always shown, calls `onClose`; plus `open` + `onClose`, `presentation` ('modal' default or 'inline'), `closeLabel`, `style`, `testID`

## Usage

The name shadows React Native's Modal: import React Native's as RNModal if you need both.

```tsx
import { Text } from 'react-native';
import { Modal } from '@appetite-ui/react-native';

<Modal
open={open}
onClose={() => setOpen(false)}
title="Discard changes?"
primaryAction={{ text: 'Discard', onPress: discard }}
secondaryAction={{ text: 'Keep editing', onPress: () => setOpen(false) }}
>
<Text>Your edits to this order are not saved yet.</Text>
</Modal>
```

The primary action is always Brand Filled, because Figma's Modal has fixed actions (a Button md Filled and a Button md Link) with no Type property: there is no red "Delete" button on a Modal. For a destructive confirmation, use one of these inside the library:

- **Action Sheet** with a row marked `destructive: true` (Figma draws it with the state/error tokens, and it sits last): `actions={[{ label: 'Delete order', icon: 'trash-2', destructive: true, onPress: remove }]}` plus `cancelLabel`. This is the iOS convention for a destructive choice tied to what the person just did.
- **Modal with its own action in the content slot**: leave `primaryAction` out, keep `secondaryAction` as the safe choice ("Keep"), and put `<Button type="error" text="Delete order" onPress={remove} />` in the slot. It is a library Button (Error Filled, md), so the colors and the hit area are Figma's, but it sits in the slot above the buttons row, not in it.

A destructive Modal variant is proposed for Figma 2.6 (docs/figma-2.6-proposals.md, A12); the code follows when Figma draws it.

**Do:** Ask for one decision with one primary and one secondary action.

**Don't:** Put a long form or scrolling content in it; use a Modal Sheet.

SwiftUI (`AppetiteModal`):

```swift
AppetiteModal(title: "Discard draft?", open: open, onClose: { open = false },
              primaryAction: AppetiteModalAction(text: "Discard") { open = false },
              secondaryAction: AppetiteModalAction(text: "Keep editing") { open = false })
```

Jetpack Compose (`AppetiteModal`):

```kotlin
AppetiteModal(title = "Discard draft?", open = open, onClose = { open = false },
    primaryAction = ModalAction("Discard", onPress = { open = false }),
    secondaryAction = ModalAction("Keep editing", onPress = { open = false }))
```

Flutter (`Modal`):

```dart
Modal(title: 'Discard draft?', open: open, onClose: () => open = false,
    primaryAction: ModalAction(text: 'Discard', onPress: () => open = false),
    secondaryAction: ModalAction(text: 'Keep editing', onPress: () => open = false))
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title. |
| `children` | ReactNode |  | Figma Content Slot. |
| `primaryAction` | ModalAction |  | The first button of Figma's "buttons" frame (Button, Size md, Style Filled). |
| `secondaryAction` | ModalAction |  | The second button of Figma's "buttons" frame (Button, Size md, Style Link). |
| `open` (required) | boolean |  | Shown or hidden. Controlled. Ignored with presentation "inline". |
| `onClose` (required) | () => void |  | Called by the close button, the scrim and Android's back button. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) presents the dialog over the app with a scrim. "inline" draws only the dialog where it is placed (custom navigators, docs, tests). |
| `closeLabel` | string | "Close" | Screen reader label of the close button and the scrim. Default "Close". |
| `style` | StyleProp<ViewStyle> |  | Layout of the dialog surface (for example a different width). |
| `testID` | string |  |  |

## Figma mapping

Every property of Modal 209:1676 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Title` | `title` |
| `Content Slot` | `children` |
| "buttons" frame: Button md Filled, Button md Link (no property) | `primaryAction`, `secondaryAction` |
| Close button (Compact Button, no property) | always shown; calls `onClose` |
| Hidden "Supporting text" (no property) | not drawn |
| (presentation, not in Figma) | `open`, `onClose`, `presentation` 'modal' \| 'inline', `closeLabel` |

The Figma Content Slot is a horizontal auto layout with 12 pt padding when empty; the one populated example in the file sets the padding to 0 and fills the width with a single child. Code stacks the children in a column with an 8 pt gap and no padding, like Modal Sheet's slot. Figma's example instance is 393 pt wide; the component is 340 pt, which is the default width (pass `style` to change it).

## Platform

The same dialog on iOS and Material: radius 4xl (40) on all corners, as the component binds, not platform/dialog/corner (12 on iOS, 28 on Android). The surface is bg/raised with Figma's dropShadow/2xl. It scales from 0.92 to 1 with the dialog-enter spring and fades in over 200 ms with the dialog-enter easing; it scales to 0.96 and fades out over 120 ms with the accelerate easing (Figma has no dialog exit token). The scrim fades with it. Android's Back button closes it.

`Platform behaviour.` Back on Android (also the predictive back gesture), VoiceOver's two-finger Z on iOS and a tap on the scrim call `onClose`; keep `open` true to refuse. The dialog stays centred between the device insets, is at most the screen height minus them, scrolls its content slot when it would overflow, and moves up with the keyboard. With Reduce Motion on it does not scale; the dialog and the scrim only fade. Inline presentation is exactly Figma.

## Accessibility

The dialog is modal for screen readers (accessibilityViewIsModal), the title is a header, the close button reads "Close" (closeLabel to localize) and its hit area grows to 44 pt on iOS and 48 dp on Android, and the scrim closes the dialog too. The buttons are Button md (44 pt, hit area grown to 48 dp on Material).
