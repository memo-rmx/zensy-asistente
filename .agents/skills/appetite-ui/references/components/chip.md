<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Chip (`Chip`)

Figma: Chip `171:2513`. Source: `src/components/Chip.tsx`.
`import { Chip } from '@appetite-ui/react-native';`

Chip is a compact, selectable and removable token: a filter, a tag, a recipient. Type picks what leads the label, Selected inverts it, the same axes as the Figma component.

## Figma property → prop

Type → `type` ('default' default, 'avatar', 'emoji', 'flag', 'brand'); Selected → `selected` (default false); State Pressed, Focused → runtime; State Disabled → `disabled`; Text → `text`; Close Button → `onClose` (a handler shows the x) + `closeLabel`; Icon + Icon Swap (Type Default) → `icon`; nested Avatar (Type Avatar) → `avatar` (Avatar props, drawn at sm); nested Emojis (Type Emoji) → `emoji` (one character); nested Country Flags (Type Flag) → `flag` (a 20 pt node); nested Major brands (Type Brand) → `logo` (a 20 pt node); also `onPress`, `accessibilityLabel`, `style`, `testID`. **Native** (SwiftUI `AppetiteChip`, Flutter `Chip` exported as `AppetiteChip`, Compose `AppetiteChip`): Type and its nested content → one `leading` (SwiftUI `AppetiteChipLeading` `.none` default, `.icon(AppetiteIconSlot)`, `.avatar(view)`, `.emoji(String)`, `.flag(view)`, `.brand(view)`; Flutter `ChipLeading?` null default, `.icon`, `.avatar`, `.emoji`, `.flag`, `.brand`; Compose `ChipLeading` `None` default, `Icon`, `Avatar`, `Emoji`, `Flag`, `Brand`; `.none`/null/`None` and icon are Type Default, avatar/flag/brand take your own 20 pt view); Selected → `selected`; State Disabled → `disabled`; Text → `text`; Close Button → `onClose` + `closeLabel`; also `onPress`, `accessibilityLabel` (and Compose `modifier`)

## Usage

Type defaults to default and Selected to false, like the Figma component.

```tsx
import { Chip } from '@appetite-ui/react-native';

// A filter: press to toggle Selected.
<Chip text="Design" selected={picked} onPress={() => setPicked(!picked)} />

// A removable recipient: an avatar up front and a close button (Figma Close Button = true).
<Chip
type="avatar"
text="Erik Holmberg"
avatar={{ type: 'photo', source: erikPhoto }}
onClose={() => remove('erik')}
/>

<Chip type="emoji" text="Celebrate" emoji="🎉" onPress={pick} />
<Chip type="flag" text="United States" flag={<Image source={usFlag} style={{ width: 20, height: 20 }} />} onPress={pick} />
<Chip type="brand" text="Slack" logo={<Image source={slackLogo} style={{ width: 20, height: 20 }} />} onPress={pick} />
<Chip text="Filters" icon="funnel" onPress={openFilters} />
<Chip text="Archived" disabled />
```

**Do:** Use chips for filters, tags and recipients, in a wrapping row.

**Don't:** Use a Chip as the main action of a screen; that is a Button.

SwiftUI (`AppetiteChip`):

```swift
AppetiteChip(text: "Vegetarian", selected: selected, onPress: { selected.toggle() })
```

Jetpack Compose (`AppetiteChip`):

```kotlin
AppetiteChip(text = "Vegetarian", selected = selected, onPress = { selected = !selected })
```

Flutter (`AppetiteChip`):

