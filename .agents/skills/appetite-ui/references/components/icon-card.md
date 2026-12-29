<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Icon Card (`IconCard`)

Figma: Icon Card `8225:10873`. Source: `src/components/IconCard.tsx`.
`import { IconCard } from '@appetite-ui/react-native';`

Icon Card leads with an icon instead of a picture. Use it for a category, a feature or a service in a grid or a rail.

## Figma property → prop

Size → `size` ('default' or 'compact', default 'default'); State Pressed → runtime (bg/weak-50, no shadow, both platforms); Title Text → `title`; Subtitle + Text → `subtitle`; Description + Text → `description`; Rating + Text → `rating` (star drawn); Price + Text → `price`; Badge → `badge` (label of the nested Badge, success soft pill as in Figma); Icon (swap) → `icon` (required); also `onPress`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { IconCard } from '@appetite-ui/react-native';

<IconCard
icon="house"
title="Stays"
subtitle="2,400 places"
rating="4.8 · 128"
description="Meta · Info"
badge="New"
onPress={openStays}
/>

// The smaller card, with a price:
<IconCard size="compact" icon="compass" title="Tours" price="$40 person" onPress={openTours} />
```

Only `icon` and `title` are required. Every other part of the card appears when you pass it, which
is what Figma's Subtitle, Description, Rating, Badge and Price switches do. The card is 340 pt wide (Default) or
240 pt (Compact), as in Figma; pass `style={{ width: '100%' }}` to make it fill its parent,
and give a rail of cards a horizontal scroll view.

The Icon Card, the Vertical Card and the Horizontal Card share `title`, `subtitle`,
`description`, `badge`, `price`, `rating`, `size` and
`onPress`, so moving from one to another changes the picture and nothing else.

**Do:** Lead with an icon for a category, feature or service in a grid or a rail.

**Don't:** Use it for a photo; that is Vertical Card or Horizontal Card.

SwiftUI (`AppetiteIconCard`):

```swift
AppetiteIconCard(icon: .glyph(.creditCard), title: "Payment methods", subtitle: "2 cards") { opened = true }
```

Jetpack Compose (`AppetiteIconCard`):

```kotlin
AppetiteIconCard(icon = AppetiteIconSlot.Named("credit-card"), title = "Payment methods", subtitle = "2 cards", onPress = { openPayments() })
```

Flutter (`IconCard`):

```dart
const IconCard(icon: AppetiteIconSlot.name('credit-card'), title: 'Payment methods', subtitle: '2 cards', onPress: openPayments)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title Text. |
| `subtitle` | string |  | Figma Subtitle + Subtitle Text. Shown when set. |
| `description` | string |  | Figma Description + Description Text, for example "Meta · Info". Shown when set. |
| `badge` | string |  | Figma Badge: the label of the nested Badge pinned to the top right corner (Figma shows "New"). The Badge is a success tone, soft pill, as in Figma. Shown when set. |
| `badgeState` | BadgeState | "success" | Figma Badge, nested Badge property State. Default "success" (the Figma instance). |
| `badgeVariant` | BadgeVariant | "soft" | Figma Badge, nested Badge property Style. Default "soft" (the Figma instance). |
| `price` | string |  | Figma Price + Price Text, for example "$180 night". Shown when set. |
| `rating` | string |  | Figma Rating + Rating Text, for example "4.8 · 128". A star is drawn before it. Shown when set. |
| `icon` (required) | IconSlot |  | Figma Icon (instance swap): an icon name or an element, drawn in the tile. The tile is always there, so this is required. |
| `size` | 'default' \| 'compact' | "default" | Figma Size. Default "default" (the Figma default). |
| `onPress` | () => void |  | Makes the card a button. Figma State=Pressed is the press feedback and is not a prop. |
| `accessibilityLabel` | string |  | Overrides the spoken label. Default: the visible texts in reading order. |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins, width). The card is 340 pt wide (Default) or 240 pt (Compact); pass `width` to change that. |
| `testID` | string |  |  |

## Figma mapping

Every property of Icon Card 8225:10873 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Default \| Compact | `size` 'default' \| 'compact' (default 'default') |
| `State` Default \| Pressed | runtime (press): bg/weak-50 fill, no shadow |
| `Title Text` | `title` |
| `Subtitle` + `Subtitle Text` | `subtitle` |
| `Description` + `Description Text` | `description` |
| `Rating` + `Rating Text` | `rating` (the star is drawn for you) |
| `Price` + `Price Text` | `price` |
| `Badge` | `badge` (the label of the nested Badge) |
| `Icon` (instance swap) | `icon` (an icon name or an element; required) |
| none in Figma | `onPress`, `accessibilityLabel`, `style`, `testID` |

The nested Badge keeps Figma's defaults, a soft pill in the success tone: its State, Style and Type are overrides on
the Badge instance, not Icon Card properties, so code does not expose them. Figma has no variant with Price on, so
its position and style are read from the hidden layer and were not compared against a render. The Badge sits
absolutely at the top right (16 pt from the top, 18 pt from the right on Default, 16 pt on Compact) and does not move
the other parts.

## Platform

The same card on iOS and Material, including the Pressed state: the fill turns bg/weak-50 and the drop shadow goes,
as in the Figma variant, and no Material state layer is added. The card is at least 240 by 160 pt, above the 44 pt
(iOS) and 48 dp (Material) touch minimums.

## Accessibility

With `onPress` the whole card is one button. Its spoken label is the visible texts in reading order (title,
subtitle, rating, description, price, badge); pass `accessibilityLabel` to say it your way, for example
"Stays, 2,400 places, rated 4.8 from 128 reviews". The star and the Badge are hidden from screen readers because the
label already says them. Without `onPress` the card is a static group with no role.
