<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Divider (`Divider`)

Figma: Divider `4120:203`. Source: `src/components/Divider.tsx`.
`import { Divider } from '@appetite-ui/react-native';`

Divider is a hairline that separates content: across a screen, with a short label such as "or", or between items in a row.

## Figma property → prop

Style → `variant` ('horizontal', 'withLabel' or 'vertical', default 'horizontal'); Text → `text` (With Label only, default "or"; a type error on the others); also `style`, `testID`

## Usage

Style defaults to horizontal, like the Figma component.

```tsx
import { Divider } from '@appetite-ui/react-native';

<Divider />
<Divider variant="withLabel" />                       // the text defaults to "or"
<Divider variant="withLabel" text="Or continue with" />

// A vertical rule is 24 pt high, between items in a row:
<View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
<Text>Photos</Text>
<Divider variant="vertical" />
<Text>Videos</Text>
</View>
```

The horizontal and With Label styles fill the width of their parent. Figma draws them 342 pt wide; give the
parent that width, or pass `style` with a width, to match. `text` belongs to the With
Label style only: TypeScript rejects it on the other two.

**Do:** Separate groups of content, or label an alternative with a short text such as or.

**Don't:** Draw a hairline yourself with a border color and width.

SwiftUI (`AppetiteDivider`):

```swift
AppetiteDivider()
```

Jetpack Compose (`AppetiteDivider`):

```kotlin
AppetiteDivider()
```

Flutter (`AppetiteDivider`):

```dart
const AppetiteDivider()
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `variant` | 'horizontal' \| 'vertical' \| 'withLabel' | 'horizontal' | Figma Style: Horizontal (a line across the width of the parent) or Vertical (a 24 pt line for a row). Default 'horizontal'. / Figma Style=With Label: a line, the text, a line across the width of the parent. |
| `text` | undefined \| string |  | Only the With Label style has text: set variant="withLabel". / Figma Text. Default "or". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width, height). Colors come from the theme. |
| `testID` | string |  |  |

## Figma mapping

Every property of Divider 4120:203 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Style` Horizontal, With Label, Vertical | `variant` `'horizontal'` (default), `'withLabel'`, `'vertical'` |
| `Text` (With Label only, default "or") | `text`, only with `variant="withLabel"` |
| none in Figma | `style`, `testID` |

The line is 1 pt wide in `border/soft-100`; Figma stores the width on the line without a variable, so
the hairline widths 0.5 and 0.75 are not used. The label is text style `xs/default` in
`text/soft-500`, 12 pt from the lines on both sides. Figma draws the 1 pt stroke of the horizontal
line on the point above the line's position (rows 1 to 2 of its 4 pt frame, rows 7 to 8 of the 16 pt With
Label frame), and the component reproduces that pixel position.

## Platform

The same visuals on iOS and Material, as in the Figma component: the Divider has no platform values. The colors
follow the light and dark scheme through `border/soft-100` and `text/soft-500`.

## Accessibility

A divider is decorative and not interactive: no press, no state, no hit area, and no
`accessibilityLabel` to pass. The horizontal and vertical styles are hidden from screen readers
(`importantForAccessibility="no"`, `accessibilityElementsHidden`). In the With Label
style the text stays readable as ordinary text, so a screen reader says "or" between the two choices; the
lines are hidden. The rule's contrast (about 1.2 to 1 on `bg/white-0`) is below what WCAG asks for
interface boundaries, which is why it must never be the only thing that tells two groups of content apart.
