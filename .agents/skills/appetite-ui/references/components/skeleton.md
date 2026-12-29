<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Skeleton (`Skeleton`)

Figma: Skeleton `10057:83`. Source: `src/components/Skeleton.tsx`.
`import { Skeleton } from '@appetite-ui/react-native';`

Skeleton holds the shape of content that is still loading, so the page does not jump when data arrives.

## Figma property → prop

Type → `type` ('block' default, 'circle', 'line'); Pulse{1, 2} → animation frames, not a prop (code follows Motion / Skeleton `16409:813`: opacity 100 % → 40 % → 100 % on motion/skeleton/pulse, 480 ms each way, linear; still on Pulse 1 when `animated` is false or Reduce Motion is on); Figma sizes 200 x 120, 40 x 40, 200 x 12 → `width?`, `height?` (points or percent); also `animated` (default true), `accessibilityLabel` (hidden from screen readers unless given), `style`, `testID`

## Usage

```tsx
import { Skeleton } from '@appetite-ui/react-native';

// A loading row: a circle and two lines, like Figma's _Skeleton List Row.
<View style={{ flexDirection: 'row', gap: 16, padding: 16 }}>
<Skeleton type="circle" />
<View style={{ flex: 1, gap: 8 }}>
    <Skeleton type="line" width="100%" accessibilityLabel="Loading messages" />
    <Skeleton type="line" width={120} />
</View>
</View>
```

**Do:** Hold the shape of content while it loads, close to its real size.

**Don't:** Leave it on screen after a failed load; show an Empty State.

SwiftUI (`AppetiteSkeleton`):

```swift
AppetiteSkeleton(.line, accessibilityLabel: "Loading recipes")
```

Jetpack Compose (`AppetiteSkeleton`):

```kotlin
AppetiteSkeleton(type = SkeletonType.Line, accessibilityLabel = "Loading recipes")
```

Flutter (`Skeleton`):

```dart
const Skeleton(type: SkeletonType.line, accessibilityLabel: 'Loading recipes')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'block' \| 'circle' \| 'line' | "block" | Figma Type. Default "block" (the Figma default). |
| `width` | SkeletonSize |  | Overrides the Figma width (Block 200, Circle 40, Line 200). Points or a percentage of the parent. A circle given only one of width and height uses it for both, so it stays a circle. |
| `height` | SkeletonSize |  | Overrides the Figma height (Block 120, Circle 40, Line 12). A circle given only one of width and height uses it for both. |
| `animated` | boolean | true | Whether the pulse runs (Motion / Skeleton: opacity 100 % to 40 % and back, motion/skeleton/pulse). Default true. false draws the still Pulse=1 frame, which is what the parity screenshots compare. The pulse also stays still when the system setting Reduce Motion is on. |
| `accessibilityLabel` | string |  | Skeletons are hidden from screen readers by default. Pass a label (for example "Loading comments") to expose this one skeleton as a busy progress element; label one skeleton per loading area, not all. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf: 'stretch', flex). The fill comes from the component. |
| `testID` | string |  |  |

## Figma mapping

Every property of Skeleton 10057:83 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Block \| Circle \| Line (default Block) | `type` 'block' \| 'circle' \| 'line' (default 'block') |
| `Pulse` 1 \| 2 | animation frames, not a prop: the component animates between them (see Motion). `animated` false draws Pulse 1 |
| Size 200 x 120, 40 x 40, 200 x 12 | `width` and `height` override it |

Figma's sizes are Block 200 x 120 (radius lg, 12), Circle 40 x 40 and Line 200 x 12 (radius full). Pass `width` or `height` in points, or a percentage such as "100%" where Figma uses Fill sizing. A circle given only one of the two uses it for both, so it stays a circle. `animated` is not a Figma property: it exists so screenshots and tests can show the still Pulse 1 frame.

## Motion

Motion / Skeleton: opacity 100 % to 40 % and back, motion/skeleton/pulse, 480 ms each way, linear.

The skeleton (fill `bg/sub-200`, the Pulse 1 frame) fades from 100 % to 40 % opacity in 480 ms and back in another 480 ms, for as long as it is mounted, as Figma's Motion / Skeleton board (16409:813) draws it. Duration and easing come from the `motion/skeleton/pulse` tokens (480 ms, linear), which is what the Figma component description names; 40 % is the board's keyframe. The Skeleton set's Pulse 1 / Pulse 2 frames still swap two fill tokens; Motion / Skeleton wins (decided 20 Nov 2026) and the set is proposed to match in 2.7. In React Native the opacity runs on the native driver and keeps moving while the JavaScript thread is busy. With the system setting Reduce Motion on, the skeleton stays still at full opacity.

## Platform

The same on iOS and Material, as in the Figma component, which has no platform values.

## Accessibility

A placeholder carries no content, so a skeleton is hidden from screen readers by default: a screen with five of them would otherwise read five empty elements. Pass `accessibilityLabel` to one skeleton per loading area (for example "Loading messages") and it is announced once, with role progressbar and the busy state. A skeleton is not interactive, so the 44 pt and 48 dp hit area does not apply. Show a skeleton for about ten seconds at most, then switch to an error state, as the Figma component description says.
