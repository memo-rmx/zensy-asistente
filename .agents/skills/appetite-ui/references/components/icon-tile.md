<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# IconTile (`IconTile`)

Figma: IconTile `18283:57521`. Source: `src/components/IconTile.tsx`.
`import { IconTile } from '@appetite-ui/react-native';`

IconTile puts a Lucide icon on a rounded tile, the visual anchor of a paywall, a feature gate, an empty state or a Live Card.

## Figma property → prop

Style → `variant` ('solid' default); Size → `size` ('lg' default); Color → `color` ('brand' default); Icon → `icon` ('crown' default, a Lucide name or an element); **not in Figma:** `accessibilityLabel` (set: one image; unset: hidden), `style`, `testID`; not interactive

## Usage

```tsx
import { IconTile } from '@appetite-ui/react-native';

<IconTile icon="sparkles" color="feature" />
<IconTile icon="shield-check" variant="tint" size="md" color="success" />
```

Solid is the filled accent and stays legible on any surface in Light and Dark; Tint is the quiet version for lists and
secondary cards. lg is 56 pt with a 28 pt icon, md is 40 pt with a 20 pt icon.

**Do:** Use Solid as the one accent of a paywall, feature gate or empty state, and Tint in lists and secondary cards.

**Don't:** Make it a button; put the action next to it.

SwiftUI (`AppetiteIconTile`):

```swift
HStack(spacing: 12) {
    AppetiteIconTile()
    AppetiteIconTile(icon: .glyph(.sparkles), variant: .tint, size: .md, color: .feature, accessibilityLabel: "Premium feature")
}
```

Jetpack Compose (`AppetiteIconTile`):

```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    AppetiteIconTile()
    AppetiteIconTile(
        icon = AppetiteIconSlot.Named("sparkles"),
        variant = IconTileVariant.Tint,
        size = IconTileSize.Md,
        color = IconTileColor.Feature,
        accessibilityLabel = "Premium feature",
    )
}
```

Flutter (`IconTile`):

```dart
const Row(
mainAxisSize: MainAxisSize.min,
spacing: 12,
children: <Widget>[
    IconTile(),
    IconTile(
      icon: AppetiteIconSlot.name('sparkles'),
      variant: IconTileVariant.tint,
      size: IconTileSize.md,
      color: IconTileColor.feature,
      accessibilityLabel: 'Premium feature',
    ),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `icon` | IconSlot | "crown" | Figma Icon (instance swap): a Lucide icon name or an element. Default "crown" (Figma's default). |
| `variant` | 'solid' \| 'tint' | "solid" | Figma Style. Default "solid" (Figma's default). |
| `size` | 'lg' \| 'md' | "lg" | Figma Size. Default "lg" (Figma's default). |
| `color` | 'brand' \| 'success' \| 'warning' \| 'feature' \| 'information' | "brand" | Figma Color. Default "brand" (Figma's default). |
| `accessibilityLabel` | string |  | Set when the tile carries meaning on its own; otherwise it is hidden from screen readers. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Icon Tile 18283:57521 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| Style (Tint, Solid) | `variant` ('solid' default) |
| Size (lg, md) | `size` ('lg' default) |
| Color (Brand, Success, Warning, Feature, Information) | `color` ('brand' default) |
| Icon (instance swap) | `icon` ('crown' default; a Lucide name or an element) |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material (no native counterpart). Solid fills the accent (brand/base or state/*/base-500) with a
static/static-white-0 icon; Tint fills brand/alpha-10 or state/*/lighter-50 with the icon in the accent.

## Accessibility

Decorative by default: hidden from VoiceOver and TalkBack, because the text next to it carries the meaning. Pass
accessibilityLabel when the tile stands alone; it is then one image.
