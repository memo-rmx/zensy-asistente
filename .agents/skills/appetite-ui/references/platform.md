<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Platform layer

`AppetiteProvider` takes `platform: "ios" | "material"`. It defaults to the device: Android is
`material`, iOS (and the web) is `ios`. Pass it to make one app look the same everywhere, or nest a
provider to switch a subtree.

```tsx
<AppetiteProvider platform="material">...</AppetiteProvider>
const { platform } = useAppetiteTheme();   // "ios" | "material"
```

What the platform changes:

- **Tokens from the Figma Platform collection** (`tokens.platform.*`): touch target 44 pt on iOS,
  48 dp on Material; bar heights; list row minimum; corner radii of controls, cards, sheets and
  dialogs; switch track size (table below).
- **Conventions tokens cannot express**, inside the components: Button and Chip press to Figma's
  Pressed colors on iOS and show Material press feedback (the content color at 10 %) on Material: a
  native ripple on an Android device, a state layer on an iOS device that previews `platform="material"`.
  Controls with no Figma Pressed variant (Navigation, Tabs, Segmented Control, Search mic and clear, the
  Prompt Composer's round buttons, the Tooltip info button, the Top Bar avatar button) ripple the same way on
  an Android device with the Material convention and show nothing on iOS. The other components follow
  Figma's Pressed values on both platforms, because their Figma components have no platform values.

Rules for your own code:

- Branch on `theme.platform`, never on `Platform.OS`. The one exception is native-only behaviour (a
  text engine quirk, haptics, ripples): mark the line `// native-only: <why>`.
- Grow small touch targets with `hitSlop` to `tokens.platform.minTouchTarget`.
- Background blur is for glass surfaces only: Top Bar `glass` uses `expo-blur`, a peer dependency that Expo
  Go and every Expo SDK include. Scrims (Modal Sheet, Action Sheet) dim and do not blur. iOS needs nothing
  else. On Android wrap the content that sits behind the bar in `<BlurTarget style={{ flex: 1 }}>` and keep
  the bar outside it; without a `BlurTarget` Android draws no blur. `BlurTarget` is the only blur export.

Platform conventions (what adapts, what stays the brand): a platform difference is allowed for three reasons
only, the OS contract (Back, swipe to dismiss, keyboard return keys, safe areas), the user's settings (Reduce
Motion, font size, dark mode, touch feedback) and native touch feedback. Colors, radii, type, layout, icons and
component shapes are identical on both platforms. What the library does for you, and what the app does:

