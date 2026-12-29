<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# ScrollEdge (`ScrollEdge`)

Figma: ScrollEdge `18469:1087`. Source: `src/components/ScrollEdge.tsx`.
`import { ScrollEdge } from '@appetite-ui/react-native';`

ScrollEdge blurs and fades the content that scrolls under a bar or past the edge of a scrolling row.

## Figma property → prop

Position → `position` ('bottom' default); the Surface fill swap (description: bg/white-0, bg/weak-50, bg/grouped-canvas) → `surface` ('white-0' default); **not in Figma:** `style`, `testID`; places itself absolute along its side of the parent (Bottom 102, Top 120, Right and Left 40 thick); decorative, hidden from assistive technology and touches

## Usage

```tsx
import { ScrollEdge } from '@appetite-ui/react-native';

<View style={{ flex: 1 }}>
<ScrollView>{rows}</ScrollView>
<ScrollEdge position="bottom" />
<Navigation items={tabs} />
</View>
```

Use Bottom behind a tab bar, composer or floating actions, Top under the status bar when the screen has no top bar of its own,
and Right or Left at the end of a horizontal row of chips, cards or board columns. It places itself absolute along that
side of its parent (Bottom 102 pt, Top 120 pt, Right and Left 40 pt) and stretches along it. Set `surface` to the canvas
behind the content.

**Do:** Put it over the bottom of a scrolling list behind a tab bar or composer, or at the end of a horizontal row, with the surface of the canvas behind the content.

**Don't:** Use it as a divider or a shadow under a bar; it fades content, it does not separate surfaces.

SwiftUI (`AppetiteScrollEdge`):

```swift
ScrollView {
    Text("Recent orders")
}
.frame(height: 240)
.overlay(alignment: .bottom) { AppetiteScrollEdge(position: .bottom) }
```

Jetpack Compose (`AppetiteScrollEdge`):

```kotlin
Box(Modifier.height(240.dp)) {
    Column(Modifier.verticalScroll(rememberScrollState())) { BasicText("Recent orders") }
    AppetiteScrollEdge(Modifier.align(Alignment.BottomCenter))
}
```

Flutter (`ScrollEdge`):

```dart
SizedBox(
height: 240,
child: Stack(
    children: <Widget>[
      ListView(children: const <Widget>[Text('Recent orders')]),
      const Positioned(left: 0, right: 0, bottom: 0, child: ScrollEdge()),
    ],
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `position` | 'bottom' \| 'top' \| 'right' \| 'left' | "bottom" | Figma Position: the edge of the parent it sits on. Default "bottom" (Figma's default). |
| `surface` | 'white-0' \| 'weak-50' \| 'grouped-canvas' | "white-0" | The Surface fill: the canvas behind the content, bg/white-0, bg/weak-50 or bg/grouped-canvas. Default "white-0". |
| `style` | StyleProp<ViewStyle> |  | Layout: overrides the absolute placement or the thickness (Bottom 102, Top 120, Right and Left 40). |
| `testID` | string |  |  |

## Figma mapping

Every property of Scroll Edge 18469:1087 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| Position (Bottom, Top, Right, Left) | `position` ('bottom' default) |
| Surface fill swap (bg/white-0, bg/weak-50, bg/grouped-canvas) | `surface` ('white-0' default) |
| none in Figma | `style`, `testID` |

## Platform

The same on iOS and Material. The blur ramps from 0 at the inner edge to 12 pt at the outer edge (effect styles
backdropBlur/edge*); React Native draws it as six bands of expo-blur, each at the radius of its middle. On Android it blurs
only content inside a BlurTarget; without one the fade alone is drawn. The fade tops out at 85 percent (Top: 60 percent at
the top edge).

## Accessibility

Decorative: hidden from VoiceOver and TalkBack and from touches, so the content under it stays reachable.
