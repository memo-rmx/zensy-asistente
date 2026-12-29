<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Context Menu (`ContextMenu`)

Figma: Context Menu `10098:261`. Source: `src/components/ContextMenu.tsx`.
`import { ContextMenu } from '@appetite-ui/react-native';`

ContextMenu wraps an object; a long press opens a card of its actions, the destructive one last under a separator. It is controlled.

## Figma property → prop

Slot + Preview → `preview` (an element, shown when passed); items → `actions[]` { label, icon, destructive, disabled, onPress }; Pressed → touch state; object → `children` (long press calls `onOpen`); also `open`, `onClose`, `presentation`, `actionsLabel`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { ContextMenu } from '@appetite-ui/react-native';

const [open, setOpen] = useState(false);
const close = () => setOpen(false);
<ContextMenu
open={open}
onOpen={() => setOpen(true)}
onClose={close}
accessibilityLabel="Trip to Lisbon"
actions={[
    { label: 'Share', icon: 'share', onPress: close },
    { label: 'Rename', icon: 'pencil', onPress: close },
    { label: 'Delete', icon: 'trash', destructive: true, onPress: close },
]}
>
<TripCard />
</ContextMenu>
```

The menu opens under the object; with a `preview` the preview covers the object and the menu sits under it. It keeps 16 pt from the screen edges and scrolls when the actions do not fit.

**Do:** Collect the actions for one object behind a press and hold, with the destructive one last.

**Don't:** Hide an action only here; every action needs a visible way in too.

SwiftUI (`AppetiteContextMenu`):

```swift
AppetiteContextMenu(actions: [
    AppetiteContextMenuAction(label: "Share", icon: .glyph(.share)) { open = false },
    AppetiteContextMenuAction(label: "Delete", icon: .glyph(.trash), destructive: true) { open = false },
], open: open, accessibilityLabel: "Trip to Lisbon", onOpen: { open = true }, onClose: { open = false }) {
    Text("Trip to Lisbon")
}
```

Jetpack Compose (`AppetiteContextMenu`):

```kotlin
AppetiteContextMenu(
    actions = listOf(
        ContextMenuAction("Share", { open = false }, icon = AppetiteIconSlot.Named("share")),
        ContextMenuAction("Delete", { open = false }, icon = AppetiteIconSlot.Named("trash"), destructive = true),
    ),
    open = open, onOpen = { open = true }, onClose = { open = false }, accessibilityLabel = "Trip to Lisbon",
) { BasicText("Trip to Lisbon") }
```

Flutter (`ContextMenu`):

```dart
ContextMenu(
open: open,
onOpen: () => open = true,
onClose: () => open = false,
accessibilityLabel: 'Trip to Lisbon',
actions: <ContextMenuAction>[
    ContextMenuAction(label: 'Share', icon: const AppetiteIconSlot.name('share'), onPress: () => open = false),
    ContextMenuAction(label: 'Delete', icon: const AppetiteIconSlot.name('trash'), destructive: true, onPress: () => open = false),
],
child: const Text('Trip to Lisbon'),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `children` (required) | ReactNode |  | The object the menu belongs to. A long press on it calls onOpen. |
| `actions` (required) | readonly ContextMenuAction[] |  | The items (Figma _Context Menu Item instances); about seven at most. |
| `preview` | ReactNode |  | Figma Slot + Preview: the object drawn above the menu. Without it the menu sits under the object. |
| `open` (required) | boolean |  | Shown or hidden. Controlled. |
| `onOpen` (required) | () => void |  | Called by a long press on the object and by the screen reader's "Show actions". |
| `onClose` (required) | () => void |  | Called by a tap outside, Android Back, Escape and VoiceOver's escape. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) opens the menu over the app. "inline" draws Figma's variant (preview and menu) where it is placed. |
| `actionsLabel` | string | "Show actions" | Screen reader name of the "Show actions" action. Default "Show actions". |
| `accessibilityLabel` | string |  | Screen reader label of the object. |
| `style` | StyleProp<ViewStyle> |  | Layout of the object wrapper (inline: of the variant). |
| `testID` | string |  |  |

## Figma mapping

Every property of Context Menu 10098:261 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Slot` False \| True + `Preview` | `preview` (shown when passed) |
| _Context Menu Item `Label Text` | `actions[].label` |
| _Context Menu Item `Icon Swap` | `actions[].icon` |
| _Context Menu Item `State` Destructive | `actions[].destructive` (a separator is drawn before the first one) |
| _Context Menu Item `State` Disabled | `actions[].disabled` |
| _Context Menu Item `State` Pressed | runtime: while pressed |

Figma has no transition, no haptic and no placement rule for the menu; the code's choices are in docs/figma-2.7-proposals.md (L1, L2, L5).

## Platform

The kit draws the same menu on iOS and Material, as Figma does. The system context menu (.contextMenu on iOS) stays the alternative. Android Back and Escape, VoiceOver's escape and a tap outside close it; it fades in and out (docs/motion.md M42).

## Accessibility

Press and hold is not discoverable, so the object is a button with a "Show actions" accessibility action, and every action must also exist somewhere visible. The card is a menu and every action a menu item with its disabled state; destructive items say so in their hint, not only in red. Focus returns to the object when the menu closes.
