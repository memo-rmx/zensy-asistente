<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# List (`List`)

Figma: List `4121:315`. Source: `src/components/List.tsx`.
`import { List } from '@appetite-ui/react-native';`

List is one row of a list or a settings group. Stack rows to build a grouped section.

## Figma property → prop

Size → `size`; Trailing → `trailing` (default 'chevron'); State Pressed → runtime; State Disabled → `disabled`; Leading Icon + Icon Swap → `leadingIcon`; Label → `label`; Description + Supporting Text → `description`; Trailing Text → `trailingText`; Leading Avatar → `leadingAvatar` (element); trailing Toggle/Radio Active → `checked` + `onCheckedChange`; `onPress` for chevron and text; 2.6: Trailing None → `trailing='none'` (SwiftUI `.none`, Compose `ListTrailing.None`, Flutter `AppetiteList.none`); Trailing Button → `trailing='button'` + `buttonLabel` + `onButtonPress` (+ optional `onPress`) (SwiftUI `.button(label:onPress:)`, Compose `ListTrailing.Button(label, onButtonPress, onPress)`, Flutter `AppetiteList.button(buttonLabel:, onButtonPress:)`); Tertiary + Tertiary Text → `tertiaryText`; Indicator → `indicator` + `indicatorLabel` (spoken), same names in every stack; **not in Figma:** `trailing='checkbox'` (the library Checkbox in the Radio's slot; `checked` true, false or 'mixed' + `onCheckedChange`; the row is the checkbox control)

## Usage

```tsx
import { List } from '@appetite-ui/react-native';

<List label="Account" description="Name, email, password" leadingIcon="user" onPress={openAccount} />
<List size="compact" label="Language" leadingIcon="globe" trailing="text" trailingText="English" onPress={pickLanguage} />
<List size="compact" label="Dark mode" leadingIcon="moon" trailing="toggle" checked={dark} onCheckedChange={setDark} />
<List label="Monthly" description="$9 a month" trailing="radio" checked={plan === 'monthly'} onCheckedChange={() => setPlan('monthly')} />
<List size="compact" label="Squats" leadingIcon="dumbbell" trailing="checkbox" checked={picked.squats} onCheckedChange={(on) => pick('squats', on)} />
```

**Do:** Stack rows to build a settings group, with a Toggle, chevron or radio as the trailing part.

**Don't:** Build a settings row from loose text and icons.

SwiftUI (`AppetiteList`):

```swift
AppetiteList(label: "Push notifications", leadingIcon: .glyph(.bell),
             trailing: .toggle(checked: notifications, onCheckedChange: { notifications = $0 }))
```

Jetpack Compose (`AppetiteList`):

```kotlin
AppetiteList(label = "Push notifications", leadingIcon = AppetiteIconSlot.Named("bell"),
    trailing = ListTrailing.Toggle(checked = notifications, onCheckedChange = { notifications = it }))
```

Flutter (`AppetiteList`):

```dart
AppetiteList.toggle(label: 'Push notifications', leadingIcon: const AppetiteIconSlot.name('bell'),
    checked: notifications, onCheckedChange: (bool on) => notifications = on)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `trailing` | 'chevron' \| 'text' \| 'none' \| 'button' \| 'toggle' \| 'radio' \| 'checkbox' | "chevron" | Figma Trailing. Default "chevron". / Figma Trailing=None: no trailing element. / Figma Trailing=Button: a Neutral Weak sm Button at the end of the row. / Not a Figma Trailing option (Figma has Chevron, Toggle, Radio, Text); the Checkbox in the Radio's slot. |
| `onPress` | () => void |  | Optional: makes the rest of the row pressable too (Figma has a Pressed variant for Button rows). |
| `label` (required) | string |  | Figma Label. |
| `description` | string |  | Figma Description + Supporting Text. Size default only (Compact has no description in Figma). |
| `size` | 'default' \| 'compact' | "default" | Figma Size. Default "default". |
| `leadingIcon` | IconSlot |  | Figma Leading Icon + Icon Swap: drawn in the 40 pt tile (Default) or bare (Compact). |
| `leadingAvatar` | ReactNode |  | Figma Leading Avatar: any element, usually an Avatar. Replaces the leading icon. |
| `tertiaryText` | string |  | Figma Tertiary + Tertiary Text: a third line under the description. Omit to hide. |
| `indicator` | boolean | false | Figma Indicator: an 8 pt brand dot before the trailing element (for example unread). Default false. |
| `indicatorLabel` | string |  | Spoken with the row when `indicator` is on, for example "Unread". The dot has no text of its own. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins). |
| `testID` | string |  |  |
| `trailingText` | string |  | Figma Trailing Text, for example the current value of a setting. |
| `buttonLabel` | string |  | The Button's Text (Figma shows "Follow"). |
| `onButtonPress` | () => void |  | Called when the trailing Button is pressed. |
| `checked` | boolean \| 'mixed' |  | The trailing Toggle's Active. Pressing anywhere on the row flips it. / The trailing Radio's Active. Pressing the row selects it. / The trailing Checkbox's Active: true, false or 'mixed'. Pressing anywhere on the row flips it (a mixed box turns on). |
| `onCheckedChange` | (checked: boolean) => void |  |  |

## Figma mapping

Every property of List 4121:315 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Default \| Compact | `size` 'default' \| 'compact' |
| `Trailing` Chevron \| Toggle \| Radio \| Text | `trailing` 'chevron' \| 'toggle' \| 'radio' \| 'text' (default 'chevron') |
| no Figma option: a checkbox in the Radio's slot | `trailing` 'checkbox' with `checked` (true, false or 'mixed') + `onCheckedChange` |
| `State` Pressed | runtime (press) |
| `State` Disabled | `disabled` |
| `Leading Icon` + `Icon Swap` | `leadingIcon` |
| `Label` | `label` |
| `Description` + `Supporting Text` | `description` (size default) |
| `Trailing Text` | `trailingText` (trailing 'text') |
| `Leading Avatar` | `leadingAvatar` (any element, usually an Avatar) |
| Toggle / Radio instance Active | `checked` + `onCheckedChange` (trailing 'toggle' or 'radio') |

Trailing 'checkbox' is not in Figma: the List component's Trailing property has Chevron, Toggle, Radio and Text only. The code draws the library Checkbox (169:6573) in the same 44 x 44 slot as the Radio, so the row is 76 pt (Default) or 48 pt (Compact) high like the Radio rows. It is on the Figma 2.6 proposal list; until Figma has it, the row has no Figma render to compare with and no parity target (UNVERIFIED against Figma); the Radio rows, which use the same slot and row heights, prove the geometry, and the Checkbox's own parity proves the drawing.

Figma has no List Section component. Its Settings screens (Settings / Menu 6001:11639, Selection 6001:16104) draw a group as a "Settings Block" and the code recipe is below. Figma shows the bell icon and the description by default; in code they appear when you pass them.

`Grouped settings rows.` There is no grey grouped background in Figma: the screen is bg/white-0, and each group is one rounded card of Default rows with a small caption above it. Measured on the two screens: the block pads 12 top and bottom and 24 left and right (spacing/3, spacing/6) with an 8 gap (spacing/2) between the caption and the card; the caption is text style xs/default in text/soft-500; the card is radius 24 (shapes.xl2) with a 1 pt inside border in border/soft-100 and a bg/white-0 fill, clips its rows, and stacks them with no gap; between two rows a 1 pt border/soft-100 line, which takes no height in Figma (the card is 3 rows x 72 = 216 high). Code: a View for the card with `overflow: 'hidden'`, the rows inside it, and the library `Divider` with margins that cancel its own 2 pt padding, so it also takes no height.

```tsx
import type { ReactNode } from 'react';
import { Text, View } from 'react-native';
import { Divider, List, makeStyles, textStyle } from '@appetite-ui/react-native';

const useStyles = makeStyles(({ tokens: t }) => ({
block: { paddingHorizontal: t.spacing.space6, paddingVertical: t.spacing.space3, gap: t.spacing.space2 },
caption: { ...textStyle(t, 'xs/default'), color: t.colors.textSoft500 },
card: { overflow: 'hidden', borderRadius: t.shapes.xl2, borderWidth: t.border.w1, borderColor: t.colors.borderSoft100, backgroundColor: t.colors.bgWhite0 },
rule: { marginVertical: -t.spacing.space0_5 }, // Divider's own 2 pt padding, cancelled: Figma's line has no height
}));

function SettingsGroup({ title, children }: { title: string; children: ReactNode }) {
const styles = useStyles();
return (
    <View style={styles.block}>
      <Text style={styles.caption}>{title}</Text>
      <View style={styles.card}>{children}</View>
    </View>
);
}

function Rule() {
const styles = useStyles();
return <Divider style={styles.rule} />;
}

<SettingsGroup title="Notifications">
<List label="Push notifications" leadingIcon="bell" trailing="toggle" checked={push} onCheckedChange={setPush} />
<Rule />
<List label="Email alerts" leadingIcon="mail" trailing="toggle" checked={email} onCheckedChange={setEmail} />
</SettingsGroup>
```

The recipe uses only tokens, so it follows light, dark and the platform. If you want the iOS inset-grouped look (a grey screen behind the cards), set the screen to `bg/weak-50`: the rows paint their own bg/white-0, so they stay white on it. That is a code choice, not something Figma draws.

## Platform

The same row on iOS and Material, including the Figma Pressed highlight (inset 4 pt, bg/weak-50). Rows are 76 pt (Default) and 48 pt (Compact), above both touch minimums.

`Patterns.` A Select is a Modal Sheet holding rows with `trailing="radio"`; on iOS a switch belongs in a row (`trailing="toggle"`), not floating on its own.

`Platform behaviour.` The pressed highlight is Figma's on both platforms, so there is no ripple. A row with a toggle, radio or checkbox plays the same feedback as the bare control when it is pressed: the iOS selection haptic, Android Toggle_On or Toggle_Off from API 34 (Context_Click from API 23 to 33, nothing below). Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

The row is the control. With a trailing toggle it is a switch, with a radio a radio, with a checkbox a checkbox (checked, unchecked or mixed), labelled by `label` and `description`; with a chevron or text it is a button when `onPress` is set. The inner Toggle, Radio or Checkbox is hidden from screen readers so it is not announced twice.
