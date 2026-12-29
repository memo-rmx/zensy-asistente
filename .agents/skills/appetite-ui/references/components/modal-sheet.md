<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Modal Sheet (`ModalSheet`)

Figma: Modal Sheet `244:4922`. Source: `src/components/ModalSheet.tsx`.
`import { ModalSheet } from '@appetite-ui/react-native';`

Modal Sheet is the generic bottom sheet container. Action Sheet shares its presentation (scrim, slide in and out) and draws its own surface.

## Figma property → prop

Title → `title`; Subheadline + Subheadline Text → `subheadline`; Content Slot → `children`; Actions → `primaryAction`, `secondaryAction`; plus `open`, `onClose`, `presentation` ('modal' or 'inline'), `closeLabel`. **Native** (SwiftUI `AppetiteModalSheet`, Flutter `ModalSheet` (also `AppetiteModalSheet`), Compose `AppetiteModalSheet`): Title → `title`; Subheadline + Subheadline Text → `subheadline`; Content Slot → trailing `content` (SwiftUI view builder, Compose `ColumnScope` lambda) or Flutter `child`; Actions → `primaryAction`, `secondaryAction` (`AppetiteModalSheetAction` / `ModalSheetAction`: `text`, `onPress`, `loading`, `disabled`); plus `open`, `onClose`, `presentation` (SwiftUI `.modal` / `.inline`, Flutter `ModalSheetPresentation.modal` / `.inline`, Compose `ModalSheetPresentation.Modal` / `Inline`), `closeLabel`, Compose `modifier`

## Usage

```tsx
import { ModalSheet, List } from '@appetite-ui/react-native';

<ModalSheet
open={open}
onClose={() => setOpen(false)}
title="Notifications"
subheadline="Choose what we send you"
primaryAction={{ text: 'Save', onPress: save }}
secondaryAction={{ text: 'Cancel', onPress: () => setOpen(false) }}
>
<List size="compact" label="Order updates" trailing="toggle" checked={orders} onCheckedChange={setOrders} />
</ModalSheet>
```

**Do:** Keep it controlled (open plus close handler) so Back, swipe down and escape all close it.

**Don't:** Make it taller than the screen; the sheet scrolls its slot.

SwiftUI (`AppetiteModalSheet`):

```swift
AppetiteModalSheet(title: "Filters", subheadline: "Narrow down the recipes", open: open, onClose: { open = false },
                   primaryAction: AppetiteModalSheetAction(text: "Apply") { open = false })
```

Jetpack Compose (`AppetiteModalSheet`):

```kotlin
AppetiteModalSheet(title = "Filters", subheadline = "Narrow down the recipes", open = open, onClose = { open = false },
    primaryAction = ModalSheetAction("Apply", onPress = { open = false }))
```

Flutter (`ModalSheet`):

```dart
ModalSheet(title: 'Filters', subheadline: 'Narrow down the recipes', open: open, onClose: () => open = false,
    primaryAction: ModalSheetAction(text: 'Apply', onPress: () => open = false))
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title. |
| `subheadline` | string |  | Figma Subheadline + Subheadline Text. |
| `children` | ReactNode |  | Figma Content Slot. |
| `primaryAction` | ModalSheetAction |  | The first button of Figma's Actions (Button, Size lg, Style Filled). |
| `secondaryAction` | ModalSheetAction |  | The second button of Figma's Actions (Button, Size lg, Style Link). |
| `open` (required) | boolean |  | Shown or hidden. Controlled. Ignored with presentation "inline". |
| `onClose` (required) | () => void |  | Called by the close button, the scrim and Android's back button. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) presents the sheet over the app with a scrim. "inline" draws only the sheet where it is placed (custom navigators, docs, tests). |
| `closeLabel` | string | "Close" | Screen reader label of the close button. Default "Close". |
| `style` | StyleProp<ViewStyle> |  | Layout of the sheet surface. |
| `testID` | string |  |  |

## Figma mapping

Every property of Modal Sheet 244:4922 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Title` | `title` |
| `Subheadline` + `Subheadline Text` | `subheadline` |
| `Content Slot` | `children` |
| Actions: Button lg Filled, Button lg Link (no property) | `primaryAction`, `secondaryAction` |
| Close button (Compact Button, no property) | always shown; calls `onClose` |
| (presentation, not in Figma) | `open`, `onClose`, `presentation` 'modal' \| 'inline' |

