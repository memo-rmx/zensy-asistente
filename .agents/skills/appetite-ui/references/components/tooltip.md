<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Tooltip (`Tooltip`)

Figma: Tooltip `179:8736`. Source: `src/components/Tooltip.tsx`.
`import { Tooltip } from '@appetite-ui/react-native';`

Tooltip is a short hint next to an element. Open shows the bubble, Position picks the side, Size picks the info icon, the same three axes as the Figma component.

## Figma property → prop

Open → `open` (default false, controlled); Position → `position` ('top' default, 'left', 'right', 'bottom'); Size → `size` ('md' default, 'sm'; the info icon anchor 24 / 16 pt); Anchor (info icon instance) → default anchor, replaced by `children`; nested _Tooltip Headline + text → `text` (required); nested Supporting Text + Message → `supportingText`; anchor press → `onPress` (default icon); also `accessibilityLabel`, `style`, `testID`

## Usage

Open is yours to control. Position defaults to top, Size to md and Open to false, like the Figma component.

```tsx
import { useState } from 'react';
import { Tooltip } from '@appetite-ui/react-native';

// The Figma anchor: an info icon. Press it to raise the bubble.
const [open, setOpen] = useState(false);
<Tooltip
text="Saved to your library"
supportingText="Find it under Library"
open={open}
onPress={() => setOpen(!open)}
position="bottom"
size="sm"
/>

// Your own anchor: any element. Drive open from its press or focus.
<Tooltip text="Transfers are instant" open={open}>
<Button text="Send" onPress={() => setOpen(!open)} />
</Tooltip>
```

Figma has no text property on Tooltip (the sample reads "Saved to your library" and "Find it under Library"), so the strings are code props. `text` is the Headline line, `supportingText` the optional second line. Figma raises the bubble on tap or focus; code leaves that to you, because only the app knows when a hint should go away (another tap, a timer, a blur).

**With Text Input and Text Area.** Both show Figma's tooltip icon (info, 16 pt) and call `onTooltipPress` when it is pressed. The icon belongs to the field, so wrap the field in a Tooltip and flip `open` from that callback:

```tsx
const [open, setOpen] = useState(false);

<Tooltip
text="Why we ask"
supportingText="We only use your email to send receipts."
open={open}
position="top"
style={{ alignSelf: 'stretch' }}
>
<TextInput
    label="Email"
    tooltip="Why we ask"
    onTooltipPress={() => setOpen(!open)}
    value={email}
    onChangeText={setEmail}
/>
</Tooltip>
```

The bubble centers on the whole field and its pointer aims at the top edge, not at the icon, because the field draws the icon itself. The same wrapper works for Text Area.

**Do:** Explain a term or a value in one short sentence.

**Don't:** Hide information the user needs to finish the task in it.

SwiftUI (`AppetiteTooltip`):

```swift
AppetiteTooltip("Copy link", open: true) {
    AppetiteButton(icon: .glyph(.share2), accessibilityLabel: "Share")
}
```

Jetpack Compose (`AppetiteTooltip`):

```kotlin
AppetiteTooltip(text = "Copy link", open = true) {
    AppetiteButton(iconOnly = true, icon = AppetiteIconSlot.Named("share-2"), accessibilityLabel = "Share", onPress = { sharePhoto() })
}
```

Flutter (`AppetiteTooltip`):

