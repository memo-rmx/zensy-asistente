<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Toast (`Toast`)

Figma: Toast `215:1562`. Source: `src/components/Toast.tsx`.
`import { Toast } from '@appetite-ui/react-native';`

Toast is a transient message that confirms or reports something without taking over the screen. Type picks one line or a block, State picks the tone, the same axes as the Figma component.

## Figma property → prop

Type → `type` ('long' default, 'line'); State → `state` (neutral, error, success, warning, info; a tone that also picks the icon); Title Edit → `title`; Description → `description` (long only); Icon → `icon` (boolean, default true; the glyph follows state); Link Button + nested Button Text → `link` ({ text, onPress }); Dismiss Icon → `onDismiss` (shows the x) + `dismissLabel`; also `accessibilityLabel`, `style`, `testID`. **Native** (SwiftUI `AppetiteToast`, Flutter `Toast`, Compose `AppetiteToast`): Type → `type` (SwiftUI `.long` / `.line`, Flutter `ToastType.long` / `.line`, Compose `ToastType.Long` / `Line`); State → `state` (`AppetiteToastState` / `ToastState`: neutral, error, success, warning, info); Title Edit → `title`; Description → `description` (Long only); Icon → `icon` (default true); Link Button + nested Button Text → `link` (`AppetiteToastLink` / `ToastLink`: `text`, `onPress`); Dismiss Icon → `onDismiss` + `dismissLabel`; also `accessibilityLabel`, SwiftUI and Flutter `fillsWidth`, Compose `modifier` (a width replaces 320)

## Usage

Type defaults to long and State to neutral, like the Figma component.

```tsx
import { Toast } from '@appetite-ui/react-native';

// Type Long: a title and a description, a link and a dismiss button.
<Toast
state="success"
title="Note archived"
description="It moves to Archive for 30 days."
link={{ text: 'Undo', onPress: undoArchive }}
onDismiss={hideToast}
/>

// Type Line: one line, no description.
<Toast type="line" state="warning" title="Offline, changes sync later" link={{ text: 'Retry', onPress: retry }} onDismiss={hideToast} />

// Booleans off: leave out icon, link or onDismiss.
<Toast state="info" title="Copied to clipboard" icon={false} />
```

**Do:** Confirm an outcome briefly through the toast provider.

**Don't:** Put the only copy of an error or a required action in a Toast.

SwiftUI (`AppetiteToast`):

```swift
AppetiteToast(title: "Changes saved", state: .success)
```

Jetpack Compose (`AppetiteToast`):

```kotlin
AppetiteToast(title = "Changes saved", state = ToastState.Success)
```

Flutter (`Toast`):