The Figma component's root frame carries the effect style backdropBlur/md (background blur 16) and no fill, but the Sheet inside it is an opaque bg/white-0 frame, so the blur could only show in the rounded top corners and the 24 pt beside the back sheet. That is an overlay blur, not a glass surface, so it is not drawn (scrims dim and glass surfaces blur; Top Bar Glass keeps its blur). The scrim is the plain bg/scrim color: the Figma example screens add their own blur to it (backdropBlur/lg on the Modal page, backdropBlur/sm on the Tasks Filters sheet, with different fills), which is not part of the component and is not drawn either. The sheet needs no `BlurTarget` on Android.

## SwiftUI, Flutter and Compose

The same sheet as copy-in source in each native package.

| Figma property | SwiftUI `AppetiteModalSheet` | Flutter `ModalSheet` (also `AppetiteModalSheet`) | Compose `ModalSheet` |
| --- | --- | --- | --- |
| `Title` | `title` | `title` | `title` |
| `Subheadline` + `Subheadline Text` | `subheadline` | `subheadline` | `subheadline` |
| `Content Slot` | trailing `content` view builder | `child` | trailing `content` (a `ColumnScope` lambda) |
| Actions: Button lg Filled, Button lg Link | `primaryAction`, `secondaryAction` (`AppetiteModalSheetAction`) | `primaryAction`, `secondaryAction` (`ModalSheetAction`) | `primaryAction`, `secondaryAction` (`ModalSheetAction`) |
| Close button | always shown, `closeLabel` | always shown, `closeLabel` | always shown, `closeLabel` |
| (presentation, not in Figma) | `open`, `onClose`, `presentation` (.modal, .inline) | `open`, `onClose`, `presentation` (ModalSheetPresentation.modal, inline) | `open`, `onClose`, `presentation` (ModalSheetPresentation.Modal, Inline), `modifier` |

An action is `text`, `onPress`, `loading`, `disabled`. The modal sheet draws the scrim and slides in from the bottom: in SwiftUI place it in an `.overlay` of the screen root, in Flutter in a `Stack` over the screen; Compose presents it in a focusable `Popup`, so Back asks `onClose`. A downward drag on the handle or the header asks `onClose`; the slot scrolls when the sheet would be taller than the screen. Files: `packages/swiftui/components/AppetiteModalSheet.swift`, `packages/flutter/lib/components/modal_sheet.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/ModalSheet.kt`.

## Platform

The same sheet on iOS and Material: radius 4xl (40) on top, as the component binds, not platform/sheet/corner. Android Back closes it. Enter 200 ms and exit 120 ms with the sheet motion tokens.

`Platform behaviour.` Back on Android (also the predictive back gesture) and VoiceOver's two-finger Z on iOS call `onClose`; keep `open` true to refuse, because the sheet is controlled. Dragging the handle or the header down dismisses the same way, as a request to `onClose`: a release past 25 % of the height or faster than 0.5 px per ms asks, and the sheet springs back if you keep `open` true (use it to confirm unsaved changes). Bottom padding is the larger of 24 pt and the device's bottom inset, so the actions clear the navigation or gesture bar: pass the insets once with `{'<AppetiteProvider safeAreaInsets={{ top, bottom }}>'}` (default: Figma's safe areas, 34 pt on iOS, 24 dp on Material). The sheet is at most the screen height minus the top inset and 16 pt, the content slot scrolls when it would overflow, and the sheet rises with the keyboard. With Reduce Motion on it fades in instead of sliding. Inline presentation does none of this and is exactly Figma. Test with `android.predictiveBackGestureEnabled` before turning it on in your app.

`Patterns.` A Select (pick one value from a list) is a Modal Sheet holding List rows with `trailing="radio"`: one pattern on both platforms, no native dropdown. Date and time use the system picker (`@react-native-community/datetimepicker`, or `@expo/ui` for SwiftUI and Jetpack Compose); an iOS inline or compact picker sits well inside a Modal Sheet, Android shows its own dialog. With Expo Router or React Navigation, a sheet that needs its own route is a `presentation: 'transparentModal'` route with `animation: 'none'` and a transparent `contentStyle`; the screen draws the scrim and the sheet, its enter and exit motion, drag down, scrim tap and Android Back, and the screen behind stays visible (the starter's Tasks Filters does this). Do not put a tall sheet in a `formSheet` route: when the content is taller than the medium detent, iOS shows a full-height card over a grey strip of the previous screen. Without a route, use `ModalSheet` with the default presentation.

## Accessibility

The sheet is modal for screen readers (accessibilityViewIsModal), the title is a header, the close button reads "Close" (closeLabel to localize), and the scrim closes it too.
