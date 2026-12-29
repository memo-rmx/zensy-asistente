<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Rich Tooltip (`RichTooltip`)

Figma: Rich Tooltip `27:12274`. Source: `src/components/RichTooltip.tsx`.
`import { RichTooltip } from '@appetite-ui/react-native';`

Rich Tooltip explains a control in more than its label can carry: a subhead, a sentence and up to two actions. Unlike Tooltip, it takes touches.

## Figma property → prop

Show subhead + Subhead text → `subhead` (leave it out for False); Supporting Text → `text`; Show actions → `actions` (one entry); Show secondary button → a second entry in `actions` ({ label, onPress }); **not in Figma:** `width` (312), `style`, `testID`; the card does not position itself

## Usage

Show it next to its anchor while it should be visible; the card does not position itself.

```tsx
import { RichTooltip } from '@appetite-ui/react-native';

{shown && (
<RichTooltip
    subhead="Title"
    text="Supporting text that explains the control in a line or two."
    actions={[{ label: 'Learn more', onPress: learn }, { label: 'Dismiss', onPress: hide }]}
/>
)}
```

Figma Show subhead, Show actions and Show secondary button become optional props: leave `subhead` out, pass no `actions`, or pass one action.

**Do:** Use it for a short subhead, one sentence and at most two text actions next to the control it explains.

**Don't:** Put a form, a list or information the task needs in it; use a Modal or the screen itself.

SwiftUI: no Appetite component; use the native `.popover`.

Jetpack Compose: no Appetite component; use the native `RichTooltip` in a `TooltipBox`.

Flutter: no Appetite component; use the native `Tooltip(richMessage:)`.

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `subhead` | string |  | Figma Subhead text with Show subhead; leave it out for Show subhead False. |
| `text` (required) | string |  | Figma Supporting Text. |
| `actions` | readonly [RichTooltipAction] \| readonly [RichTooltipAction, RichTooltipAction] |  | Figma Show actions: one or two text actions (Show secondary button for the second). |
| `width` | number | 312 | Card width. Default 312 (Figma). |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of M3 / Rich Tooltip 27:12274 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Show subhead` + `Subhead text` | `subhead`; leave it out for False |
| `Supporting Text` | `text` (required) |
| `Show actions` | `actions` with one or two entries |
| `Show secondary button` | the second entry of `actions` |

## Limits

| Limit | What to do |
| --- | --- |
| It does not position itself or dismiss on an outside tap. | Render it next to the anchor and hide it from its actions or your own handler. |
| An ancestor with overflow hidden clips its shadow. | Give it room or render it above the scroll view. |
| The shadow is two literal drop shadows (no Figma effect style). | The values are in the source header. |

## Platform

Figma draws this component only as the Material 3 mirror; code shows the same M3 roles on iOS and Material (Platform Bridge).

| | ios | material |
| --- | --- | --- |
| Card and text | M3 roles (Brand mode fills them from the Appetite palette) | the same |
| Press on an action | state layer and press scale | state layer, native ripple on a device |
| Hit area of an action | 44 pt | 48 dp |

SwiftUI (.popover), Compose (RichTooltip) and Flutter (Tooltip with richMessage) keep their native rich tooltips; React Native has none, so this is the Appetite component.

## Accessibility

The subhead and text are one text element with a polite live region, so the card is announced when it appears; each action is a button labelled by its text, with a hit area grown to the platform minimum.
