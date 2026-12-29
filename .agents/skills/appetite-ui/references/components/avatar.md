<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Avatar (`Avatar`)

Figma: Avatar `61:1218`. Source: `src/components/Avatar.tsx`.
`import { Avatar } from '@appetite-ui/react-native';`

Avatar shows who did what: a profile, a chat, an activity. Pick photo, symbol or initials, a size, and optionally pin a status to a corner.

## Figma property → prop

Type → `type` ('photo' default, 'symbol', 'acronym'); Size → `size` ('6xl' default ... 'sm', 9 sizes); Avatar{12 sample people} → content: `source` (photo), `name` (acronym initials), `tone` (the people's color pairs: gray, yellow, blue, sky, purple, red; default blue); Top Status + nested Type → `topStatus` ('verified', 'add', 'check', 'delete'); Bottom Status + nested Type → `bottomStatus` (online, offline, busy, away, comment, mention, assigned, completed, due, add); `accessibilityLabel` required for photo and symbol; also `style`, `testID`. **Native** (SwiftUI `AppetiteAvatar`, Flutter `Avatar` exported as `AppetiteAvatar`, Compose `AppetiteAvatar`): Type → the content value (SwiftUI `AppetiteAvatarContent` `.photo(Image)`, `.symbol(tone:)`, `.acronym(name:tone:)`; Flutter `Avatar.photo(image:)`, `Avatar.symbol()`, `Avatar.acronym(name:)`; Compose `AvatarContent.Photo(ImageBitmap)`, `Symbol(tone)`, `Acronym(name, tone)`); Size → `size` (`.xl6` / `AvatarSize.xl6` / `AvatarSize.Xl6` default ... `sm`); sample person → `tone` (blue default) and the name; Top Status → `topStatus`; Bottom Status → `bottomStatus`; also `accessibilityLabel` (Flutter `semanticLabel`, Compose `contentDescription`; required for photo and symbol) and Compose `modifier`

## Usage

Size defaults to 6xl, like the Figma component.

```tsx
import { Avatar } from '@appetite-ui/react-native';

<Avatar source={{ uri: user.photoUrl }} accessibilityLabel={user.name} size="2xl" bottomStatus="online" />
<Avatar type="acronym" name="Maren Lindqvist" tone="blue" size="xl" />
<Avatar type="symbol" accessibilityLabel="Unknown person" size="lg" />
<Avatar source={photo} accessibilityLabel="Amara Diallo" topStatus="verified" />
```

**Do:** Pick the type that fits the data: photo when you have one, initials from the name, a symbol otherwise.

**Don't:** Scale it with a frame or a style; pick a Figma size.

SwiftUI (`AppetiteAvatar`):

```swift
AppetiteAvatar(.acronym(name: "Jana Novak"), size: .xl, accessibilityLabel: "Jana Novak")
```

Jetpack Compose (`AppetiteAvatar`):

```kotlin
AppetiteAvatar(AvatarContent.Acronym("Jana Novak"), size = AvatarSize.Xl, contentDescription = "Jana Novak")
```

Flutter (`AppetiteAvatar`):

```dart
const AppetiteAvatar.acronym(name: 'Jana Novak', size: AvatarSize.xl)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'photo' \| 'symbol' \| 'acronym' |  | Figma Type=Photo (the default). / Figma Type=Symbol: the generic person glyph. / Figma Type=Acronym: the person's initials. |
| `source` | ImageSourcePropType |  | The picture. Figma's twelve sample people are content, so code takes any image source. |
| `accessibilityLabel` | string |  | Required: a photo has no visible text. Usually the person's name. / Required: the symbol has no visible text. / Defaults to name. |
| `size` | '6xl' \| '5xl' \| '4xl' \| '3xl' \| '2xl' \| 'xl' \| 'lg' \| 'base' \| 'sm' | "6xl" | Figma Size. Default "6xl" (the Figma default). |
| `topStatus` | 'verified' \| 'add' \| 'delete' \| 'check' |  | Figma Top Status (boolean) with the nested "_Avatar Status - Top" Type. Leave it out for Top Status=false. A status is drawn, not announced: say it in accessibilityLabel when it matters. |
| `bottomStatus` | 'online' \| 'offline' \| 'busy' \| 'away' \| 'comment' \| 'mention' \| 'assigned' \| 'completed' \| 'due' \| 'add' |  | Figma Bottom Status (boolean) with the nested "_Avatar Status - Bottom" Type. Leave it out for Bottom Status=false. A status is drawn, not announced: say it in accessibilityLabel when it matters. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). The avatar's size comes from `size`. |
| `testID` | string |  |  |
| `tone` | 'gray' \| 'yellow' \| 'blue' \| 'sky' \| 'purple' \| 'red' | "blue" | Color pair of the sample person. Default "blue". |
| `name` | string |  | The person's full name. Initials are the first letter of the first word and of the last word ("Maren Lindqvist" gives "ML"); lg, base and sm show the first letter only, as Figma does. A one-word name gives one letter. |

## Figma mapping

Every property of Avatar 61:1218 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Photo \| Symbol \| Acronym (default Photo) | `type` 'photo' \| 'symbol' \| 'acronym' (default 'photo') |
| `Size` 6xl, 5xl, 4xl, 3xl, 2xl, xl, lg, base, sm (default 6xl) | `size` (default '6xl') |
| `Avatar` (12 sample people) | content, not a property: `source` for Photo, `name` for Acronym, `tone` for the color pair of Symbol and Acronym |
| `Top Status` (boolean) + nested `_Avatar Status - Top` Type Verified, Add, Check, Delete | `topStatus` 'verified' \| 'add' \| 'check' \| 'delete'; leave it out for false |
| `Bottom Status` (boolean) + nested `_Avatar Status - Bottom` Type Online, Offline, Busy, Away, Comment, Mention, Assigned, Completed, Due, Add | `bottomStatus` 'online' \| 'offline' \| 'busy' \| 'away' \| 'comment' \| 'mention' \| 'assigned' \| 'completed' \| 'due' \| 'add'; leave it out for false |

The twelve sample people of the Figma component are content. Photo takes any image source. Symbol and Acronym use one of six color pairs (gray, yellow, blue, sky, purple, red: the 200 and 900 steps), which Figma assigns per sample person; pass `tone` to choose, default blue (the Figma default person, Maren Lindqvist). Initials are the first letter of the first and the last word of `name`: "Maren Lindqvist" gives "ML", and lg, base and sm show the first letter only, as Figma does. Status badges scale with the avatar and sit at the corner offsets Figma stores per size. The Verified seal is drawn without its two faint drop shadows (4 % and 1 % black); every other status carries them.

## SwiftUI, Flutter and Compose

The same avatar as copy-in source in each native package. Type and its content become one value.

| Figma property | SwiftUI `AppetiteAvatar` | Flutter `Avatar` (exported as `AppetiteAvatar`) | Compose `Avatar` |
| --- | --- | --- | --- |
| `Type` Photo | `.photo(Image)` | `Avatar.photo(image: ImageProvider)` | `AvatarContent.Photo(ImageBitmap)` |
| `Type` Symbol | `.symbol(tone:)` | `Avatar.symbol(tone:)` | `AvatarContent.Symbol(tone)` |
| `Type` Acronym | `.acronym(name:tone:)` | `Avatar.acronym(name:, tone:)` | `AvatarContent.Acronym(name, tone)` |
| `Size` | `size` (.xl6 default ... .sm) | `size` (AvatarSize.xl6 default ... sm) | `size` (AvatarSize.Xl6 default ... Sm) |
| sample person | `tone` (blue default) and the name | `tone` | `tone` |
| `Top Status` | `topStatus` (verified, add, delete, check) | `topStatus` | `topStatus` |
| `Bottom Status` | `bottomStatus` (online ... add) | `bottomStatus` | `bottomStatus` |
| (screen reader) | `accessibilityLabel` (required for photo, symbol) | `semanticLabel` | `contentDescription`, `modifier` |

Not interactive. A status is drawn, not announced: say it in the label when it matters. The initials do not follow the system text size (fixed circle). Files: `packages/swiftui/components/AppetiteAvatar.swift`, `packages/flutter/lib/components/avatar.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/Avatar.kt`.

## Platform

Avatar looks the same on both conventions.

Figma binds no platform variable in Avatar, so iOS and Material draw the same circle, initials and statuses. Avatar is not interactive: it has no pressed state and no hit area. A List row or a Chip that holds an avatar owns the touch target.

## Accessibility

Role image. A photo and a symbol have no visible text, so `accessibilityLabel` is required (TypeScript enforces it), usually the person's name. An acronym uses `name` unless you set `accessibilityLabel`. Statuses are drawn, not announced: when "online" or "verified" matters, say it in `accessibilityLabel`, for example "Amara Diallo, online". The initials do not follow the system font size, because the circle has a fixed size, like the Figma frame.
