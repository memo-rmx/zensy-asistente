<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# ToastProvider (`ToastProvider`)

Figma: ToastProvider `215:1562`. Source: `src/components/ToastProvider.tsx`.
`import { ToastProvider } from '@appetite-ui/react-native';`

ToastProvider is the part Figma does not draw: where a Toast appears, how long it stays, what happens when a second one arrives, and how it is announced. Call useToast().show(...) anywhere below it.

## Figma property → prop

`useToast().show(options)`: Type → `type`, State → `state`, Title Edit → `title`, Description → `description`, Icon → `icon`, Link Button + its Text → `action` { text, onPress } (runs, then closes), Dismiss Icon → `dismissible` (default true); host-only (not in Figma): `id` (de-duplication), `duration` (ms, default 4000, 10000 with an `action`, `Infinity` keeps it), `onHide(reason)`, `accessibilityLabel`, `dismissLabel`, `testID`; `ToastProvider` props `placement` ('top'

## Usage

Wrap the app once, inside AppetiteProvider, and show toasts from anywhere below it.

```tsx
import { AppetiteProvider, ToastProvider, useToast } from '@appetite-ui/react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

function Root() {
const insets = useSafeAreaInsets();
return (
    <AppetiteProvider>
      <ToastProvider insets={insets}>
        <App />
      </ToastProvider>
    </AppetiteProvider>
);
}

function SaveButton() {
const toast = useToast();
return (
    <Button
      text="Save"
      onPress={() =>
        toast.show({
          id: 'saved',                       // showing 'saved' again updates this toast instead of adding one
          state: 'success',
          title: 'Note archived',
          description: 'It moves to Archive for 30 days.',
          action: { text: 'Undo', onPress: undoArchive },   // runs, then closes the toast; the toast stays 10 s
        })
      }
    />
);
}

// One line, longer than the default, and told when it went.
toast.show({ type: 'line', state: 'warning', title: 'Offline, changes sync later', duration: TOAST_DURATION.long, onHide: (reason) => log(reason) });
```

Only one toast is on screen at a time; the others wait in order. `useToast()` returns `show` (returns the toast's id), `dismiss(id?)` (the one with that id, queued or on screen; without an id, the one on screen) and `clear()` (the one on screen, and the queue). Outside a `ToastProvider` it throws.

**Do:** Mount it once near the root and show toasts through it.

**Don't:** Mount a provider per screen or draw a Toast by hand at a fixed position.

SwiftUI (`.appetiteToastProvider`):

```swift
AppetiteButton(text: "Save changes") { toasts.show(AppetiteToastOptions(title: "Changes saved", state: .success)) }
    .appetiteToastProvider(controller: toasts)
```

Jetpack Compose (`AppetiteToastProvider`):

```kotlin
AppetiteToastProvider(controller = toasts) {
    AppetiteButton(text = "Save changes", onPress = { toasts.show(ToastOptions("Changes saved", state = ToastState.Success)) })
}
```

Flutter (`AppetiteToastProvider`):

```dart
AppetiteToastProvider(controller: toasts, child: Button(text: 'Save changes',
    onPress: () => toasts.show(const ToastOptions(title: 'Changes saved', state: ToastState.success))))
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `placement` | 'top' \| 'bottom' | "top" on iOS, "bottom" on Material | Where toasts appear: the iOS convention is the top, Material's is the bottom (Figma has no placement). |
| `duration` | number | 4000 | Milliseconds on screen for a toast without its own `duration`. |
| `insets` | { top?: number; bottom?: number } | the platform's Figma safe area (iOS 59 / 34, Material 52 / 24) | Distance in points the toast keeps from the top and the bottom edge of the screen, before the 16 pt gap: the device's safe area, or a tab bar. |
| `children` (required) | ReactNode |  |  |

| Option | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Title Edit. |
| `type` | 'long' \| 'line' | "long" | Figma Type. With 'line' there is no description. |
| `description` | string |  | Figma Description (Type Long). |
| `state` | 'neutral' \| 'error' \| 'success' \| 'warning' \| 'info' | "neutral" | Figma State: a color tone that also picks the icon. |
| `icon` | boolean | true | Figma Icon. |
| `action` | { text: string; onPress: () => void } |  | Figma Link Button and its text. Pressing it runs `onPress` and closes the toast. |
| `dismissible` | boolean | true | Figma Dismiss Icon: the x that closes the toast. |
| `dismissLabel` | string | "Dismiss" | Screen reader label of the x. |
| `accessibilityLabel` | string | title and description | What screen readers announce. |
| `id` | string | a new id | De-duplication: showing an id that is on screen or queued updates that toast (and restarts its time) instead of adding another. |
| `duration` | number | provider `duration` (4000); 10000 with an `action` | Milliseconds on screen. `Infinity` keeps it until dismissed. `TOAST_DURATION.short` and `.long` hold 4000 and 10000. |
| `onHide` | (reason) => void |  | Called when the toast has gone; reason is 'timeout', 'dismiss' (the x), 'action', 'swipe' or 'api' (dismiss() or clear()). |
| `testID` | string |  |  |

## Figma mapping

Figma has no host. The Toast it draws is Toast 215:1562 (see the Toast page); show() takes its properties as options.

| Figma property (Toast) | Code |
| --- | --- |
| `Type` (Long, Line) | `type` of the options |
| `State` (Neutral, Error, Success, Warning, Info) | `state` |
| `Title Edit` | `title` |
| `Description` | `description` |
| `Icon` | `icon` |
| `Link Button` + its Text | `action` |
| `Dismiss Icon` | `dismissible` |
| (not in Figma: place, time, queue, swipe, announcement) | `placement`, `duration`, `insets` of the provider; `id`, `duration`, `onHide` of the options |

Figma 2.5 has no Toast on any application screen (the Tasks, Foodie and AI pages hold none, and the Toast examples page shows one alone), so it fixes no placement and no time. The host takes them from the platform and from Material's snackbar guidance, and every value is a prop you can change. The Toast itself is drawn exactly as Figma draws it, so its parity targets are the Toast's own.

## Platform

The place follows the convention; motion and time are the same.

| | ios | material |
| --- | --- | --- |
| Default placement | Top, under the status bar (like the system's banners) | Bottom, above the home indicator or navigation bar (Material's snackbar) |
| Distance from the edge | `insets`, default the Figma safe area (59 pt top, 34 pt bottom), plus 16 pt | The same with the Material safe area (52 dp top, 24 dp bottom), plus 16 dp |
| Enter | Drops 24 pt from its edge and fades in: 120 ms, Motion/toast/enter easing | The same |
| Exit | Lifts 12 pt toward its edge and fades out: 120 ms with the generic accelerate easing (Figma has no toast exit token) | The same |
| Time on screen | 4 s, 10 s with an action | The same |

Pass the device's real safe area as `insets` (from `react-native-safe-area-context`'s `useSafeAreaInsets()`), or the height of a tab bar you want to clear: `placement="bottom" insets={{ bottom: 102 }}`. The 16 pt gap is added to it. Override the default with `placement="top" | "bottom"`. The host is drawn inside the provider's view, so put the provider at the root of the app, as a full-screen view; a toast does not appear above a React Native `Modal`, which is a separate window. Touching a toast stops its time and releasing it resumes the rest. A swipe toward the edge it sits at, or to either side, sends it away; the distance and speed are a feel set in the source, not Figma values. With Reduce Motion on the toast does not travel and only fades.

## SwiftUI, Flutter and Compose

The same provider, queue and API in each native package.

| React Native | SwiftUI | Flutter | Compose |
| --- | --- | --- | --- |
| `<ToastProvider>` | `.appetiteToastProvider(controller:placement:duration:)` on the root view | `AppetiteToastProvider(controller, placement, duration, child)` | `AppetiteToastProvider(controller, placement, durationMillis) { }` |
| `useToast()` | `@Environment(\.appetiteToasts)` | `AppetiteToastProvider.of(context)` | `LocalAppetiteToasts.current` |
| `show(options)`, `dismiss(id?)`, `clear()` | `AppetiteToastController`: `show(_:)`, `dismiss(_:)`, `clear()` | `ToastController`: `show`, `dismiss([id])`, `clear` | `ToastController`: `show`, `dismiss(id)`, `clear` |
| `ToastOptions` | `AppetiteToastOptions` (`link` for `action`, `duration` in seconds) | `ToastOptions` (`link`, `Duration`) | `ToastOptions` (`link`, `durationMillis`) |
| `ToastHideReason` | `AppetiteToastHideReason` | `ToastHideReason` | `ToastHideReason` |

Same behavior as React Native: one toast at a time, the rest queued in order; showing an id that is on screen updates that toast (new text, fresh time, announced again), an id that is queued replaces its queued entry; `onHide` gets timeout, dismiss, action, swipe or api once the exit has finished, then the next toast enters. To show toasts from code outside the view tree (a view model), create the controller yourself and pass it to the provider; SwiftUI uses `AppetiteToastController.shared` when you pass none. The binding hosts (`.appetiteToast(isPresented:)`, `AppetiteToastHost`) stay for a single toast you control yourself. Files: `packages/swiftui/components/AppetiteToast.swift`, `packages/flutter/lib/components/toast.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/Toast.kt`.

## Accessibility

The toast is the Toast component: one element with role alert and a polite live region, labelled by the title and the description (or by `accessibilityLabel`), plus the link and the dismiss button as separate buttons with 44 pt (48 dp) hit areas. Android announces it through the live region. iOS does not announce a view that appears, so the host calls `AccessibilityInfo.announceForAccessibility` with the same label when a toast, or a new version of it, appears; this keys on the running OS, not on the theme's platform convention. Screen reader users never need the swipe: the x closes the toast and the action does its job. A toast with an action stays 10 s, because the person has to read it and reach the button; pass `duration` for more, or `Infinity` and your own dismiss. Reduce Motion: fade only. VoiceOver and TalkBack have not been run on it (UNVERIFIED).
