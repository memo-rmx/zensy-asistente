<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Floating Action Button (`FloatingActionButton`)

Figma: Floating Action Button `171:4485`. Source: `src/components/FloatingActionButton.tsx`.
`import { FloatingActionButton } from '@appetite-ui/react-native';`

Floating Action Button is the screen's one primary action. Pressed, it can open a list of labelled actions and turn into a close button: State Close and State Open in Figma.

## Figma property → prop

State Close → `open` false (default): a Button Brand Filled lg icon-only (`icon`, default "plus") with dropShadow/lg; State Open → `open` true with `actions` ({ icon, label, onPress }[], Figma draws four): the list above the button, the button turns into a Button Neutral Weak lg "x" (`closeLabel`); `onOpenChange`; `onPress` for the plain button; also `accessibilityLabel` (required; the main button also reports the expanded state when there are `actions`), `style`, `testID`

## Usage

Position it yourself: absolute, with bottom and right. The open list grows upward from the button.

```tsx
import { FloatingActionButton } from '@appetite-ui/react-native';

// State Close only: a round brand button with a plus.
<FloatingActionButton accessibilityLabel="New task" onPress={newTask} style={{ position: 'absolute', right: 24, bottom: 102 }} />

// With a speed dial: State Open shows the rows above the button and an x in its place.
const [open, setOpen] = useState(false);
<FloatingActionButton
open={open}
onOpenChange={setOpen}
accessibilityLabel="Create"
actions={[
    { icon: 'pencil', label: 'New post', onPress: newPost },
    { icon: 'camera', label: 'Upload photo', onPress: upload },
]}
style={{ position: 'absolute', right: 24, bottom: 102 }}
/>
```

Pressing a row calls its `onPress` and then `onOpenChange(false)`.

**Do:** Use one per screen for the primary action, above the bottom safe area.

**Don't:** Stack two of them or use it for a secondary action.

SwiftUI (`AppetiteFloatingActionButton`):

```swift
AppetiteFloatingActionButton(icon: .glyph(.plus), accessibilityLabel: "New note", onPress: { composing = true })
```

Jetpack Compose (`AppetiteFloatingActionButton`):

```kotlin
AppetiteFloatingActionButton(accessibilityLabel = "New note", onPress = { newNote() })
```

Flutter (`AppetiteFloatingActionButton`):

```dart
const AppetiteFloatingActionButton(accessibilityLabel: 'New note', onPress: newNote)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `open` | boolean | false | Figma State: true = Open, false = Close. Controlled; has an effect only when `actions` has rows. Default false. |
| `onOpenChange` | (open: boolean) => void |  | Called with the next state when the main button is pressed (with actions) or a row is pressed (false). |
| `actions` | readonly FloatingActionButtonAction[] |  | The speed dial's rows, top to bottom (Figma draws four). Leave out for a plain floating button. |
| `icon` | IconSlot | "plus" | Figma Icon Swap of the Close state's button. Default "plus" (what Figma shows). |
| `onPress` | () => void |  | Pressed without `actions`. With actions the main button toggles `open` instead. |
| `accessibilityLabel` (required) | string |  | Required: the button has no visible text. |
| `closeLabel` | string | "Close" | Screen reader label of the main button while open. Default "Close". |
| `style` | StyleProp<ViewStyle> |  | Layout only: position it with `position: 'absolute'`, `bottom` and `right`. The open list grows upward from the button. |
| `testID` | string |  |  |

## Figma mapping

Every property of Floating Action Button 171:4485 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Close | `open` false (default) |
| `State` Open | `open` true with `actions`, controlled by `onOpenChange` |
| Close: nested Button, Brand, Filled, lg, icon only, plus | the library `Button`; `icon` (default "plus") |
| Open: nested Button, Neutral, Weak, lg, icon only, x | the library `Button`; `closeLabel` names it for screen readers (default "Close") |
| Open: four rows (label chip and a Brand Filled lg icon-only Button, icon circle) | `actions`: `{'{ icon, label, onPress }[]'}` |

Figma's State Open is a 56 x 56 component with the row list drawn above it as an absolutely positioned layer. Code lays the list out in the column above the button instead, because Android does not deliver touches to a child outside its parent's bounds; the picture is the same, and the component grows upward when it opens, so anchor it with `bottom` and `right`. Figma draws no scrim and no press on a row's label, so there is none; pressing a row's label does the row's action. The sample labels and the circle icon are Figma's placeholders: pass your own.

Both buttons carry Figma's effect style dropShadow/lg; the row buttons have no shadow, as in Figma.

## Platform

The Android-native pattern, drawn the same on iOS as Figma does. The buttons are library Buttons, so the Pressed look is Button's: on iOS the Figma Pressed fill (brand/pressed), on Material the state layer over the unchanged fill. The hit area is the 56 pt button, above both touch minimums.

## Accessibility

The button is a button labelled by `accessibilityLabel` (required: it has no visible text) while closed, and by `closeLabel` while open. With `actions` it also reports the expanded state (collapsed, then expanded), so a screen reader says what pressing it does. Each row's button is labelled by the row's label; the chip beside it is hidden from screen readers so the action is not announced twice.
