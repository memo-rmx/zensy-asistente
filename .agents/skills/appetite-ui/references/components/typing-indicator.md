<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Typing Indicator (`TypingIndicator`)

Figma: Typing Indicator `15563:147`. Source: `src/components/TypingIndicator.tsx`.
`import { TypingIndicator } from '@appetite-ui/react-native';`

Typing Indicator shows that someone is typing. It animates itself, so there is nothing to wire up.

## Figma property → prop

Frame{1, 2, 3, 4} → none (animation frames: the component plays Figma's prototype loop); no Figma property → `animated` (default true; false shows still Frame 1), `accessibilityLabel` (default "Typing"), `style`, `testID`

## Usage

```tsx
import { TypingIndicator } from '@appetite-ui/react-native';

{isTyping ? <TypingIndicator /> : null}

// A still image of Frame 1, for screenshots and tests
<TypingIndicator animated={false} />
```

**Do:** Show it while the other side is typing and remove it when the message arrives.

**Don't:** Use it as a general loading spinner.

SwiftUI (`AppetiteTypingIndicator`):

```swift
AppetiteTypingIndicator()
```

Jetpack Compose (`AppetiteTypingIndicator`):

```kotlin
AppetiteTypingIndicator()
```

Flutter (`TypingIndicator`):

```dart
const TypingIndicator()
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `animated` | boolean | true | Runs the Figma prototype loop (Frame 1 to 4, repeating). Set false for a still image of Frame 1, which is what screenshots and parity checks compare. The system setting Reduce Motion parks it on Frame 1 as well. Default true. |
| `accessibilityLabel` | string | "Typing" | Read by screen readers. Default "Typing"; pass your own text to localize it. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of Typing Indicator 15563:147 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Frame` 1, 2, 3, 4 | none: the four frames are the animation, which the component plays by itself |
| Prototype: after 0.1 s change to the next frame, Smart Animate, linear, 0.2 s | the loop (see Platform) |
| (no property) | `animated` false shows Frame 1 as a still image; `accessibilityLabel`, `style`, `testID` |

Figma has no Disabled, Size or Color property, so the component has none either. The dots are fg/soft-500.

## Platform

The same 40 x 14 pt indicator on iOS and Material. Each step holds the frame for 100 ms, then moves linearly to the next for 200 ms (motion/duration/base), so one cycle of the four frames takes 1.2 s. The active dot rises 3 pt and goes from 35 % to full opacity while the previous one falls back. The loop is driven natively (the native driver), not from JavaScript.

## Accessibility

Role text with the label "Typing" and the busy state while it animates; the dots are not read one by one. With Reduce Motion on in the system settings the dots stay on Frame 1, the same still image `animated={false}` draws. Pass your own `accessibilityLabel` to localize it. The component does not announce itself when it appears; if you want that, put it in your own live region. It is not interactive, so there is no hit area to size.