```dart
AppetiteChip(text: 'Vegetarian', selected: selected, onPress: () => selected = !selected)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'default' \| 'avatar' \| 'emoji' \| 'flag' \| 'brand' | "default" | Figma Type=Default; leave it out for this Type. Default "default". / Figma Type=Avatar: the nested Avatar instance. / Figma Type=Emoji: the nested Emojis instance. / Figma Type=Flag: the nested Country Flags instance. / Figma Type=Brand: the nested Major brands instance. |
| `icon` | IconSlot |  | Figma Icon + Icon Swap. An icon name draws the Figma icon (16 pt, stroke 1.5); leave it out for Icon=false. |
| `text` (required) | string |  | Figma Text. |
| `selected` | boolean | false | Figma Selected. Default false. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `onPress` | () => void |  | Called when the chip body is pressed (usually toggles `selected`). Without it the chip is not interactive: it is announced as text and shows no pressed feedback. |
| `onClose` | () => void |  | Figma Close Button (boolean). Passing a handler shows the x at the trailing edge and calls the handler when it is pressed; leave it out for Close Button=false. |
| `closeLabel` | string | "Remove <text>" | Screen reader label of the close button. Default "Remove <text>". |
| `accessibilityLabel` | string |  | Screen reader label of the chip. Defaults to text. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). Colors and size come from the props. |
| `testID` | string |  |  |
| `avatar` | ChipAvatar |  | The avatar to show, as Avatar props (Figma's chip uses Type Symbol). Size is fixed to sm. |
| `emoji` | string |  | One emoji character, for example "😀" (Figma's sample is Grinning Face). Drawn in the system emoji font. |
| `flag` | ReactNode |  | A 20 x 20 pt flag (an Image or a vector). The library ships no flags. |
| `logo` | ReactNode |  | A 20 x 20 pt brand logo (an Image or a vector). The library ships no logos. |

## Figma mapping

Every property of Chip 171:2513 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Default \| Avatar \| Emoji \| Flag \| Brand | `type` 'default' \| 'avatar' \| 'emoji' \| 'flag' \| 'brand' (default 'default') |
| `Selected` False \| True | `selected` (default false) |
| `State` Default, Pressed, Focused | runtime: press and keyboard focus |
| `State` Disabled | `disabled` |
| `Text` | `text` |
| `Close Button` | `onClose`: a handler shows the x and is called when it is pressed; no handler, no x |
| `Icon` + `Icon Swap` (Type Default) | `icon` (icon name or element; leave it out for Icon = false) |
| nested Avatar 61:1451 (Type Avatar: Size sm, no status) | `avatar`: Avatar's props without size, statuses, style, testID and accessibilityLabel |
| nested Emojis 47:18929 (Type Emoji) | `emoji`: one emoji character |
| nested Country Flags 47:13302 (Type Flag) | `flag`: a 20 x 20 pt node |
| nested Major brands 242:7793 (Type Brand) | `logo`: a 20 x 20 pt node |

Figma shows the circle icon (Type Default), a Symbol avatar in the gray tone, the Grinning Face emoji, the US flag, the Slack logo and the close button by default. In code the icon and the close button are off until you pass `icon` or `onClose`, and each Type takes the content it shows. The library ships no flags or logos: pass an Image or a vector sized 20 x 20 pt. The emoji is drawn in the system emoji font, so it looks like Apple's on iOS and Noto's on Android, where Figma places a bitmap.

Figma stores a 44 pt tall frame around the 32 pt pill. The chip keeps that frame as its layout box, so a row of chips is 44 pt tall like the Figma auto layout, and the frame is the touch target. Two Figma inconsistencies are resolved the same way in every state: the Focused Emoji, Flag and Brand variants store 8 pt of left padding where every other state stores 6 pt (code keeps 6, so focus does not move the content), and the Pressed Avatar, Emoji, Flag and Brand variants have no 1 pt outline while Pressed Default keeps it (code keeps it, so pressing does not change the outline).

## SwiftUI, Flutter and Compose

The same chip as copy-in source in each native package. Type and its nested content become one leading value.

| Figma property | SwiftUI `AppetiteChip` | Flutter `Chip` (exported as `AppetiteChip`) | Compose `Chip` |
| --- | --- | --- | --- |
| `Text` | `text: String` | `text` (required) | `text: String` |
| `Type` Default, no icon | `leading: .none` (default) | `leading: null` (default) | `leading = ChipLeading.None` (default) |
| `Icon` + `Icon Swap` (Type Default) | `.icon(AppetiteIconSlot)` | `ChipLeading.icon(AppetiteIconSlot)` | `ChipLeading.Icon(AppetiteIconSlot)` |
| nested Avatar (Type Avatar) | `.avatar(view)`, a 20 x 20 pt view | `ChipLeading.avatar(Widget)` | `ChipLeading.Avatar {'{ ... }'}` |
| nested Emojis (Type Emoji) | `.emoji(String)` | `ChipLeading.emoji(String)` | `ChipLeading.Emoji(String)` |
| nested Country Flags (Type Flag) | `.flag(view)` | `ChipLeading.flag(Widget)` | `ChipLeading.Flag {'{ ... }'}` |
| nested Major brands (Type Brand) | `.brand(view)` | `ChipLeading.brand(Widget)` | `ChipLeading.Brand {'{ ... }'}` |
| `Selected` | `selected` (default false) | `selected` (default false) | `selected` (default false) |
| `State` Disabled | `disabled` | `disabled` | `disabled` |
| `State` Pressed, Focused | runtime | runtime | runtime |
| `Close Button` | `onClose` + `closeLabel` | `onClose` + `closeLabel` | `onClose` + `closeLabel` |
| (press) | `onPress`, `accessibilityLabel` | `onPress`, `accessibilityLabel` | `onPress`, `accessibilityLabel`, `modifier` |

Without `onPress` the chip is not interactive and is read as text. A handler in `onClose` shows the x; its label is "Remove" plus the text unless `closeLabel` is set. Files: `packages/swiftui/components/AppetiteChip.swift`, `packages/flutter/lib/components/chip.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/Chip.kt`.

## Platform

One prop on the provider switches the convention, like the Figma Platform mode.

| | ios | material |
| --- | --- | --- |
| Pressed | Figma State=Pressed fills (bg/weak-50; selected: bg/strong-950 under a 10 % overlay) | Default fill plus press feedback of the label color at M3 pressed opacity (10 %): a native ripple on an Android device, a state layer on an iOS device that previews material |
| Chip body hit area | 44 pt (the Figma frame) | 48 dp (hitSlop grows the frame by 2 dp above and below) |
| Close button hit area | 44 x 44 pt | 48 x 48 dp |

`Platform behaviour.` On an Android device with convention `material` a press on the chip body draws a native ripple of the label color at M3's pressed opacity (10 %), clipped to the pill; iOS keeps Figma's Pressed fills. Pressing the body (not the close button) plays selection feedback: the iOS selection haptic, Android Segment_Tick from API 34 (Context_Click from API 23 to 33, nothing below). Haptic feedback is on by default and switched off with `{'<AppetiteProvider haptics={false}>'}`; offer your users the same setting. It needs the `expo-haptics` peer dependency (bundled in Expo Go). Simulators and emulators play none.

## Accessibility

The chip body and the close button are siblings, never nested, so a screen reader reaches both. The body has role button when `onPress` is set (role text when it is not), reads `text` unless `accessibilityLabel` is set, and reports `selected` and `disabled` through accessibilityState. The leading visual and the label are hidden from the accessibility tree because the body already speaks them. The close button has role button and the label `closeLabel`, "Remove" plus the text by default. The 16 pt x gets a hit area of 44 x 44 pt (48 x 48 dp on Material) through hitSlop, which reaches into the label's trailing padding and its last points, so a tap there closes the chip instead of pressing it.
