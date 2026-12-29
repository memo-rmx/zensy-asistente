<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Badge / Overlay (`BadgeOverlay`)

Figma: Badge / Overlay `13301:44`. Source: `src/components/BadgeOverlay.tsx`.
`import { BadgeOverlay } from '@appetite-ui/react-native';`

Badge / Overlay is a glass tag with a white label that holds on any image, in both modes.

## Figma property → prop

Decision: its own component (a glass surface and static white label Badge's tones do not have; named like Button / Overlay). Size → `size` ('sm' default); Icon=True + Icon Swap → `icon` (omitted = Icon False, Figma's default; clock is the swap default); Label → `label`; Trailing + Trailing Swap → `trailing` (true = chevron-down, or an icon); **not in Figma:** `accessibilityLabel`, `style`, `testID`; not interactive

## Usage

```tsx
import { BadgeOverlay } from '@appetite-ui/react-native';

<BadgeOverlay label="25 min" icon="clock" />
<BadgeOverlay size="md" label="Sort" trailing />
```

Put it on photography or video, for a duration, a distance or a short flag. It is not a status badge: use Badge for status. On Android the blur needs a `BlurTarget` around the content behind it, as for Top Bar Glass.

**Do:** Put a short fact on photography: a duration, a distance or a one-word flag.

**Don't:** Use it for status on a plain surface; that is Badge.

SwiftUI (`AppetiteBadgeOverlay`):

```swift
HStack(spacing: 8) {
    AppetiteBadgeOverlay(label: "25 min", icon: .glyph(.clock))
    AppetiteBadgeOverlay(label: "Sort", size: .md, trailing: true)
}
```

Jetpack Compose (`AppetiteBadgeOverlay`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AppetiteBadgeOverlay("25 min", icon = AppetiteIconSlot.Named("clock"))
    AppetiteBadgeOverlay("Sort", size = BadgeOverlaySize.Md, trailing = true)
}
```

Flutter (`BadgeOverlay`):

```dart
const Row(
spacing: apSpace2,
children: <Widget>[
    BadgeOverlay(label: '25 min', icon: AppetiteIconSlot.name('clock')),
    BadgeOverlay(label: 'Sort', size: BadgeOverlaySize.md, trailing: true),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` (required) | string |  | Figma Label. |
| `size` | 'sm' \| 'md' | "sm" | Figma Size. Default "sm" (Figma's default). |
| `icon` | IconSlot |  | Figma Icon=True + Icon Swap: an icon before the label. An IconName is drawn in static/static-white-0. Omitted = Icon=False (Figma's default). |
| `trailing` | boolean \| IconSlot | false | Figma Trailing + Trailing Swap: an icon after the label. true draws Figma's default chevron-down. Default false. |
| `accessibilityLabel` | string |  | Defaults to label. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, position on the image). |
| `testID` | string |  |  |

## Figma mapping

Every property of Badge / Overlay 13301:44 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` sm, md | `size` ('sm' default, as in Figma) |
| `Icon` True, False + `Icon Swap` | `icon` (omitted = Icon False, Figma's default; Figma's swap default is clock) |
| `Label` | `label` |
| `Trailing` + `Trailing Swap` | `trailing` (true = chevron-down, Figma's default; or an icon) |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same pill on iOS and Material: 28 pt (sm, xs label, 14 pt icon) or 36 pt (md, sm label, 16 pt icon), filled with
bg/scrim at 42 % over a backdrop blur (backdropBlur/md) and a glass/border hairline. Label and icons are static white in
both modes. Not interactive.

## Accessibility

Read as one text element with its label (or `accessibilityLabel`). The icons are decorative.
