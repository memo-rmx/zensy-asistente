<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Pagination (`Pagination`)

Figma: Pagination `4115:210`. Source: `src/components/Pagination.tsx`.
`import { Pagination } from '@appetite-ui/react-native';`

Pagination shows the position within a paged sequence and moves to another page.

## Figma property → prop

Style → `variant` ('dots' default); Active → derived from `page` (1 First, `count` Last, else Center); _Dot Active → the dot of `page`; _Page Active → current page, Pressed → runtime, Disabled → the "..." gap; _Chevron Disabled → derived (previous at page 1, next at `count`); **not in Figma:** `count`, `page`, `onPageChange`, `previousLabel`, `nextLabel`, `accessibilityLabel`; which numbers show for other counts (V7)

## Usage

```tsx
import { Pagination } from '@appetite-ui/react-native';

const [page, setPage] = useState(1);

// Carousel or onboarding:
<Pagination count={3} page={page} onPageChange={setPage} />

// A long list split into pages:
<Pagination variant="numbered" count={20} page={page} onPageChange={setPage} />
```

Pages count from 1. Numbered shows the first and the last page, three pages around the current one and "..." for the
gaps, as Figma's variants do. Prefer scrolling where the content allows it: paging is rare on mobile.

**Do:** Use Dots for a carousel or onboarding and Numbered for a list split into pages.

**Don't:** Page content that could scroll; prefer scrolling on mobile.

SwiftUI (`AppetitePagination`):

```swift
AppetitePagination(.numbered, count: 8, page: $page)
```

Jetpack Compose (`AppetitePagination`):

```kotlin
var page by remember { mutableIntStateOf(4) }
AppetitePagination(count = 8, page = page, style = PaginationStyle.Numbered, onPageChange = { page = it })
```

Flutter (`Pagination`):

```dart
int page = 4;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) =>
      Pagination(count: 8, page: page, style: PaginationStyle.numbered, onPageChange: (int p) => setState(() => page = p)),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `variant` | 'dots' \| 'numbered' | "dots" | Figma Style. Default "dots", Figma's default. |
| `count` (required) | number |  | How many pages there are. |
| `page` (required) | number |  | The current page, 1 to count. Figma's Active variant follows it. |
| `onPageChange` | (page: number) => void |  | Called with the page to go to (an arrow, a number, or an adjust gesture on the dots). Without it nothing is pressable. |
| `previousLabel` | string | "Previous page" | Numbered: what screen readers call the previous arrow. Default "Previous page". |
| `nextLabel` | string | "Next page" | Numbered: what screen readers call the next arrow. Default "Next page". |
| `accessibilityLabel` | string | "Page {page} of {count}" | Dots: read by screen readers. Default "Page {page} of {count}". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Pagination 4115:210 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Style` Dots, Numbered | `variant` ('dots' default, as in Figma) |
| `Active` First, Center, Last | derived from `page` and `count` |
| _Dot `Active` | derived: the dot of `page` |
| _Page `State` Active, Default, Pressed, Disabled | Active: the current page; Pressed: runtime; Disabled: the "..." gap |
| _Chevron `Disabled` | derived: previous on the first page, next on the last |
| none in Figma | `count`, `page`, `onPageChange`, `previousLabel`, `nextLabel`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material (the Figma component has no platform values). Dots: the current dot is 8 pt in
brand/base, the others 5 pt in state/faded/base-500. Numbered: 36 pt pages and arrows; the current page is a brand/base
circle, a pressed page fills with bg/weak-50. On iOS a pressed page or arrow scales down slightly. The hit areas grow to
44 pt (iOS) or 48 dp (Android) without changing the layout. The arrows mirror in a right-to-left layout.

## Accessibility

Dots is one adjustable element read as "Page 2 of 5": with `onPageChange`, swiping up or down with
VoiceOver (or TalkBack's adjust actions) moves the page. Numbered pages are buttons named by their number, the current
one selected; the arrows are buttons named by `previousLabel` and `nextLabel` (default
"Previous page", "Next page"), disabled at the ends. Pass your own labels to localize them.
