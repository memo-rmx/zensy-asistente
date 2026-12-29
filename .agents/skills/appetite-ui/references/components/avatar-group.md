<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Avatar group (`AvatarGroup`)

Figma: Avatar group `62:10241`. Source: `src/components/AvatarGroup.tsx`.
`import { AvatarGroup } from '@appetite-ui/react-native';`

Avatar group shows who shares a context, such as the members of a chat or the people editing a file, in one compact row.

## Figma property → prop

Size → `size` ('lg' default: avatars xl 40 pt, md: lg 32, xs: base 24); the nested Avatars → `avatars` (each an Avatar's content: `source` + `accessibilityLabel`, `type: 'symbol'`, or `type: 'acronym'` + `name`, with `tone`); the counter text → derived: "+N" with N = (`total` ?? avatars.length) - shown, left out at 0; **not in Figma:** `max` (cap, Figma's description says hide the avatars past it), `total`; also `accessibilityLabel` (default: the shown labels and the counter), `style`, `testID`. **Native** (SwiftUI `AppetiteAvatarGroup`, Compose `AppetiteAvatarGroup`, Flutter `AvatarGroup`): `avatars` as `AppetiteAvatarGroupItem(.photo(image) / .symbol(tone:) / .acronym(name:tone:), accessibilityLabel:)`, `AvatarGroupItem(AvatarContent..., contentDescription)`, `AvatarGroupItem.photo / .symbol / .acronym`; Size → `size` (`.lg` / `AvatarGroupSize.Lg` / `AvatarGroupSize.lg` default); `max`, `total`, label (`accessibilityLabel` / `contentDescription` / `semanticLabel`)

## Usage

```tsx
import { AvatarGroup } from '@appetite-ui/react-native';

<AvatarGroup
size="md"
max={5}
avatars={members.map((m) => ({ source: { uri: m.photo }, accessibilityLabel: m.name }))}
/>

// The app knows 120 members but loaded three photos:
<AvatarGroup avatars={firstThree} total={120} accessibilityLabel="Maren, Kai, Priya and 117 others" />
```

Cap it at about five avatars on a phone with `max`; the rest count in the "+N" counter. The counter is left out when nobody
is hidden. Each avatar takes an Avatar's content (photo, symbol or acronym); the group sets the size and the white ring.

**Do:** Show who shares a context, capped at about five avatars on a phone with the rest in the counter.

**Don't:** Use it as a list of people to tap; each person needs a List row.

SwiftUI (`AppetiteAvatarGroup`):

```swift
AppetiteAvatarGroup([
    AppetiteAvatarGroupItem(.acronym(name: "Jana Novak")),
    AppetiteAvatarGroupItem(.acronym(name: "Petr Svoboda", tone: .sky)),
    AppetiteAvatarGroupItem(.symbol(), accessibilityLabel: "Guest"),
], size: .md, total: 12)
```

Jetpack Compose (`AppetiteAvatarGroup`):

```kotlin
AppetiteAvatarGroup(
    listOf(
        AvatarGroupItem(AvatarContent.Acronym("Jana Novak")),
        AvatarGroupItem(AvatarContent.Acronym("Petr Svoboda", AvatarTone.Sky)),
        AvatarGroupItem(AvatarContent.Symbol(), contentDescription = "Guest"),
    ),
    size = AvatarGroupSize.Md,
    total = 12,
)
```

Flutter (`AvatarGroup`):

```dart
const AvatarGroup(
avatars: <AvatarGroupItem>[
    AvatarGroupItem.acronym(name: 'Jana Novak'),
    AvatarGroupItem.acronym(name: 'Petr Svoboda', tone: AvatarTone.sky),
    AvatarGroupItem.symbol(semanticLabel: 'Guest'),
],
size: AvatarGroupSize.md,
total: 12,
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `size` | 'xs' \| 'md' \| 'lg' | "lg" | Figma Size: xs (24 pt avatars), md (32), lg (40). Default "lg". |
| `avatars` (required) | readonly AvatarGroupItem[] |  | The people, first drawn first (each next one overlaps the one before). Figma's nested Avatar instances. |
| `max` | number |  | Shows at most this many avatars; the rest count in "+N". Not a Figma property (its description: about five on a phone). Default: all. |
| `total` | number | avatars | How many people the group stands for, when it is more than `avatars` holds. Default avatars.length. |
| `accessibilityLabel` | string |  | Read by screen readers. Default: the shown avatars' labels and the counter, joined with commas. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Avatar group 62:10241 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` xs, md, lg | `size` ('lg' default, as in Figma): avatars 24, 32, 40 pt overlapping by 4, 6, 8 pt |
| nested Avatar instances | `avatars`: each an Avatar's content (`source`, `type: 'symbol'` or `type: 'acronym'` with `name`, `tone`) |
| counter text "+5" | derived: "+N", N = `total` (default the number of avatars) minus the avatars shown |
| none in Figma | `max` (Figma's description: hide the avatars past a cap), `total`, `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material (the Figma component has no platform values). Every avatar sits in a white ring
(border/white-0, 1 pt at xs and 2 pt at md and lg) with the dropShadow/xs shadow; the counter is a bg/soft-100 circle
with a 1 pt ring and the count in text/soft-500. Later avatars overlap earlier ones; in a right-to-left layout the row
runs from the right. Native mode of the Platform Bridge changes nothing. Not interactive, so it has no touch target.

## Accessibility

One image element. Its label lists the shown people and the counter ("Erik Holmberg, Leila Okonkwo, +5"); pass
`accessibilityLabel` to say it in your own words and to localize it. The count in the circle does not grow
with the system text size, like an Avatar's initials.
