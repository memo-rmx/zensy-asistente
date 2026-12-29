<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Toolbar (`Toolbar`)

Figma: Toolbar `10100:155`. Source: `src/components/Toolbar.tsx`.
`import { Toolbar } from '@appetite-ui/react-native';`

Toolbar is the bar of icon actions under a screen or a piece of content: share, save, move, delete, and one primary action when the screen has one. It is the Figma component, with the actions as data.

## Figma property → prop

Actions{2, 3, 4} → length of `actions` (2 to 4); nested Button Icon Swap → `actions[].icon`; (Icon Only, no text) → `actions[].label` (screen reader label, required); nested Button press → `actions[].onPress`; Primary{False, True} → `primary` (an action `{ icon, label, onPress }`; omit for False); also `accessibilityLabel` (the bar), `style`, `testID`

## Usage

Pass two to four actions. Add primary for Figma's Primary=True.

```tsx
import { Toolbar } from '@appetite-ui/react-native';

// Primary=False: the actions spread across the bar.
<Toolbar
actions={[
    { icon: 'share-2', label: 'Share', onPress: share },
    { icon: 'bookmark', label: 'Save', onPress: save },
    { icon: 'trash-2', label: 'Delete', onPress: remove },
]}
/>

// Primary=True: the actions stay left, the primary sits at the right edge.
<Toolbar
actions={[
    { icon: 'share-2', label: 'Share', onPress: share },
    { icon: 'bookmark', label: 'Save', onPress: save },
]}
primary={{ icon: 'plus', label: 'Add', onPress: add }}
/>
```

The bar fills the width it is given and is 62 pt tall. Place it yourself, for example at the bottom of a
screen above the safe area: `style={{ position: 'absolute', left: 0, right: 0, bottom: insets.bottom }}`.

**Do:** Group icon actions on content, each with an accessibility label.

**Don't:** Use it for top-level navigation; that is Navigation.

SwiftUI (`AppetiteToolbar`):

```swift
AppetiteToolbar(actions: [
    AppetiteToolbarAction(icon: .glyph(.share2), label: "Share") { lastAction = "share" },
    AppetiteToolbarAction(icon: .glyph(.trash2), label: "Delete") { lastAction = "delete" },
])
```

Jetpack Compose (`AppetiteToolbar`):

```kotlin
AppetiteToolbar(actions = listOf(
    ToolbarAction("share-2", "Share") { sharePhoto() },
    ToolbarAction("trash-2", "Delete") { deletePhoto() },
))
```

Flutter (`Toolbar`):

```dart
const Toolbar(actions: <ToolbarAction>[
ToolbarAction(icon: AppetiteIconSlot.name('share-2'), label: 'Share', onPress: sharePhoto),
ToolbarAction(icon: AppetiteIconSlot.name('trash-2'), label: 'Delete', onPress: deletePhoto),
])
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `actions` (required) | readonly ToolbarAction[] |  | The icon actions, two to four (Figma Actions{2, 3, 4}), spread across the bar. With `primary` they stay together at the left. |
| `primary` | ToolbarAction |  | Figma Primary=True: one more action at the end of the bar, drawn as a brand filled Button. Leave it out for Primary=False. |
| `accessibilityLabel` | string |  | Label of the whole bar for screen readers, for example "Photo actions". |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins, position). The bar fills the width it is given; its height is 62. |
| `testID` | string |  |  |

## Figma mapping

Every property of Toolbar 10100:155 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Actions` 2 \| 3 \| 4 | the length of `actions` |
| nested Button `Icon Swap` (each action) | `actions[].icon` |
| no text on the nested Buttons (Icon Only) | `actions[].label`, the screen reader label |
| nested Button press | `actions[].onPress` |
| `Primary` False \| True | `primary` (an action; leave it out for False) |
| primary Button `Icon Swap` (plus in Figma) | `primary.icon` |

Actions {2, 3, 4} counts the neutral actions; Primary adds one more Button after them, so the widest bar is four actions and a primary. The actions are Figma's Button with Type Neutral, Style Link, Size md and Icon Only; the primary is Type Brand, Style Filled, Size md and Icon Only. Figma holds a hidden spacer in the bar; it is not drawn.

## Platform

The same bar on iOS and Material, as in the Figma component (it binds no platform values). Each action is a Button, so pressed feedback follows the platform: Figma's Pressed colors on iOS, a state layer at M3 pressed opacity on Material.

`Platform behaviour.` Place the bar above the device's bottom inset. Its icon buttons show their label in the iOS Large Content Viewer (long press) at larger text sizes.

## Accessibility

The bar has role toolbar; set `accessibilityLabel` to name it. Every action is a Button with role button and its `label` (TypeScript requires it, there is no visible text). The Buttons are 44 pt on iOS and grow to 48 dp on Material with hitSlop, which the 4 pt gap between neighbours leaves room for.
