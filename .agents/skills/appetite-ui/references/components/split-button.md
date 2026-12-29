<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Split Button (`SplitButton`)

Figma: Split Button `18248:535`. Source: `src/components/SplitButton.tsx`.
`import { SplitButton } from '@appetite-ui/react-native';`

Split Button joins a primary action to a menu of related actions. Size, Color and Open follow the Figma M3 / Split button component; the menu is yours.

## Figma property → prop

Size → `size` ('small' default, 'medium'); Color → `color` ('filled' default, 'tonal', 'outlined'); Open → `open` (false default, controlled) + `onOpenChange`; Label → `label`; Show icon + Icon swap → `icon` (leave it out for Show icon False); leading half press → `onPress`; **not in Figma:** `menuLabel` ('More options'), `accessibilityLabel`, `style`, `testID`; the menu is the app's (DropdownMenu `onlyPopover`)

## Usage

Size defaults to small, Color to filled and Open to false, like the Figma component.

```tsx
import { useState } from 'react';
import { SplitButton } from '@appetite-ui/react-native';

const [open, setOpen] = useState(false);
<SplitButton label="Edit" icon="pencil" open={open} onPress={edit} onOpenChange={setOpen} />
// Show a DropdownMenu with onlyPopover (or the platform menu) while open is true.
```

Open is controlled: the trailing half calls `onOpenChange` with the next state, and the app shows the menu. Open rounds the trailing half fully and turns the chevron up, as in Figma.

**Do:** Pair one primary action with a menu of closely related actions, such as Edit with Duplicate and Move.

**Don't:** Hide the main action in the menu or put unrelated actions behind the chevron.

SwiftUI: no Appetite component; use the native `Menu(content:label:primaryAction:)`.

Jetpack Compose: no Appetite component; use the native `SplitButton` (material3 1.5.0).

Flutter (`SplitButton`):

```dart
bool open = false;
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => SplitButton(label: 'Edit', icon: const AppetiteIconSlot.name('pencil'),
      open: open, onPress: saveChanges, onOpenChange: (bool next) => setState(() => open = next)),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` (required) | string |  | Figma Label: the primary action's text. |
| `icon` | IconSlot |  | Figma Icon swap with Show icon: an icon before the label. Leave it out for Show icon False. |
| `size` | 'small' \| 'medium' | "small" | Figma Size. Default "small". |
| `color` | 'filled' \| 'tonal' \| 'outlined' | "filled" | Figma Color. Default "filled". |
| `open` | boolean | false | Figma Open: the trailing half is round and the chevron points up while the menu shows. Controlled. Default false. |
| `onPress` (required) | () => void |  | The primary action (leading half). |
| `onOpenChange` (required) | (open: boolean) => void |  | Called with the next open state when the trailing half is pressed. |
| `menuLabel` | string | "More options" | Screen reader label of the trailing half. Default "More options". |
| `accessibilityLabel` | string | label | Screen reader label of the leading half. Default `label`. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of M3 / Split button 18248:535 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Small \| Medium (default Small) | `size` 'small' \| 'medium' (default 'small'): 40 or 56 tall |
| `Color` Filled \| Tonal \| Outlined (default Filled) | `color` 'filled' \| 'tonal' \| 'outlined' (default 'filled') |
| `Open` True \| False (default False) | `open` (default false) |
| `Label` | `label` (required) |
| `Show icon` + `Icon` swap | `icon`; leave it out for Show icon False |
| (press on the leading half) | `onPress` |
| (press on the trailing half) | `onOpenChange` |

## Limits

| Limit | What to do |
| --- | --- |
| The menu is not part of the component. | Show a DropdownMenu with `onlyPopover`, or the platform menu, while `open` is true. |
| Figma has no Pressed variant. | Code adds the M3 state layer and, on iOS, Button's press scale. |

## Platform

Figma draws this component only as the Material 3 mirror; code shows the same M3 roles on iOS and Material (Platform Bridge).

| | ios | material |
| --- | --- | --- |
| Colors | M3 roles (Brand mode fills them from the Appetite palette) | the same |
| Press | state layer and press scale | state layer, native ripple on a device |
| Hit area | 44 pt | 48 dp |

Compose has one natively: `SplitButtonLayout` with `SplitButtonDefaults.LeadingButton` and `TrailingButton`, stable in material3 1.5.0, the version the kit pins (javap probe, docs/log/18.md task 14). SwiftUI has no split button (`Menu(primaryAction:)` is the closest); Flutter uses the Appetite `SplitButton` port.

## Accessibility

Two buttons. The leading half is labelled `accessibilityLabel` or the label; the trailing half is labelled `menuLabel` (default "More options") and reports `expanded` from `open`. Hit areas grow to the platform minimum with hitSlop.
