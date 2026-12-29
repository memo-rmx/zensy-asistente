<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Badge (`Badge`)

Figma: Badge `125:1750`. Source: `src/components/Badge.tsx`.
`import { Badge } from '@appetite-ui/react-native';`

Badge labels or flags something: a count, a status, an unread mark. State is a color tone, not an interaction state, the same as in the Figma component.

## Figma property → prop

State → `state` (a color tone, default 'neutral': error, neutral, information, warning, away, success, feature, verified, highlighted, stable, brand); Type → `type` ('pill' default, 'circle', 'dot'); Style → `variant` ('soft' default, 'color'); Label → `label` (required for pill and circle; none for dot); Dot → `dot` (pill only); Type dot requires `accessibilityLabel`; also `style`, `testID`. **Native** (SwiftUI `AppetiteBadge`, Flutter `Badge` exported as `AppetiteBadge`, Compose `AppetiteBadge`): Type → initializer / constructor (SwiftUI `AppetiteBadge(label:)` Pill, `(circle:)` Circle, `(dot:)` Dot; Flutter `Badge(label:)`, `Badge.circle(label:)`, `Badge.dot(semanticLabel:)`; Compose `type = BadgeType.Pill` default, `Circle`, `Dot`); State → `state` (`AppetiteBadgeState` / `BadgeState`, neutral default); Style → `variant` (soft default, color); Label → `label`; Dot → `dot` (Pill only); also `accessibilityLabel` (Flutter `semanticLabel`, Compose `contentDescription`; required for Dot) and Compose `modifier`

## Usage

State defaults to neutral, Type to pill and Style to soft, like the Figma component.

```tsx
import { Badge } from '@appetite-ui/react-native';

<Badge label="Paid" state="success" variant="color" />
<Badge label="Beta" state="feature" dot />
<Badge type="circle" label="3" state="error" variant="color" />
<Badge type="dot" state="information" accessibilityLabel="Unread" />
```

**Do:** Use it for a count, a status or an unread mark next to the thing it describes.

**Don't:** Make it tappable; a tappable token is a Chip.

SwiftUI (`AppetiteBadge`):

```swift
AppetiteBadge(label: "New", state: .success)
```

Jetpack Compose (`AppetiteBadge`):

```kotlin
AppetiteBadge(label = "New", state = BadgeState.Success)
```

Flutter (`AppetiteBadge`):

```dart
const AppetiteBadge(label: 'New', state: BadgeState.success)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'pill' \| 'circle' \| 'dot' | "pill" | Figma Type. Default "pill" (the Figma default). / Figma Type=Circle: a round badge for a short count. / Figma Type=Dot: a 6 pt dot with no label. |
| `label` | string |  | Figma Label. / Figma Label. Keep it to one or two characters: a longer label grows the circle into a capsule. |
| `dot` | boolean | false | Figma Dot (Pill only): a small dot before the label. Default false. |
| `accessibilityLabel` | string |  | Defaults to label. / Required: a dot has no visible text, so its meaning ("Unread", "Online") must be spoken. |
| `state` | 'error' \| 'neutral' \| 'information' \| 'warning' \| 'away' \| 'success' \| 'feature' \| 'verified' \| 'highlighted' \| 'stable' \| 'brand' | "neutral" | Figma State, a color tone. Default "neutral" (the Figma default). |
| `variant` | 'soft' \| 'color' | "soft" | Figma Style. Default "soft" (the Figma default). |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). Colors come from the props. |
| `testID` | string |  |  |

## Figma mapping

Every property of Badge 125:1750 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Error \| Neutral \| Information \| Warning \| Away \| Success \| Feature \| Verified \| Highlighted \| Stable | `state` 'error' \| 'neutral' \| 'information' \| 'warning' \| 'away' \| 'success' \| 'feature' \| 'verified' \| 'highlighted' \| 'stable' (default 'neutral') |
| `Type` Pill \| Circle \| Dot | `type` 'pill' \| 'circle' \| 'dot' (default 'pill') |
| `Style` Soft \| Color | `variant` 'soft' \| 'color' (default 'soft') |
| `Label` | `label` (Pill and Circle; the Dot type has no label) |
| `Dot` (Boolean, Pill only) | `dot` |

State keeps its Figma name even though it holds a color tone and not an interaction state: a Dev Mode selection maps to props by name. Figma's Label defaults to "12"; in code the label is required, because a badge without text says nothing. Figma's Dot property exists only on the Pill: the hidden 6 pt dot sits before the label and takes no space while hidden. Circle is 20 pt wide and tall in Figma; code keeps that for one or two characters and lets a longer label grow the circle into a capsule instead of clipping it. State=Error, Type=Circle, Style=Color has padding-left 0 in Figma (every other circle has 2); code centers the label like the other nineteen.

## SwiftUI, Flutter and Compose

The same badge as copy-in source in each native package. Type picks the initializer (Compose: the type parameter).

| Figma property | SwiftUI `AppetiteBadge` | Flutter `Badge` (exported as `AppetiteBadge`) | Compose `Badge` |
| --- | --- | --- | --- |
| `Type` Pill | `AppetiteBadge(label:)` (default) | `Badge(label:)` (default) | `type = BadgeType.Pill` (default) |
| `Type` Circle | `AppetiteBadge(circle:)` | `Badge.circle(label:)` | `BadgeType.Circle` |
| `Type` Dot | `AppetiteBadge(dot:)`, the spoken label | `Badge.dot(semanticLabel:)` | `BadgeType.Dot` + `contentDescription` |
| `State` | `state: AppetiteBadgeState` (default .neutral) | `state: BadgeState` (default neutral) | `state: BadgeState` (default Neutral) |
| `Style` | `variant` (.soft default, .color) | `variant` (soft default, color) | `variant` (Soft default, Color) |
| `Label` | `label` | `label` | `label` |
| `Dot` (Pill) | `dot` (default false) | `dot` (default false) | `dot` (default false) |
| (screen reader) | `accessibilityLabel` (default the label) | `semanticLabel` | `contentDescription`, `modifier` |

Not interactive. A dot has no text, so its spoken label is required. The label stops growing at 1.353 times the system text size, as in React Native. Files: `packages/swiftui/components/AppetiteBadge.swift`, `packages/flutter/lib/components/badge.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/Badge.kt`.

## Platform

Badge looks the same on both conventions.

| | ios | material |
| --- | --- | --- |
| Look | Figma Badge | Same: the Figma component has no Platform mode difference |
| Pressed, hit area | Not interactive: no pressed state, no touch target | Same |

Style=Color carries Figma's `dropShadow/xs` effect style (two shadows, 4 % and 1 % black). It is kept as a literal in the component because the token package has no effect tokens yet.

## Accessibility

Pill and Circle read as text with the label as their accessibility label; set `accessibilityLabel` to say more ("3 unread messages"). The Dot type has no visible text and carries meaning in color only, so `accessibilityLabel` is required (TypeScript enforces it) and the role is image. Badge is not interactive, so it has no pressed state and no touch target; wrap it in your own pressable if it should act.
