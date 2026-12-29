<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Section Header (`SectionHeader`)

Figma: Section Header `4441:148`. Source: `src/components/SectionHeader.tsx`.
`import { SectionHeader } from '@appetite-ui/react-native';`

Section Header sits above a carousel or a list. The title is a heading for screen readers; the link is a Link Button.

## Figma property → prop

Section Title → `title`; Link → `link` (default true); nested Button Text → `linkText` (default "See all"); link press → `onLinkPress`; **not in Figma:** `linkAccessibilityLabel` (the link's screen reader label when a screen has several "See all"); also `style`, `testID`

## Usage

`link` is true by default, as in Figma, so a Section Header shows a "See all" link even when you pass no `onLinkPress`: a link that does nothing. Pass `link={false}` for a plain title, and `onLinkPress` whenever the link is shown. The header has no horizontal padding of its own: the parent pads it (the Foodie flow's screens use 24; List rows pad 16 inside their own surface).

```tsx
import { SectionHeader } from '@appetite-ui/react-native';

<SectionHeader title="Fastest near you" onLinkPress={() => navigation.navigate('Restaurants')} />
<SectionHeader title="Order again" linkText="View all" linkAccessibilityLabel="View all orders" onLinkPress={openOrders} />
<SectionHeader title="Recommended" link={false} />
```

The header fills the width it is given, edge to edge: put it in a padded container, or pass margins through `style`.

**Do:** Title a list or carousel and link to its full view.

**Don't:** Use it as the screen title; that is Top Bar.

SwiftUI (`AppetiteSectionHeader`):

```swift
AppetiteSectionHeader(title: "Popular this week", onLinkPress: { showingAll = true })
```

Jetpack Compose (`AppetiteSectionHeader`):

```kotlin
AppetiteSectionHeader(title = "Popular this week", onLinkPress = { showAllRecipes() })
```

Flutter (`SectionHeader`):

```dart
const SectionHeader(title: 'Popular this week', onLinkPress: showAllRecipes)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Section Title. |
| `link` | boolean | true | Figma Link: shows the link on the right. Default true (the Figma default). |
| `linkText` | string | "See all" | Figma Text of the nested link Button. Default "See all" (what Figma shows). Used when `link` is true. |
| `onLinkPress` | () => void |  | Called when the link is pressed. |
| `linkAccessibilityLabel` | string |  | Screen reader label of the link (not in Figma). Default: the link text. Use it when a screen has several "See all" links ("See all restaurants"). |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). The header fills the width it is given. |
| `testID` | string |  |  |

## Figma mapping

Every property of Section Header 4441:148 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Section Title` (text) | `title` |
| `Link` (boolean, default true) | `link` (default true) |
| nested Button `Text` "See all" | `linkText` (default "See all") |
| nested Button, Brand, Link, size sm, chevron-right on the right | the library `Button`; `onLinkPress`, `linkAccessibilityLabel` (code only) |

Figma's component has one variant. Its invisible 16 pt "Space" between the title and the link is kept as a gap, so a long title shortens before it touches the link. `linkText` is the Text property of the nested Button, which Figma lets you override on an instance.

## Platform

The same on iOS and Material. The link is a library Button: Figma's Pressed fill on iOS, the state layer on Material, a hit area of 44 pt or 48 dp.

## Accessibility

The title has the header role, so a screen reader can jump between sections. The link is a button labelled by its text, so when a screen has several of them, give each its own `linkAccessibilityLabel` ("See all restaurants"), so it makes sense out of context. That prop is not in Figma.
