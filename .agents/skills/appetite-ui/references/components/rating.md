<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Rating (`Rating`)

Figma: Rating `4118:247`. Source: `src/components/Rating.tsx`.
`import { Rating } from '@appetite-ui/react-native';`

Rating shows a score as stars, or takes one from 0 to 5.

## Figma property → prop

Style → `variant` ('display' default); Rating → `rating` (Display, 0 to 5, 3 default); Selected → `selected` (Interactive) + `onSelect`; layers Label/Rating, Label/Count → `score`, `count`; Label/Hint → `hint` (Figma's text for 0, 3, 5); **not in Figma:** `accessibilityLabel`, `style`, `testID`; Interactive stars grow to 44 / 48 with hitSlop

## Usage

```tsx
import { Rating } from '@appetite-ui/react-native';

<Rating rating={4} score="4.2" count="(128)" />
<Rating variant="interactive" selected={stars} onSelect={setStars} />
```

Display is compact and read-only, inline with a score and a review count. Interactive takes input; Figma's hints are "Tap to rate" (0), "Fair" (3) and "Excellent" (5), so pass `hint` for 1, 2 and 4.

**Do:** Use Display next to a score and a review count, and Interactive to ask for a rating.

**Don't:** Use Interactive to show an average; it is an input.

SwiftUI (`AppetiteRating`):

```swift
VStack(spacing: 12) {
    AppetiteRating(rating: 4, score: "4.2", count: "(128)")
    AppetiteRating(selected: stars) { stars = $0 }
}
```

Jetpack Compose (`AppetiteRating`):

```kotlin
var stars by remember { mutableIntStateOf(0) }
Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    AppetiteRating(rating = 4, score = "4.2", count = "(128)")
    AppetiteRating(selected = stars, onSelect = { stars = it })
}
```

Flutter (`Rating`):

```dart
int stars = 0;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => Column(
    mainAxisSize: MainAxisSize.min,
    spacing: apSpace3,
    children: <Widget>[
      const Rating(rating: 4, score: '4.2', count: '(128)'),
      Rating.interactive(selected: stars, onSelect: (int v) => setState(() => stars = v)),
    ],
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `variant` | 'display' \| 'interactive' | "display" | Figma Style. Default "display" (Figma's default). / Figma Style=Interactive. |
| `rating` | number | 3 | Figma Rating: filled stars, 0 to 5. Default 3 (Figma's default). |
| `score` | string |  | Figma "Label/Rating", the score, for example "4.2". Hidden when omitted. |
| `count` | string |  | Figma "Label/Count", for example "(128)". Hidden when omitted. |
| `accessibilityLabel` | string |  | Defaults to "<rating> out of 5" plus score and count. / Spoken name of the control. Default "Rating". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |
| `selected` | number |  | Figma Selected: the chosen stars, 0 to 5. |
| `onSelect` | (value: number) => void |  | Called with 1 to 5 when a star is tapped, or by the adjustable actions. |
| `hint` | string \| null |  | Figma "Label/Hint". Defaults to Figma's text for 0, 3 and 5 (none for 1, 2 and 4). Pass null to hide it. |

## Figma mapping

Every property of Rating 4118:247 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Style` Display, Interactive | `variant` ('display' default, as in Figma) |
| `Rating` 5, 4, 3, 0 | `rating` (Display; 0 to 5, 3 default) |
| `Selected` 0, 3, 5, None | `selected` (Interactive, required) + `onSelect` |
| layer Label/Rating, Label/Count | `score`, `count` (Display) |
| layer Label/Hint | `hint` (Interactive; Figma's text for 0, 3 and 5 by default, null hides it) |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material. Display: 16 pt stars 2 pt apart, score sm/emphasized, count xs. Interactive: 36 pt stars
8 pt apart with a hint under them; each star's touch area grows to 44 pt (iOS) and 48 dp (Android). Filled stars are
colors/yellow/400, empty ones bg/soft-100 (a fill in Display, an outline in Interactive, as in Figma).

## Accessibility

Display is one text element ("4 out of 5, 4.2, (128)", or `accessibilityLabel`). Interactive is one adjustable
element named "Rating" with the value "n of 5": swipe up or down (VoiceOver) or use the actions to change it.
