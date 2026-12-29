<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# IconToggle (`IconToggle`)

Figma: IconToggle `18405:2023`. Source: `src/components/IconToggle.tsx`.
`import { IconToggle } from '@appetite-ui/react-native';`

IconToggle switches an outline icon to its filled glyph in the meaning color.

## Figma property → prop

Icon → `icon` ('heart' default); State → `checked` (On = true) + `onCheckedChange`; **not in Figma:** `accessibilityLabel` (required, no visible text), `style`, `testID`; 44 pt root, grows to 48 dp with hitSlop on Material; glyph colors crossfade on state.color (motion M48)

## Usage

```tsx
import { IconToggle } from '@appetite-ui/react-native';

<IconToggle icon="heart" checked={liked} onCheckedChange={setLiked} accessibilityLabel="Like" />
```

Heart is for like, Bookmark for save, Star for favorite and Bell for follow. Off draws the outline in fg/sub-700; On
draws the filled glyph in its meaning color.

**Do:** Use Heart for like, Bookmark for save, Star for favorite and Bell for follow, with a label that names the action.

**Don't:** Use it for a setting in a list of options; that is Toggle.

SwiftUI (`AppetiteIconToggle`):

```swift
HStack(spacing: 0) {
    AppetiteIconToggle(icon: .heart, checked: liked, accessibilityLabel: "Like") { liked = $0 }
    AppetiteIconToggle(icon: .bookmark, checked: saved, accessibilityLabel: "Save") { saved = $0 }
}
```

Jetpack Compose (`AppetiteIconToggle`):

```kotlin
var liked by remember { mutableStateOf(false) }
var saved by remember { mutableStateOf(true) }
Row {
    AppetiteIconToggle(checked = liked, onCheckedChange = { liked = it }, accessibilityLabel = "Like")
    AppetiteIconToggle(checked = saved, onCheckedChange = { saved = it }, accessibilityLabel = "Save", icon = IconToggleIcon.Bookmark)
}
```

Flutter (`IconToggle`):

```dart
bool liked = false;
bool saved = true;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => Row(
    mainAxisSize: MainAxisSize.min,
    children: <Widget>[
      IconToggle(checked: liked, accessibilityLabel: 'Like', onCheckedChange: (bool v) => setState(() => liked = v)),
      IconToggle(icon: IconToggleIcon.bookmark, checked: saved, accessibilityLabel: 'Save', onCheckedChange: (bool v) => setState(() => saved = v)),
    ],
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `icon` | 'heart' \| 'bookmark' \| 'star' \| 'bell' | "heart" | Figma Icon. Default "heart" (Figma's default). |
| `checked` (required) | boolean |  | Figma State: true = On (filled glyph in the meaning color), false = Off. Controlled. |
| `onCheckedChange` (required) | (checked: boolean) => void |  | Called with the new value when the user taps it. |
| `accessibilityLabel` (required) | string |  | Required: the control has no visible text, for example "Like" or "Save". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Icon Toggle 18405:2023 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Icon` Heart, Bookmark, Star, Bell | `icon` ('heart' default, as in Figma) |
| `State` Off, On | `checked` (On = true, controlled) + `onCheckedChange` |
| none in Figma | `accessibilityLabel` (required), `style`, `testID` |

## Platform

The same on iOS and Material: a 44 pt box with a 24 pt glyph, stroke 2. On is Heart state/error/base-500, Bookmark and Bell
brand/base, Star state/warning/base-500. The touch area grows to 48 dp on Android. A flip crossfades the glyph colors over
160 ms (motion M48, also under Reduce Motion) and plays toggle feedback.

## Accessibility

One toggle button with a checked state and the required `accessibilityLabel` ("Like", "Save"), since the icon
has no visible text. VoiceOver and TalkBack read the label and on or off.
