<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# DropdownMenu (`DropdownMenu`)

Figma: DropdownMenu `196:3009`. Source: `src/components/DropdownMenu.tsx`.
`import { DropdownMenu } from '@appetite-ui/react-native';`

DropdownMenu is an anchored menu tied to a trigger: a short list of options, one of which can carry the check. It is controlled.

## Figma property → prop

State → `open` with `onOpen` / `onClose`; Only Popover → `onlyPopover` (default false); Title + Title Text → `title`; trigger Label (no property) → `label`; Menu Text → `options[].text`; Description → `options[].description`; Icon Swap → `options[].icon`; Checked → `value` / `onSelect`; Pressed and Active → touch and keyboard focus; also `options[].disabled` (not in Figma, 2.7 L3), `presentation`, `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { DropdownMenu } from '@appetite-ui/react-native';

const [open, setOpen] = useState(false);
const [sort, setSort] = useState('newest');
<DropdownMenu
label="Sort"
title="Sort by"
options={[
    { value: 'newest', text: 'Newest first', icon: 'arrow-down' },
    { value: 'price', text: 'Price', description: 'Lowest to highest', icon: 'coins' },
]}
value={sort}
onSelect={(v) => { setSort(v); setOpen(false); }}
open={open}
onOpen={() => setOpen(true)}
onClose={() => setOpen(false)}
/>
```

The card opens under the trigger, flips above it near the bottom of the screen, keeps 16 pt from the edges and scrolls when the options do not fit. Beyond six options on a phone, Figma recommends an Action Sheet or a picker.

**Do:** Offer a short list of choices tied to one control, such as sorting or a filter.

**Don't:** Put more than six options on a phone; use an Action Sheet or a picker.

SwiftUI (`AppetiteDropdownMenu`):

```swift
AppetiteDropdownMenu(label: "Sort", title: "Sort by", options: [
    AppetiteDropdownMenuOption(value: "newest", text: "Newest first", icon: .glyph(.arrowDown)),
    AppetiteDropdownMenuOption(value: "oldest", text: "Oldest first", icon: .glyph(.arrowUp)),
], value: sort, open: open, onOpen: { open = true }, onClose: { open = false }) { sort = $0; open = false }
```

Jetpack Compose (`AppetiteDropdownMenu`):

```kotlin
AppetiteDropdownMenu(
    label = "Sort", title = "Sort by", value = sort, open = open, onOpen = { open = true }, onClose = { open = false },
    onSelect = { sort = it; open = false },
    options = listOf(
        DropdownMenuOption("newest", "Newest first", icon = AppetiteIconSlot.Named("arrow-down")),
        DropdownMenuOption("oldest", "Oldest first", icon = AppetiteIconSlot.Named("arrow-up")),
    ),
)
```

Flutter (`AppetiteDropdownMenu`):

```dart
AppetiteDropdownMenu(
label: 'Sort',
title: 'Sort by',
value: sort,
open: open,
onOpen: () => open = true,
onClose: () => open = false,
onSelect: (String v) => sort = v,
options: const <DropdownMenuOption>[
    DropdownMenuOption(value: 'newest', text: 'Newest first', icon: AppetiteIconSlot.name('arrow-down')),
    DropdownMenuOption(value: 'oldest', text: 'Oldest first', icon: AppetiteIconSlot.name('arrow-up')),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` (required) | string |  | The trigger's text (Figma's "Label" layer, which has no text property). |
| `title` | string |  | Figma Title + Title Text: a small heading above the options. |
| `options` (required) | readonly DropdownMenuOption[] |  | The options (_Dropdown Option instances). Figma: more than six on a phone wants an Action Sheet or a picker. |
| `value` | string \| null | none | The checked option (Figma State=Checked: the trailing check). Default none. |
| `onSelect` (required) | (value: string) => void |  | Called with the option's value when it is chosen. The menu does not close itself: set `open` to false here. |
| `open` (required) | boolean |  | Figma State: Open (true) or Close (false). Controlled. |
| `onOpen` (required) | () => void |  | Called by a press on the trigger while closed. |
| `onClose` (required) | () => void |  | Called by a press on the trigger while open, a tap outside, Android Back, Escape and VoiceOver's escape. |
| `onlyPopover` | boolean | false | Figma Only Popover: draw the card alone, with no trigger, where it is placed (a custom trigger or a layout of your own). Default false. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) opens the card over the app next to the trigger. "inline" draws the trigger and the card stacked as Figma's Open variant (docs, tests). |
| `accessibilityLabel` | string | the | Screen reader label of the trigger. Default the label. |
| `style` | StyleProp<ViewStyle> |  | Layout of the trigger (or of the card with onlyPopover). |
| `testID` | string |  |  |

## Figma mapping

Every property of DropdownMenu 196:3009 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Open \| Close | `open` + `onOpen` / `onClose` |
| `Only Popover` False \| True | `onlyPopover` (default false) |
| `Title` + `Title Text` | `title` (shown when passed) |
| Trigger "Label" (no property) | `label` |
| _Dropdown Option `Menu Text` | `options[].text` |
| _Dropdown Option `Description` + `Description Text` | `options[].description` |
| _Dropdown Option `Icon` + `Icon Swap` | `options[].icon` |
| _Dropdown Option `State` Checked | `value` (the option whose value matches) + `onSelect` |
| _Dropdown Option `State` Pressed, Active | runtime: Pressed while pressed, Active while focused by a keyboard |

Figma has no Disabled option; `options[].disabled` uses Context Menu's Disabled colors. Where the card goes at the screen edges, in right to left and at large text sizes is not in Figma (docs/figma-2.7-proposals.md L2).

## Platform

The kit draws the same menu on iOS and Material: Figma binds no platform token. The system menus (UIMenu on iOS, Material's DropdownMenu on Android, both in @expo/ui) stay the alternative. Android Back and Escape, VoiceOver's escape and a tap outside close the menu; it fades in and out (docs/motion.md M42).

## Accessibility

The trigger is a button that announces its expanded state. The card is a menu and every option a menu item with its checked and disabled state, so the check is not the only sign. Options without a description (36 pt) grow their touch area to 44 pt (iOS) or 48 dp (Android). Focus returns to the trigger when the menu closes.