```dart
const AppetiteTooltip(text: 'Copy link', open: true,
    anchor: Button.iconOnly(icon: AppetiteIconSlot.name('share-2'), accessibilityLabel: 'Share', onPress: sharePhoto))
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `children` | undefined \| ReactNode |  | No children: the anchor is Figma's info icon. / The anchor, replacing the info icon: the bubble is centered on it. Wrap your own Pressable around the element and drive `open` from its press or focus. The wrapper hugs the anchor; pass style={{ alignSelf: 'stretch' }} for a full width one. |
| `onPress` | () => void \| undefined |  | Called when the info icon is pressed (set `open` here). Without it the icon is decorative. The hit area grows to the platform minimum (44 pt iOS, 48 dp Android) around the 24 or 16 pt icon. |
| `accessibilityLabel` | string \| undefined |  | Label of the info button. Defaults to the tooltip's own text (headline and supporting text). |
| `text` (required) | string |  | The Headline line of the bubble (Figma nested _Tooltip: Headline boolean + its text, xs/emphasized text/white-0). Figma has no text property on Tooltip, so this is a code prop. Required. |
| `supportingText` | string |  | The second line (Figma nested _Tooltip: Supporting Text boolean + Message text, xs/default text/disabled-400, wraps at 343 pt). Omit it for a one line tooltip. |
| `open` | boolean | false | Figma Open. Controlled by the app: true shows the bubble and darkens the info icon. Default false. |
| `position` | 'top' \| 'left' \| 'right' \| 'bottom' | "top" | Figma Position. Default "top". |
| `size` | 'md' \| 'sm' | "md" | Figma Size: 24 pt (md) or 16 pt (sm) info icon. Only applies to the default anchor. Default "md". |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf, zIndex so the bubble draws over later siblings). |
| `testID` | string |  |  |

## Figma mapping

Every property of Tooltip 179:8736 and of its nested _Tooltip 179:8707, and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Open` True \| False (default False) | `open` (default false) |
| `Position` Top \| Left \| Right \| Bottom (default Top) | `position` 'top' \| 'left' \| 'right' \| 'bottom' (default 'top') |
| `Size` md \| sm (default md) | `size` 'md' \| 'sm' (default 'md'): the info icon, 24 pt or 16 pt |
| Anchor: the `info` icon instance | default anchor; `children` replaces it |
| _Tooltip `Headline` + its text | `text` (required) |
| _Tooltip `Supporting Text` + its text | `supportingText` |
| (tap or focus on the anchor) | `onPress` on the info icon; your own press or focus handler on a custom anchor |

Figma shows both lines in every variant. Code shows the second line only when `supportingText` is passed. The bubble is the same at both sizes; Size changes only the info icon (24 pt with a 2 pt stroke, 16 pt with a 1.5 pt stroke). The gap between anchor and pointer is 8 pt (`spacing/2`).

## Limits

No portal, by decision: the bubble is an absolutely positioned child of the anchor.

| Limit | What to do |
| --- | --- |
| The bubble is not kept on screen. It centers on the anchor and can run past a screen edge. | Pick `position` so there is room. The sample text needs 146 pt (73 pt each side of the anchor) for top and bottom and 162 pt beside the anchor for left and right; the longest bubble, 367 pt, needs 184 pt each side or 383 pt beside the anchor. |
| An ancestor with overflow hidden clips it, and every scroll view does. | Keep the anchor away from the scroll edge, or render the Tooltip above the scroll view. |
| It draws under later siblings. | Give the Tooltip a `style` with `zIndex: 1`. |
| The bubble is at most 367 pt wide (343 pt of text, Figma's limit on the Message line, plus 24 pt of padding). | Longer text wraps. |
| It never receives touches. | Dismiss from the anchor or from your own tap-outside handler. |

## Platform

Figma's Platform mode changes no value of this component, so the bubble is the same on iOS and Material.

| | ios | material |
| --- | --- | --- |
| Bubble, pointer, text | the same | the same |
| Hit area of the info icon (with `onPress`) | 44 pt (`platform/min-touch-target`) | 48 dp |

`Platform behaviour.` The info button (when it has `onPress`) has no Pressed variant: on an Android device with convention `material` it draws a borderless native ripple of fg/sub-700 at M3's pressed opacity (10 %), as wide as the minimum touch target; iOS shows nothing.

## Accessibility

With `onPress` the info icon is a button: role button, label from `accessibilityLabel` or, by default, the tooltip's own text, and `expanded` reports `open`. The icon is 24 pt or 16 pt; hitSlop grows the touch area to the platform minimum without changing the visual. The button already speaks the whole tooltip, so the bubble is hidden from screen readers then. Without `onPress`, or with your own anchor, the bubble is the one place the text lives: it is a text element with a polite live region, so an open bubble is announced on Android and can be reached by swiping on iOS. A custom anchor sets its own role and label.
