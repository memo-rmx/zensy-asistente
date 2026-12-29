<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Accordion (`Accordion`)

Figma: Accordion `123:1471`. Source: `src/components/Accordion.tsx`.
`import { Accordion } from '@appetite-ui/react-native';`

Accordion keeps secondary details one tap away, such as FAQ answers or order notes.

## Figma property → prop

State Active → `expanded` + `onExpandedChange` (or uncontrolled `defaultExpanded`); State Pressed → runtime (press; an open row keeps Active and adds the pressed layer, 2.7 S4); Icon + Icon Swap → `icon` (shown when set; Figma shows circle-question-mark); Title → `title`; Description → `description`; also `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { Accordion } from '@appetite-ui/react-native';

const [open, setOpen] = useState(false);

<Accordion
title="When will my order arrive?"
description="Most orders arrive within 30 minutes."
icon="circle-question-mark"
expanded={open}
onExpandedChange={setOpen}
/>
```

Leave out `expanded` to let the row keep its own state (`defaultExpanded` sets where it starts). For one open row at a
time, keep the open key in the parent and pass `expanded` to each row.

**Do:** Group related questions or details whose title alone tells the reader whether to open them.

**Don't:** Hide content everyone needs, such as a price or an error, inside a collapsed row.

SwiftUI (`AppetiteAccordion`):

```swift
AppetiteAccordion(title: "When will my order arrive?", description: "Most orders arrive within 30 minutes.",
                  icon: .glyph(.circleQuestionMark), isExpanded: $open)
```

Jetpack Compose (`AppetiteAccordion`):

```kotlin
AppetiteAccordion(
    "When will my order arrive?",
    description = "Most orders arrive within 30 minutes.",
    icon = AppetiteIconSlot.Named("circle-question-mark"),
    expanded = open,
    onExpandedChange = { open = it },
)
```

Flutter (`Accordion`):

```dart
Accordion(
title: 'When will my order arrive?',
description: 'Most orders arrive within 30 minutes.',
icon: const AppetiteIconSlot.name('circle-question-mark'),
expanded: open,
onExpandedChange: (bool v) => open = v,
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title. |
| `description` | string |  | Figma Description: shown when expanded (Figma State=Active). |
| `icon` | IconSlot |  | Figma Icon + Icon Swap: a leading icon name or element (Figma shows "circle-question-mark"). Shown when set. |
| `expanded` | boolean |  | Figma State=Active. Controlled when set; pair it with `onExpandedChange`. |
| `defaultExpanded` | boolean | false | Start expanded when uncontrolled. Default false. |
| `onExpandedChange` | (expanded: boolean) => void |  | Called with the new value when the header is pressed. |
| `accessibilityLabel` | string |  | Overrides the spoken label of the header. Default: the title. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). The row fills its parent's width. |
| `testID` | string |  |  |

## Figma mapping

Every property of Accordion 123:1471 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Active | `expanded` + `onExpandedChange`, or `defaultExpanded` |
| `State` Default, Pressed | runtime: the row at rest and while pressed |
| `Icon` + `Icon Swap` | `icon` (shown when set; Figma shows circle-question-mark) |
| `Title`, `Description` | `title`, `description` |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same row on iOS and Material, as in the Figma component: at rest bg/white-0 with a border/soft-100 stroke and
dropShadow/xs; pressed and open bg/weak-50 with no stroke or shadow. Radius 24, padding 16. The row fills its
parent's width, is at least 56 pt tall, and mirrors in right to left. Title and description wrap at large text sizes.

## Motion

Opening turns the chevron from down to up and fades the description in; closing turns it back and removes the
description at once (docs/motion.md M45: motion/duration/base and motion/easing/decelerate, standing in for Figma's
ease out 200 ms). Both can be interrupted. The press fill crossfades (M16). With Reduce Motion on, the chevron flips
at once and the fade stays.

## Accessibility

The header is one button labelled with the title and announced as expanded or collapsed. When open, the description
is read as part of it. State is never color alone: the chevron points up when open.
