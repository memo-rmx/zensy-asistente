<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# BrandBackdrop (`BrandBackdrop`)

Figma: BrandBackdrop `18478:951`. Source: `src/components/BrandBackdrop.tsx`.
`import { BrandBackdrop } from '@appetite-ui/react-native';`

BrandBackdrop is the brand field behind a balance, a hero number or quick actions at the top of a screen.

## Figma property → prop

the Depth shade and ring Pattern are fixed (Figma's stops, rings and offsets); **not in Figma:** `style` (height, default 558; full width), `testID`; decorative, hidden from assistive technology and touches

## Usage

```tsx
import { BrandBackdrop } from '@appetite-ui/react-native';

<View style={{ flex: 1 }}>
<BrandBackdrop style={{ position: 'absolute', top: 0, left: 0, right: 0 }} />
{hero}
<View style={sheetWithRoundedTopCorners}>{content}</View>
</View>
```

Place it absolute at the top, full width, and let the content below sit on a sheet with rounded top corners, so it never
fades into the canvas. It is 558 pt high as in Figma; set `height` in `style` for another height. The ring pattern stays
anchored to the top-right corner at any size.

**Do:** Place it absolute at the top, full width, and put the content below on a sheet with rounded top corners.

**Don't:** Put long text straight on it; long text belongs on the sheet.

SwiftUI (`AppetiteBrandBackdrop`):

```swift
ZStack(alignment: .top) {
    AppetiteBrandBackdrop(height: 320)
    Text("$2,480.00")
}
```

Jetpack Compose (`AppetiteBrandBackdrop`):

```kotlin
Box {
    AppetiteBrandBackdrop(height = 320.dp)
    BasicText("$2,480.00")
}
```

Flutter (`BrandBackdrop`):

```dart
const Stack(
children: <Widget>[
    BrandBackdrop(height: 320),
    Text(r'$2,480.00'),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `style` | StyleProp<ViewStyle> |  | Layout: position it absolute at the top, full width; set `height` to change Figma's 558. |
| `testID` | string |  |  |

## Figma mapping

Every property of Brand Backdrop 18478:951 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| none (one component; fill brand/base, Depth shade and ring Pattern) | drawn as in Figma |
| none in Figma | `style`, `testID` |

## Platform

The same on iOS and Material (a custom header background, no native equivalent). brand/base with a Depth layer,
static/static-black-alpha-40 under a vertical fade from 35 percent down, so it deepens toward the sheet in Light and
Dark and follows a rebrand. Rings static/static-white-0 at 14 percent.

## Accessibility

Decorative: hidden from VoiceOver and TalkBack and from touches. The texts and actions on it carry the meaning.
