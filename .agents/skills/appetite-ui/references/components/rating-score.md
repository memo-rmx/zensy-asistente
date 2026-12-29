<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Rating / Score (`RatingScore`)

Figma: Rating / Score `13325:130`. Source: `src/components/RatingScore.tsx`.
`import { RatingScore } from '@appetite-ui/react-native';`

Rating / Score is a compact score, one star plus the number, where five stars would be too heavy.

## Figma property → prop

Decision: its own component (one star and a number, Figma's own set). Size → `size` ('sm' default); Score → `score`; **not in Figma:** `accessibilityLabel`, `style`, `testID`; not interactive; star 13 / 16 pt

## Usage

```tsx
import { RatingScore } from '@appetite-ui/react-native';

<RatingScore score="4.9" />
<RatingScore score="4.9" size="md" />
```

Use it in cards and list rows next to a title. For the five star row with a review count, or to ask for a rating, use Rating.

**Do:** Use it in cards and list rows where five stars would be too heavy.

**Don't:** Use it to ask for a rating; that is Rating Interactive.

SwiftUI (`AppetiteRatingScore`):

```swift
AppetiteRatingScore(score: "4.9", size: .md)
```

Jetpack Compose (`AppetiteRatingScore`):

```kotlin
AppetiteRatingScore("4.9", size = RatingScoreSize.Md)
```

Flutter (`RatingScore`):

```dart
const RatingScore(score: '4.9', size: RatingScoreSize.md)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `score` (required) | string |  | Figma Score text, for example "4.9". |
| `size` | 'sm' \| 'md' | "sm" | Figma Size. Default "sm" (Figma's default). |
| `accessibilityLabel` | string |  | Defaults to "<score> out of 5". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Rating / Score 13325:130 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` sm, md | `size` (sm default, as in Figma) |
| `Score` | `score` |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material: a filled colors/yellow/400 star (13 pt at sm, 16 pt at md) and the score in sm/default text/strong-950, 4 pt apart, 20 pt tall. Not interactive.

## Accessibility

Read as one text element, "4.9 out of 5" by default (`accessibilityLabel` replaces it). The star is decorative.
