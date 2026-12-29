<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Compact Button (`CompactButton`)

Figma: Compact Button `173:7265`. Source: `src/components/CompactButton.tsx`.
`import { CompactButton } from '@appetite-ui/react-native';`

Compact Button is a small round icon button for toolbars, sheet headers and image overlays.

## Figma property → prop

Decision: its own component (32 pt, Styles Button does not have; architecture.md keeps the icon-only buttons separate); public since 1.2, the nested close buttons keep using shared/CompactButton. Style → `variant` ('outline' default); State Pressed, Focused → runtime; Disabled → `disabled`; Icon Swap → `icon` (x default); **not in Figma:** `onPress`, `accessibilityLabel` (required), `style`, `testID`; hit area grown to 44 / 48 with hitSlop

## Usage

```tsx
import { CompactButton } from '@appetite-ui/react-native';

<CompactButton accessibilityLabel="Close" onPress={close} />
<CompactButton variant="white" icon="share" accessibilityLabel="Share" onPress={share} />
```

Modal, Modal Sheet, Action Sheet, Toast, Counter Input and the pickers already draw it for their own buttons.

**Do:** Use it for a close, back or more control in dense chrome such as sheet headers and toolbars, always with an accessibilityLabel.

**Don't:** Use it for the main action of a screen; that is Button.

SwiftUI (`AppetiteCompactButton`):

```swift
HStack(spacing: 12) {
    AppetiteCompactButton(accessibilityLabel: "Close") {}
    AppetiteCompactButton(icon: .glyph(.share), variant: .white, accessibilityLabel: "Share") {}
}
```

Jetpack Compose (`AppetiteCompactButton`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    AppetiteCompactButton("Close", onPress = {})
    AppetiteCompactButton("Share", icon = AppetiteIconSlot.Named("share"), variant = CompactButtonVariant.White, onPress = {})
}
```

Flutter (`CompactButton`):

```dart
const Row(
spacing: apSpace3,
children: <Widget>[
    CompactButton(accessibilityLabel: 'Close', onPress: uploadFile),
    CompactButton(accessibilityLabel: 'Share', icon: AppetiteIconSlot.name('share'), variant: CompactButtonVariant.white, onPress: uploadFile),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `icon` | IconSlot | "x" | Figma Icon Swap. An IconName is drawn at 20 pt. Default "x" (Figma's default). |
| `variant` | CompactButtonVariant | "outline" | Figma Style. Default "outline". |
| `disabled` | boolean |  | Figma State=Disabled. |
| `onPress` | () => void |  |  |
| `accessibilityLabel` (required) | string |  | Required: the button has no visible text. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Compact Button 173:7265 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Style` Outline, Transparent, White | `variant` ('outline' default, as in Figma) |
| `State` Default, Pressed, Focused | runtime (the press, keyboard focus) |
| `State` Disabled | `disabled` |
| `Icon Swap` | `icon` (x default) |
| none in Figma | `onPress`, `accessibilityLabel` (required), `style`, `testID` |

## Platform

The same 32 pt circle on iOS and Material: a 20 pt icon in fg/soft-500 (pressed fg/sub-700); Outline bg/white-0 with a
border/soft-100 border, White bg/white-0, Transparent no fill; pressed bg/soft-100, disabled bg/weak-50. Focused shows
the brand focus ring. On iOS a pressed button also scales down a little. The touch area grows to 44 pt (iOS) and 48 dp
(Android) around the 32 pt circle.

## Accessibility

Icon only, so `accessibilityLabel` is required. Announced as a button, and as disabled when it is.