| Concern | Library | Your app |
| --- | --- | --- |
| Android Back, predictive back | Modal, Modal Sheet, Action Sheet call `onClose` (React Native `onRequestClose`); a toast never takes Back | Keep `open` true to refuse a close. Test with `android.predictiveBackGestureEnabled` before turning it on. |
| Sheet drag and escape | A drag down on the handle (Modal Sheet), the header or the whole card (Action Sheet) asks `onClose`, past 25 % of the height or 0.5 px/ms; the sheet springs back if `open` stays true; VoiceOver two-finger Z (iOS) calls `onClose`; scrim tap too | Confirm unsaved changes in `onClose`. |
| Sheet height, keyboard | At most the screen height minus the top inset and 16 pt; the content slot (rows in Action Sheet, children in Modal Sheet and Modal) scrolls when it would overflow; the sheet rises with the keyboard | Nothing for the library's own sheets. Own screens: iOS `KeyboardAvoidingView behavior="padding"`; on Android with edge-to-edge react-native-keyboard-controller or the `Keyboard` events. |
| Safe areas, edge-to-edge | Sheets pad their bottom by `max(Figma padding, bottom inset)`; the dialog stays between the insets. Without `safeAreaInsets` it uses Figma's safe areas (iOS 34, Android 24). | Pass `safeAreaInsets` to `AppetiteProvider` once. Top Bar below the top inset, Navigation and Toolbar above the bottom inset. |
| Reduce Motion | Sheets fade instead of sliding; Skeleton, Progress Ring and Typing Indicator stop moving; the button loading arc keeps spinning on purpose | Check `AccessibilityInfo.isReduceMotionEnabled()` in your own animations. |
| Keyboard | Text Input password: `autoCapitalize` none, no correction, `autoComplete="current-password"`, iOS `textContentType="password"`; Search: `returnKeyType="search"`, no capitalization, no correction | `returnKeyType` per field, `onSubmitEditing`, `submitBehavior="submit"`, `keyboardShouldPersistTaps="handled"`, `keyboardDismissMode="on-drag"` (`"interactive"` is iOS only). iOS number pads have no Return key: dismiss on a tap outside. |
| Text selection | AI Message text is selectable on both platforms; inputs keep the native menu | `selectable` on a `Text` where users must copy (order ids, codes). |
| iOS Large Content Viewer | Navigation tabs, the Compact Button and the Top Bar avatar button show their label on long press at larger text sizes | Nothing. |
| Pickers and Select | `DatePicker`, `TimePicker`, `ColorPicker`, the same on both platforms | Or the system date and time picker (`@react-native-community/datetimepicker` or `@expo/ui`); Select = `ModalSheet` plus `List` `trailing="radio"` rows. |
| Overscroll | Left to each OS | Never `bounces={false}` or `overScrollMode="never"`. |
| Scroll to top | Navigation calls `onValueChange` on every tap, including the active tab | iOS: `scrollsToTop={false}` on secondary scroll views; scroll to top on tab re-tap. |
| Switch, checkbox, radio placement | `List` puts the control in its trailing slot on both platforms (`trailing="toggle" \| "radio" \| "checkbox"`); the whole row is the hit area, with role `switch`, `radio` or `checkbox`. | Toggle in a settings row (outside a row: a Button that acts as a toggle); radio group = one `List` row per option; multi-select = rows. |
| Tap targets and gesture edges | Toggle, Checkbox and Radio grow their hit area to `platform/min-touch-target` (44 iOS, 48 Material) with `hitSlop`. | Do the same for your own small pressables (`hitSlop`). Keep controls and Sliders off the side edges (iOS back swipe, Android gesture navigation) and out of the bottom gesture bar: keep the screen padding and the bottom inset. |
| Pull to refresh | Nothing: use React Native's `RefreshControl` (native on both). | `tintColor={t.colors.fgSoft500}`, `colors={[t.colors.brandBase]}`, `progressBackgroundColor={t.colors.bgRaised}`; `title` only on iOS (branch on `theme.platform`), `progressViewOffset` on Android when a Top Bar overlaps the list. |
| Toast host | `ToastProvider` + `useToast()`: one toast at a time, the rest queue; same `id` updates instead of adding; `top` on iOS, `bottom` on Material, `insets` plus 16 pt from the edge; 4 s, 10 s with an action, `Infinity` stays; timer pauses on touch; swipe to dismiss; Reduce Motion removes the slide; Android live region, iOS `announceForAccessibility`; never takes Back. | Mount it once inside `AppetiteProvider`; pass `insets` from `useSafeAreaInsets()` or a tab bar's height. |
| Press feedback | iOS: Figma's Pressed colors where Figma has them, nothing elsewhere. Android device with the Material convention: a native ripple (`android_ripple`, the content color at 10 %, clipped to the control's shape) on Button, Chip, Segmented Control, Tabs, Navigation, Search mic and clear, the Prompt Composer's round buttons, the Tooltip info button and the Top Bar avatar button. Components with a Figma Pressed variant (List, the cards, Toggle, Checkbox, Radio) keep it on both. | Do not add ripples by hand. A pressable of your own: `Pressable android_ripple={{ color }}` inside a `View` with the radius and `overflow: 'hidden'` (React Native does not clip a ripple to `borderRadius`), and mark the line `// native-only: android_ripple`. |
| Haptics | Selection feedback, on by default, on Toggle, Checkbox, Radio, List rows with them, Segmented Control, Chip, the Vertical Card favorite and Slider steps (once per step, a firmer tick at the ends; none for a continuous slider). iOS: `expo-haptics` selection. Android: `performAndroidHapticsAsync` (Toggle_On or Toggle_Off, Segment_Tick, Segment_Frequent_Tick from API 34, Context_Click from 23 to 33, nothing below; Gesture_End, Confirm and Reject from API 30). At most one every 40 ms. Peer dependency `expo-haptics` (`npx expo install expo-haptics`). | `useHaptics().notify('success' \| 'warning' \| 'error')` for outcomes the user waits for (a payment, a refused form), never for taps. `<AppetiteProvider haptics={false}>` switches everything off: offer users the same setting. |

Dark mode: the provider follows the system color scheme. `colorScheme="light" | "dark"` overrides
it for the app or a subtree. Every color token has a light and a dark value (see tokens.md).

Dark mode and the status bar in an Expo app: `app.json` needs `"userInterfaceStyle": "automatic"` (`"light"`
hides the system scheme from the app, and the provider never turns dark). The library draws no status bar: set
it from the resolved scheme, `const { scheme } = useAppetiteTheme();` then
`<StatusBar style={scheme === 'dark' ? 'light' : 'dark'} />` (`expo-status-bar`), so a `colorScheme` override
keeps the icons readable.

Bridge mode: `bridge="brand" | "system"` picks Platform Bridge values (`tokens.m3.*`, `tokens.ios.*`):
`brand` maps the platform roles to Appetite colors, `system` to the stock iOS and Material palettes.
