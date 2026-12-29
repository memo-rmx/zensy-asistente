<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Button / Overlay (`ButtonOverlay`)

Figma: Button / Overlay `13300:51`. Source: `src/components/ButtonOverlay.tsx`.
`import { ButtonOverlay } from '@appetite-ui/react-native';`

Button / Overlay is a round glass icon button that stays legible on any image, in both modes.

## Figma property → prop

Decision: its own component (a glass surface Button has no Style for; named like Chart / Bar → ChartBar). Size → `size` ('sm' default); State Pressed → runtime (iOS scales, M14); Icon Swap → `icon` (arrow-left default); **not in Figma:** `onPress`, `accessibilityLabel` (required), `style`, `testID`; no disabled (Figma has none); sm hit area grown with hitSlop

## Usage

```tsx
import { ButtonOverlay } from '@appetite-ui/react-native';

<ButtonOverlay accessibilityLabel="Back" onPress={goBack} />
<ButtonOverlay size="md" icon="share" accessibilityLabel="Share" onPress={share} />
```

Put it on photography or video. On Android the blur needs a `BlurTarget` around the content behind it, as for Top Bar
Glass; without one the button shows only its scrim.

**Do:** Put it on photography or video, for back, close, share or save, with an accessibilityLabel.

**Don't:** Use it on a plain background; there Compact Button or Button reads better.

SwiftUI (`AppetiteButtonOverlay`):

```swift
HStack(spacing: 8) {
    AppetiteButtonOverlay(accessibilityLabel: "Back") {}
    AppetiteButtonOverlay(icon: .glyph(.share), size: .md, accessibilityLabel: "Share") {}
}
```

Jetpack Compose (`AppetiteButtonOverlay`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AppetiteButtonOverlay("Back", onPress = {})
    AppetiteButtonOverlay("Share", icon = AppetiteIconSlot.Named("share"), size = ButtonOverlaySize.Md, onPress = {})
}
```

Flutter (`ButtonOverlay`):

```dart
const Row(
spacing: apSpace2,
children: <Widget>[
    ButtonOverlay(accessibilityLabel: 'Back', onPress: uploadFile),
    ButtonOverlay(accessibilityLabel: 'Share', icon: AppetiteIconSlot.name('share'), size: ButtonOverlaySize.md, onPress: uploadFile),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `icon` | IconSlot | "arrow-left" | Figma Icon Swap. An IconName is drawn in static/static-white-0. Default "arrow-left" (Figma's default). |
| `size` | 'sm' \| 'md' \| 'lg' | "sm" | Figma Size. Default "sm" (Figma's default). |
| `onPress` | () => void |  |  |
| `accessibilityLabel` (required) | string |  | Required: the button has no visible text. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, position on the image). |
| `testID` | string |  |  |

## Figma mapping

Every property of Button / Overlay 13300:51 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` sm, md, lg | `size` ('sm' default, as in Figma) |
| `State` Default, Pressed | runtime (the press) |
| `Icon Swap` | `icon` (arrow-left default) |
| none in Figma | `onPress`, `accessibilityLabel` (required), `style`, `testID` |

## Platform

The same circle on iOS and Material: 36, 44 or 56 pt with an 18, 20 or 24 pt white icon, filled with bg/scrim at 42 %
(58 % pressed) over a backdrop blur (backdropBlur/md). On iOS a pressed button also scales down a little. The sm
button's touch area grows to 44 pt (iOS) and 48 dp (Android). Figma has no Disabled or Focused state, so neither does
the code.

## Accessibility

Icon only, so `accessibilityLabel` is required. Announced as a button.
