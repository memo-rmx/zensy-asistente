<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Vertical Card (`VerticalCard`)

Figma: Vertical Card `4498:9109`. Source: `src/components/VerticalCard.tsx`.
`import { VerticalCard } from '@appetite-ui/react-native';`

Vertical Card shows one item of a list, grid or carousel: a stay, a product, a class, a restaurant.

## Figma property → prop

Size → `size` ('default' default, 'compact'); State Pressed → runtime; Title Text → `title`; Subtitle + Text → `subtitle`; Description + Text → `description`; Image + Image Swap → `image` (a source; omitted = Figma's placeholder tile; false = Image off); Badge + nested Badge Label → `badge`; nested Badge State → `badgeState` (default 'success'); nested Badge Style → `badgeVariant` (default 'soft'); Price + Text → `price`; Rating + Text → `rating`; Favorite → `favorite` + `onFavoritePress` + `favoriteLabel` (required with favorite); Dots → `dots` (default false); also `onPress`, `accessibilityLabel`, `style`, `testID`

## Usage

Size defaults to Default (340 pt wide); Compact is 240 pt, built for carousels.

```tsx
import { VerticalCard } from '@appetite-ui/react-native';

<VerticalCard
title="Lakeside cabin"
subtitle="Ruka, Finland"
description="12 to 17 Feb"
rating="4.92 · 128"
image={require('./cabin.jpg')}
badge="New"
onPress={openStay}
/>

// Price, favorite and carousel dots over the image:
<VerticalCard
size="compact"
title="Riverside lodge"
subtitle="Levi, Finland"
rating="4.95"
price="$240 night"
image={require('./lodge.jpg')}
favorite
favoriteLabel="Add to favorites"
onFavoritePress={toggleFavorite}
dots
onPress={openStay}
/>

// A card that stretches in a grid column:
<VerticalCard title="Pine cabin" image={require('./pine.jpg')} style={{ width: '100%' }} />
```

Figma shows a gray placeholder tile where the photo goes; code shows the same tile until you pass `image`, and
`image={false}` removes the image area (Figma Image=false). The card keeps no
favorite state: Figma draws one heart and no "favorited" look, so the screen owns that state.

**Do:** Show one item of a grid or carousel with an image, title and meta line.

**Don't:** Set the card's radius or shadow; the theme sets them.

SwiftUI (`AppetiteVerticalCard`):

```swift
AppetiteVerticalCard(title: "Green curry", subtitle: "Thai, 25 min", price: "$12",
                     favoriteLabel: "Save Green curry", onFavoritePress: { favorite.toggle() })
```

Jetpack Compose (`AppetiteVerticalCard`):

```kotlin
AppetiteVerticalCard(title = "Green curry", subtitle = "Thai, 25 min", price = "$12",
    favoriteLabel = "Save Green curry", onFavoritePress = { toggleFavorite() })
```

Flutter (`VerticalCard`):

```dart
const VerticalCard(title: 'Green curry', subtitle: 'Thai, 25 min', price: r'$12',
    favoriteLabel: 'Save Green curry', onFavoritePress: toggleFavorite)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `favorite` | false \| true |  | Figma Favorite=false (the default). / Figma Favorite=true: the heart button over the image's top-right corner. |
| `title` (required) | string |  | Figma Title Text. |
| `subtitle` | string |  | Figma Subtitle + Subtitle Text. Leave it out for Subtitle=false. |
| `description` | string |  | Figma Description + Description Text (the meta line, "Meta · Info" in Figma). Leave it out for Description=false. |
| `image` | ImageSourcePropType \| false |  | Figma Image + Image Swap. A picture fills the image area (cover). Leave it out for Figma's default, the gray placeholder tile with the image icon; pass `false` for Image=false (no image area). |
| `badge` | string |  | Figma Badge, the nested Badge instance (Pill, Soft, State success) and its Label. Leave it out for Badge=false. Drawn over the image's top-left corner. |
| `badgeState` | BadgeState | "success" | Figma Badge, nested Badge property State. Default "success" (the Figma instance). |
| `badgeVariant` | BadgeVariant | "soft" | Figma Badge, nested Badge property Style. Default "soft" (the Figma instance). |
| `price` | string |  | Figma Price + Price Text ("$180 night" in Figma). Leave it out for Price=false. |
| `rating` | string |  | Figma Rating + Rating Text ("4.8 · 128" in Figma): the filled star and this text. Leave it out for Rating=false. |
| `dots` | boolean | false | Figma Dots: five page dots over the bottom of the image, the first one active, as Figma draws them. Decorative. Default false. |
| `size` | 'default' \| 'compact' | "default" | Figma Size. Default "default" (the Figma default). |
| `onPress` | () => void |  | Makes the card one button. Without it the card is display only. |
| `accessibilityLabel` | string |  | Spoken label of the card. Defaults to its texts: title, subtitle, description, rating, price, badge. |
| `style` | StyleProp<ViewStyle> |  | Layout (margins, alignSelf, width: Figma fixes 340 and 240, a list that stretches the card passes its own). |
| `testID` | string |  |  |
| `onFavoritePress` | () => void |  | Called when the heart is pressed. Figma draws one heart and no "favorited" look, so the card keeps no state. |
| `favoriteLabel` | string |  | Required: the heart has no visible text. For example "Add to favorites". |

## Figma mapping

Every property of Vertical Card 4498:9109 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Default \| Compact | `size` 'default' \| 'compact' (default 'default') |
| `State` Pressed | runtime (press) |
| `Title Text` | `title` |
| `Subtitle` + `Subtitle Text` | `subtitle` |
| `Description` + `Description Text` | `description` (the "Meta · Info" line) |
| `Image` + `Image Swap` | `image` (a source; left out = Figma's placeholder tile; `false` = Image=false) |
| `Badge` + the nested Badge's Label, State, Style | `badge`, `badgeState` (default 'success'), `badgeVariant` (default 'soft') |
| `Price` + `Price Text` | `price` |
| `Rating` + `Rating Text` | `rating` |
| `Favorite` | `favorite` + `onFavoritePress` + required `favoriteLabel` |
| `Dots` | `dots` (default false) |

Figma shows Title, Subtitle, Description, Rating and Badge by default and hides Price, Favorite and Dots; in code every one of them appears when you pass it. The card is 340 pt wide (Default) or 240 pt (Compact), the image 187 pt or 174 pt tall; pass `style` with a width to stretch it. Badge, Favorite and Dots sit at the fixed offsets Figma uses (16 pt from the card's corner; the dots 14 pt above the image's bottom edge), so they need the image: without one the badge and the heart sit on the text, as in Figma, and the dots are not drawn.

## Platform

The same card on iOS and Material. Figma has a Pressed variant and no platform values, so both platforms show the Figma pressed fill (bg/weak-50, no shadow) and no Material state layer.

`Platform behaviour.` The card has a Figma Pressed fill on both platforms, so no ripple. Pressing the Favorite button plays selection feedback: the iOS selection haptic, Android Segment_Tick from API 34 (Context_Click from API 23 to 33, nothing below); the card itself plays none. Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

With `onPress` the card is one button whose label is its texts joined with commas (title, subtitle, description, rating, price, badge); pass `accessibilityLabel` to say it differently. Without `onPress` the card is display only and its texts are read one by one. The favorite heart is its own button: `favoriteLabel` is required because it has no visible text, and its 36 pt frame gets a hit slop to 44 pt on iOS and 48 dp on Material. The carousel dots are decorative and hidden from screen readers. Figma has no Disabled, Selected or favorited state, so the card exposes none.