```dart
const Toast(title: 'Changes saved', state: ToastState.success)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'long' \| 'line' | "long" | Figma Type. Default "long" (the Figma default). / Figma Type=Line: one line, no description. |
| `description` | string |  | Figma Description. Shown under the title when set; Figma always shows it in this Type. |
| `title` (required) | string |  | Figma Title Edit. |
| `state` | 'neutral' \| 'error' \| 'success' \| 'warning' \| 'info' | "neutral" | Figma State, a color tone that also picks the icon. Default "neutral" (the Figma default). |
| `icon` | boolean | true | Figma Icon (boolean): shows the state's icon before the title. Default true (the Figma default). |
| `link` | ToastLink |  | Figma Link Button (boolean) and the nested Button's Text. Leave it out for Link Button=false. |
| `onDismiss` | () => void |  | Figma Dismiss Icon (boolean): passing a handler shows the x and calls it when pressed; leave it out for Dismiss Icon=false. |
| `dismissLabel` | string | "Dismiss" | Screen reader label of the dismiss button. Default "Dismiss". |
| `accessibilityLabel` | string |  | Screen reader label of the message. Defaults to the title and the description. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf, width '100%' to fill). Without a width the Toast is Figma's 320 pt wide. |
| `testID` | string |  |  |

## Figma mapping

Every property of Toast 215:1562 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Long \| Line | `type` 'long' \| 'line' (default 'long') |
| `State` Neutral \| Error \| Success \| Warning \| Info | `state` 'neutral' \| 'error' \| 'success' \| 'warning' \| 'info' (default 'neutral'): a color tone that also picks the icon, not an interaction state |
| `Title Edit` | `title` |
| `Description` (Type Long) | `description` (Type Long only; Type Line has no description) |
| `Icon` (Boolean) | `icon` (default true) |
| `Link Button` (Boolean) + nested Button 53:4211 (Brand, Link, sm) Text | `link` `{'{ text, onPress }'}`; leave it out for Link Button = false |
| `Dismiss Icon` (Boolean) + nested Compact Button 173:7278 (Transparent) | `onDismiss`: a handler shows the x and is called when it is pressed; no handler, no x |

Figma shows the Link Button, the Dismiss Icon and the Icon by default. In code the link and the dismiss button appear when you pass `link` or `onDismiss`, and the icon is on until you pass `icon={false}`. Figma swaps the nested icon instance per State (message-circle, circle-alert, circle-check-big, triangle-alert, info) and offers no property for it, so the icon follows `state`. The nested Button's Text (Figma shows "View") is not a Toast property; code takes it from `link.text`.

The Toast is 320 pt wide like the Figma variants (the same rule as the cards); pass `style={{ width: '100%' }}` to fill a container. Its height hugs its content. When a Boolean is off, Figma's auto layout drops the child and so does the code: without a link and a dismiss button Type Long gives the title the full width, and with only one of them it sits at the top right. Type Line is one line by design: a long title wraps and the toast grows, so use Type Long for text that needs more than a line. Line without a link and without a dismiss button is as high as its text; that combination cannot be toggled in Figma without writing to the file, so it is not verified against Figma.

## SwiftUI, Flutter and Compose

The same toast as copy-in source in each native package.

| Figma property | SwiftUI `AppetiteToast` | Flutter `Toast` | Compose `Toast` |
| --- | --- | --- | --- |
| `Type` Long \| Line | `type` (.long, .line) | `type` (ToastType.long, line) | `type` (ToastType.Long, Line) |
| `State` Neutral \| Error \| Success \| Warning \| Info | `state` (`AppetiteToastState`) | `state` (`ToastState`) | `state` (`ToastState`) |
| `Title Edit` | `title` | `title` | `title` |
| `Description` (Type Long) | `description` | `description` | `description` |
| `Icon` (Boolean) | `icon` (default true) | `icon` (default true) | `icon` (default true) |
| `Link Button` + nested Button Text | `link` (`AppetiteToastLink`) | `link` (`ToastLink`) | `link` (`ToastLink`) |
| `Dismiss Icon` | `onDismiss`, `dismissLabel` | `onDismiss`, `dismissLabel` | `onDismiss`, `dismissLabel` |
| (not in Figma) | `accessibilityLabel`, `fillsWidth` | `accessibilityLabel`, `fillsWidth` | `accessibilityLabel`, `modifier` (a width replaces 320) |

A link is `text` and `onPress`. The native Toast only draws itself, like this one: placement, timing, the queue and the announcement are the job of each package's `AppetiteToastProvider` (see the ToastProvider page). Flutter and Compose mark the message as a polite live region; in SwiftUI post an `AccessibilityNotification.Announcement` when you show it. Files: `packages/swiftui/components/AppetiteToast.swift`, `packages/flutter/lib/components/toast.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/Toast.kt`.

## Platform

The same toast on both platforms; the nested buttons keep their own convention.

| | ios | material |
| --- | --- | --- |
| Toast surface | Figma values (bg/raised, 1 pt inside border/soft-100, dropShadow/sm, radius 24) | The same: Figma has no Platform mode difference for Toast |
| Link and dismiss pressed | The nested Button and Compact Button show Figma's State=Pressed fills | Default fill plus a state layer at M3 pressed opacity (10 %) |
| Link and dismiss hit area | Grown to 44 pt with hitSlop | Grown to 48 dp with hitSlop |

The Toast only draws itself, like the Figma component. Showing it (a host at the top or bottom of the screen), timing it out, queuing and swiping it away is the job of `ToastProvider` and `useToast()` (see its page), which draw every toast with this component; if you build your own host, you own those. Keep the toast on screen long enough to read it, and longer when it carries a link. If you animate it in, the motion tokens `durationToastEnter` (120 ms) and `easingToastEnter` are made for it.

## Accessibility

The icon and the texts are one element with role alert and a polite live region (Android), labelled by the title and the description, or by `accessibilityLabel`. The icon is hidden from screen readers, so the tone is not spoken: say it in the title ("Payment failed") or pass `accessibilityLabel`. The link and the dismiss button are separate elements next to it, so a screen reader reaches all three; the dismiss button reads "Dismiss" unless you pass `dismissLabel` (translate it in a localized app). iOS does not announce a view that appears: `ToastProvider` calls `AccessibilityInfo.announceForAccessibility` with the message when it shows a toast; call it yourself if you draw the Toast in your own host. Both controls grow to the platform's minimum touch target (44 pt, 48 dp) with hitSlop. In Type Long the dismiss button and the link sit 4 pt apart (Figma's geometry: a 72 pt container, a 32 pt button above a 36 pt button), so their grown areas overlap by 6 pt (10 dp on Material) and the link, drawn last, wins the overlap. The dismiss target is then 44 pt wide and 38 pt tall (48 dp wide, 38 dp tall on Material), the link 44 pt (48 dp) tall. This is computed from the hitSlop values, not measured on a device. In Type Line the controls sit side by side and both targets are at least 44 pt (48 dp) tall.
