<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Quick Action Button (`QuickActionButton`)

Figma: Quick Action Button `4442:209`. Source: `src/components/QuickActionButton.tsx`.
`import { QuickActionButton } from '@appetite-ui/react-native';`

Quick Action Button is a compact shortcut: a 56 pt tile with an icon and a one-word label under it.

## Figma property → prop

Type → `type` ('brand' default); State Pressed → runtime (press; iOS scales, M14); State Disabled → `disabled`; Text → `text`; Icon Swap → `icon` (IconName or element, diamond-plus default); **not in Figma:** `onPress`, `accessibilityLabel` (default: `text`), `style`, `testID`; a label wider than the tile widens the button (V9)

## Usage

```tsx
import { QuickActionButton } from '@appetite-ui/react-native';

<QuickActionButton text="Scan" icon="qr-code" type="neutral" onPress={scan} />
<QuickActionButton text="Upload" icon="cloud-upload" onPress={upload} />
```

It is not a Button: use it for a row of shortcuts, and Button for the action of a screen or a form. Keep the label to
one short word; a longer label makes the button wider than the tile.

**Do:** Put three to five shortcuts in a row or grid, each with a short one-word label.

**Don't:** Use it for the main action of a screen or a form; that is Button.

SwiftUI (`AppetiteQuickActionButton`):

```swift
HStack(spacing: 16) {
    AppetiteQuickActionButton("Upload", icon: .glyph(.cloudUpload)) {}
    AppetiteQuickActionButton("Files", icon: .glyph(.folder), type: .neutral) {}
}
```

Jetpack Compose (`AppetiteQuickActionButton`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    AppetiteQuickActionButton("Upload", icon = AppetiteIconSlot.Named("cloud-upload"), onPress = {})
    AppetiteQuickActionButton("Files", icon = AppetiteIconSlot.Named("folder"), type = QuickActionButtonType.Neutral, onPress = {})
}
```

Flutter (`QuickActionButton`):

```dart
const Row(
spacing: apSpace4,
children: <Widget>[
    QuickActionButton(text: 'Upload', icon: AppetiteIconSlot.name('cloud-upload'), onPress: uploadFile),
    QuickActionButton(text: 'Files', icon: AppetiteIconSlot.name('folder'), type: QuickActionButtonType.neutral, onPress: uploadFile),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `text` (required) | string | "Action" | Figma Text. Default "Action" in Figma; required here. |
| `icon` | IconSlot | "diamond-plus" | Figma Icon Swap. An IconName is drawn at 22 pt in the type's color. Default "diamond-plus" (Figma's default). |
| `type` | 'brand' \| 'neutral' \| 'success' \| 'warning' \| 'error' | "brand" | Figma Type. Default "brand". |
| `disabled` | boolean |  | Figma State=Disabled. |
| `onPress` | () => void |  |  |
| `accessibilityLabel` | string |  | Read by screen readers. Default: text. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Quick Action Button 4442:209 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Brand, Error, Neutral, Success, Warning | `type` ('brand' default, as in Figma) |
| `State` Default, Pressed | runtime (the press) |
| `State` Disabled | `disabled` |
| `Text` | `text` |
| `Icon Swap` | `icon` (diamond-plus default) |
| none in Figma | `onPress`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same tile on iOS and Material (the Figma component has no platform values): a 56 pt tile with radius 2xl (24), a
22 pt icon, and the label in xs/default 6 pt below it. Each type has its rest and pressed fill from Figma; Disabled is
bg/weak-50 with a gray icon and label. On iOS a pressed button also scales down a little. The tile is 56 x 78, above
the 44 pt and 48 dp touch minimum.

## Accessibility

A button named by its label (or `accessibilityLabel`), announced as disabled when it is.
