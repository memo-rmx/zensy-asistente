<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Horizontal Card (`HorizontalCard`)

Figma: Horizontal Card `8225:8874`. Source: `src/components/HorizontalCard.tsx`.
`import { HorizontalCard } from '@appetite-ui/react-native';`

Horizontal Card is one tappable item of a list or feed: a booking, a restaurant, an exercise.

## Figma property → prop

Size → `size` ('default' default, 'compact'); State Pressed → runtime (bg/weak-50, no shadow); Title Text → `title`; Subtitle + Text → `subtitle`; Description + Text → `description` (one line); Image + Image Swap → `image` (a source; omitted = Figma's placeholder tile; false = Image off); Badge + nested Label → `badge`, nested State → `badgeState` (default 'success'); Rating + Text → `rating`; Price + Text → `price`; Status + nested Label → `status`, nested State → `statusState` (default 'neutral'); also `onPress`, `accessibilityLabel`, `style`, `testID`

## Usage

Size defaults to Default, like the Figma component.

```tsx
import { HorizontalCard } from '@appetite-ui/react-native';

<HorizontalCard
title="Overhead press"
subtitle="Shoulders"
description="4 sets · 8 reps"
rating="4.8 · 128"
image={require('./overhead-press.jpg')}
onPress={openExercise}
/>
<HorizontalCard size="compact" title="Lakeside cabin" subtitle="Whole cabin · 4 guests" rating="4.92 · 128" price="$180 night" image={cabin} onPress={openStay} />
<HorizontalCard size="compact" title="Harbor loft" subtitle="Bergen · 8 to 11 March" status="Pay balance" statusState="warning" image={loft} onPress={openBooking} />
```

**Do:** Use it for one tappable item of a list or feed, with the whole card as the target.

**Don't:** Put several buttons inside it; open a detail screen instead.

SwiftUI (`AppetiteHorizontalCard`):

```swift
AppetiteHorizontalCard(title: "Green curry", subtitle: "Thai, 25 min", price: "$12", rating: "4.8") { opened = true }
```

Jetpack Compose (`AppetiteHorizontalCard`):

```kotlin
AppetiteHorizontalCard(title = "Green curry", subtitle = "Thai, 25 min", price = "$12", rating = "4.8", onPress = { openRecipe() })
```

Flutter (`HorizontalCard`):

```dart
const HorizontalCard(title: 'Green curry', subtitle: 'Thai, 25 min', price: r'$12', rating: '4.8', onPress: openRecipe)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title Text. |
| `subtitle` | string |  | Figma Subtitle + Subtitle Text. Leave it out for Subtitle=false. |
| `description` | string |  | Figma Description + Description Text (the layer is named "Meta · Info"): one line under the subtitle. Leave it out for Description=false. |
| `image` | ImageSourcePropType \| false |  | Figma Image + Image Swap. A picture source fills the square (cover). Left out, the card shows Figma's default swap, the placeholder tile with an image icon. `false` is Image=false: no square, the text takes the full width. |
| `badge` | string |  | Figma Badge (the nested Badge's Label): a pill over the picture's top left corner. Leave it out for Badge=false. |
| `badgeState` | BadgeState | "success" | Figma Badge, nested Badge property State. Default "success" (the Figma instance). |
| `badgeVariant` | BadgeVariant | "soft" | Figma Badge, nested Badge property Style. Default "soft" (the Figma instance). |
| `price` | string |  | Figma Price + Price Text, for example "$180 night". Leave it out for Price=false. |
| `rating` | string |  | Figma Rating + Rating Text, for example "4.8 · 128". The star is always drawn. Leave it out for Rating=false. |
| `status` | string |  | Figma Status (the nested Badge's Label): a pill under the text, for example "Confirmed". Leave it out for Status=false. |
| `statusState` | BadgeState | "neutral" | Figma Status, nested Badge property State. Default "neutral" (the Figma instance). |
| `size` | 'default' \| 'compact' | "default" | Figma Size. Default "default". |
| `onPress` | () => void |  | Makes the card a button. State=Pressed is shown while it is pressed. |
| `accessibilityLabel` | string |  | Defaults to the visible texts joined with commas (badge, title, subtitle, description, rating, price, status). |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Horizontal Card 8225:8874 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Default \| Compact | `size` 'default' \| 'compact' (default 'default') |
| `State` Default \| Pressed | runtime (press); Pressed shows bg/weak-50 and no shadow while `onPress` is set and the card is held |
| `Title Text` | `title` |
| `Subtitle` + `Subtitle Text` | `subtitle` |
| `Description` + `Description Text` (layer "Meta · Info") | `description` (one line) |
| `Image` + `Image Swap` | `image`: an image source, left out for the placeholder, `false` for Image=false |
| `Badge` (nested Badge, Label) | `badge`; its State → `badgeState` (default 'success') |
| `Rating` + `Rating Text` | `rating` |
| `Price` + `Price Text` | `price` |
| `Status` (nested Badge, Label) | `status`; its State → `statusState` (default 'neutral') |

Figma shows the subtitle, description, rating, badge and the placeholder picture by default; in code a text appears when you pass it, and the picture is the placeholder until you pass `image`. Figma's Price and Status are off by default, as they are here. Badge and Status are instances of the Badge component (Pill, Soft); the card exposes only their label and State, because the Figma instances expose those.

## Platform

The same card on iOS and Material, with Figma's Pressed colors on both (no Material state layer: Figma has a Pressed variant and no platform values). The 1 pt stroke is drawn outside the card, as Figma's OUTSIDE stroke is. The card fills its parent's width (Figma 340). Both sizes are taller than the touch minimums (108 pt Compact, 148 pt Default), so no hit slop is needed.

## Accessibility

The card is one element: a button when `onPress` is set, labelled by its texts (badge, title, subtitle, description, rating, price, status) or by `accessibilityLabel`. The picture and the star are decorative and hidden from screen readers; say what the picture shows in `accessibilityLabel` when it matters. Figma has no Disabled or Selected state for the card.
