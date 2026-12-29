<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# MotionConfetti (`MotionConfetti`)

Figma: MotionConfetti `18389:1936`. Source: `src/components/MotionConfetti.tsx`.
`import { MotionConfetti } from '@appetite-ui/react-native';`

MotionConfetti bursts 28 pieces outward once, then lets them drift down and fade.

## Figma property → prop

the pieces are fixed (Figma's positions, rotations, colors and keyframes); **not in Figma:** `animated` (true default: plays once on mount; false draws the static frame), `onFinish`, `style`, `testID`; decorative, hidden from assistive technology; motion M47

## Usage

```tsx
import { MotionConfetti } from '@appetite-ui/react-native';

{goalClosed && <MotionConfetti key={goalId} style={{ position: 'absolute', alignSelf: 'center' }} />}
```

Use it once per milestone (a closed goal, a streak, a completed payment) and center its 240 pt box on the element that
earned it. It plays when mounted: it waits 0.5 s, bursts outward in 0.55 s, then drifts down and fades by 1.9 s.

**Do:** Play it once per milestone, centered on the element that earned it.

**Don't:** Loop it or play it for routine success; announce the milestone in text too.

SwiftUI (`AppetiteMotionConfetti`):

```swift
if celebrate {
    AppetiteMotionConfetti { celebrate = false }
}
```

Jetpack Compose (`AppetiteMotionConfetti`):

```kotlin
var celebrate by remember { mutableStateOf(true) }
if (celebrate) AppetiteMotionConfetti(onFinish = { celebrate = false })
```

Flutter (`MotionConfetti`):

```dart
bool celebrate = true;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) =>
      celebrate ? MotionConfetti(onFinish: () => setState(() => celebrate = false)) : const SizedBox.shrink(),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `animated` | boolean | true | Plays the burst once when mounted (remount, for example with a new `key`, to play it again). false draws the static frame. Default true. |
| `onFinish` | () => void |  | Called when the burst has faded out (after 1.9 s). |
| `style` | StyleProp<ViewStyle> |  | Layout only (position it centered on the element that earned it). |
| `testID` | string |  |  |

## Figma mapping

Every property of Motion / Confetti 18389:1936 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| none (one component; 28 Dot and Strip pieces with fixed positions, rotations, colors and keyframes) | drawn as in Figma |
| none in Figma | `animated` (true default; false draws the static frame), `onFinish`, `style`, `testID` |

## Platform

The same on iOS and Material. Pieces are brand/base and the state success, warning, feature and information colors. The
burst uses cubic-bezier(0.22, 1, 0.36, 1), the drift motion/easing/accelerate (motion M47). With Reduce Motion on, the
pieces do not travel or turn: they appear at their burst positions and fade out on the same timeline.

## Accessibility

Decorative: hidden from VoiceOver and TalkBack and from touches. Announce the milestone itself in the element that earned
it (for example with a toast), never only through the confetti.
