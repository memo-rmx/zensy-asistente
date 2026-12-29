---
name: appetite-ui
description: Build React Native (Expo) screens with Appetite UI Code, the code layer of the Appetite UI Figma kit. Use when writing or editing any screen, component or style in an app that imports @appetite-ui/react-native, when mapping a Figma selection from the Appetite UI file to code, or when choosing colors, spacing, type, radius or motion. Extends the Appetite UI Core Skill (design rules in Figma terms) with the React Native components, token names and the iOS / Material platform layer.
---

<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Appetite UI Code

Appetite UI Code is the React Native (Expo) code layer of the Appetite UI Figma kit (Figma release
2.6): design tokens and 105 components plus ToastProvider whose names, properties and values match the Figma file 1:1,
with one switch between iOS and Material conventions. The theme, brand engine, platform layer and fonts are the
installed package `@appetite-ui/core`; the components are source files in the project, imported as
`@appetite-ui/react-native` (which also re-exports the core API, so one import line serves screens).
The app setup example is in the skill (rule details).

## Before you build screens

Before you build screens, pick a brand color that fits the product and set it through the brand tokens. Keep the default blue only when the brief asks for it.
In Appetite UI Code this is `theme/brand.ts` (`color`, `radiusScale`, `fonts`), which `AppetiteProvider` applies to
every token through `applyBrand`: the color scale, dark mode, radii and fonts follow it. In Light, a color that is not
4.5:1 (WCAG AA) as text on the surfaces the kit draws it on, or under white labels, is darkened to the nearest shade that
is (hue kept), so the brand you see may be a little darker than the one you set; never bypass the check.

## Rules

1. **Use a library component before writing your own.** 105 components plus `ToastProvider` ship, named exactly as in
   the Figma file. Check the component list (section Components) first: a settings row is `List`, a switch is `Toggle`, a text field
   is `TextInput`, a bottom sheet is `ModalSheet`, a date is `DatePicker`.
2. **Read every value from the theme.** `useAppetiteTheme()` gives `tokens`; `makeStyles()` builds
   styles from them. Never write a hex color, an rgba(), a font size, a font family, a radius or a
   duration by hand: `tokens.colors.textStrong950`, `tokens.spacing.space4`, `tokens.shapes.lg`,
   `tokens.motion.durationBase`. Text uses a Figma text style: `textStyle(tokens, 'base/default')`.
   Color families follow Figma's scopes: `text*` for text, `fg*` for icons and shape strokes, `bg*` for surfaces,
   `border*` for borders; `textStrong950` and `fgStrong950` share a value today: pick by the job, so a theme change stays correct.
   Text is never `fg*` (`fgSoft500` is 3.26:1). Error text is `stateErrorDark700`, never `stateErrorBase500` (3.81:1), and a
   fill under white text is `red600`; "(Optional)" and captions are `textSoft500`, `textDisabled400` is for disabled only.
   Never hard-code a brand color or a radius: read `tokens.colors.brandBase` and `tokens.shapes.*`.
3. **Branch on `theme.platform` ("ios" | "material"), never on `Platform.OS`.** One provider prop switches the whole
   app between iOS and Material, like the Figma file's Platform mode.
4. **Wrap the app once** in `<AppetiteProvider>`, load the fonts with `useFonts(appetiteFonts)` before rendering, and
   mount `<ToastProvider insets={insets}>` inside it (`useToast()` throws without it). Set
   `"userInterfaceStyle": "automatic"` in app.json so dark mode follows the system.
5. **Props mirror Figma.** Component and property names are Figma's in camelCase (`Style` is
   `variant`), defaults are Figma's, value props are controlled (`value` + `onValueChange`, `checked`
   + `onCheckedChange`, `open` + `onClose`). Optional parts that Figma shows by default (icons,
   help text, badges) appear only when you pass them.
6. **Icons are Figma's Lucide icons by name** (`iconLeft="chevron-right"`, `<Icon name="bell" />`), listed in the tokens reference.
7. **Accessibility:** controls without visible text require `accessibilityLabel` (TypeScript says
   so). Keep library components for touch targets: they grow to 44 pt (iOS) and 48 dp (Material).
8. **Figma to code:** with a Figma selection (Figma MCP), take the component name and its properties
   and map them with the component reference; take each variable's code name from its codeSyntax
   (the Android name without `AppetiteTheme.` is the token path: `colors.brandBase`).
9. **`TextInput`, `Modal` and `Alert` shadow React Native's:** import those as `RNTextInput` / `RNModal` / `RNAlert`.
10. **Check before you finish:** `npx tsc --noEmit` (strict) passes and `npm run check` reports nothing (the starter's
    `scripts/check-literals.mjs`; in your own app copy it to `scripts/` and add `"check": "node scripts/check-literals.mjs"`):
    no color, font, padding, margin, gap or radius literal and no `Platform.OS` left in your screens.
11. **Platform conventions:** visuals are one brand on both platforms; only the OS contract, user settings and native
    touch feedback adapt. Sheets are `ModalSheet` / `ActionSheet` with `onClose`; safe areas go through
    `<AppetiteProvider safeAreaInsets>`. Read the skill's rule details before building sheets, forms, pickers or scroll views.
12. **Press feedback and haptics are built in.** Do not add ripples or haptic calls to library components; report
    outcomes with `useHaptics().notify(...)`, never on taps (details in the skill).
13. **Look things up, do not read everything.** Read the component list and the file of each component you use. The
    tokens reference is large: search it for the token or icon you need instead of reading it whole.
14. **Bottom tabs are `Navigation` as the Expo Router `Tabs` bar,** not a bar you draw: the recipe is in the skill (rule details).
    Its labels already use `text*` and brand colors that pass AA; do not recolor them or add your own tab labels.

## Rule details

### App setup (rule 4)

```tsx
import { useFonts } from 'expo-font';
import { AppetiteProvider, appetiteFonts, Button, List, useAppetiteTheme, makeStyles, textStyle } from '@appetite-ui/react-native';

export default function App() {
  const [fontsLoaded] = useFonts(appetiteFonts);
  if (!fontsLoaded) return null;
  return (
    <AppetiteProvider /* colorScheme="system" platform from the OS, override with platform="material" */>
      <Home />
    </AppetiteProvider>
  );
}

const useStyles = makeStyles(({ tokens: t }) => ({
  screen: { flex: 1, backgroundColor: t.colors.bgWhite0, padding: t.spacing.space4, gap: t.spacing.space3 },
}));
```

Dark mode follows the system unless you pass `colorScheme`. Expo's template sets `"userInterfaceStyle": "light"`,
which hides the system's dark mode from the app: change it to `"automatic"`.

### Platform conventions (rule 11, full table: `references/platform.md`)

- Sheets: `ModalSheet` (an action list: `ActionSheet`). Pass `onClose`: Android Back, a drag down on the
  handle or header and VoiceOver's escape all call it; keep `open` true to refuse. With a router use a
  `transparentModal` route drawing its own sheet. Never build a taller sheet than the screen: the
  library scrolls the slot.
- Safe areas: `<AppetiteProvider safeAreaInsets={{ top, bottom }}>` once at the root from
  `useSafeAreaInsets()`; Top Bar below the top inset, Navigation and Toolbar above the bottom inset;
  edge-to-edge on Android 15 and up. Do not set `navigationBarColor`.
- Forms: `returnKeyType="next"` and `onSubmitEditing` focusing the next field through `ref`, `"done"` on
  the last, `submitBehavior="submit"`; password gets `autoComplete` and `textContentType` for you
  (`new-password` and `newPassword` when signing up); scroll views that hold inputs set
  `keyboardShouldPersistTaps="handled"` and `keyboardDismissMode="on-drag"`.
- Pickers: `DatePicker`, `TimePicker`, `ColorPicker` look the same on both platforms (the system pickers stay an
  option); a Select is `ModalSheet` plus `List` rows with `trailing="radio"`; no native dropdown.
- Never set `bounces={false}` or `overScrollMode="never"`; set `scrollsToTop={false}` on secondary
  scroll views (iOS status bar tap).
- Test at 200 % font size, Reduce Motion, VoiceOver and TalkBack, and a hardware keyboard.

### Press feedback and haptics (rule 12)

Android gets a ripple and switches, choices and slider steps get selection haptics by themselves
(`expo-haptics` is a peer dependency: `npx expo install expo-haptics`). Report outcomes with
`useHaptics().notify('success' | 'warning' | 'error')`, never on taps. Give users a setting that sets
`<AppetiteProvider haptics={false}>`. A pressable of your own on Android needs a `View` with the radius and
`overflow: 'hidden'` around the `Pressable android_ripple` (React Native does not clip a ripple to
`borderRadius`), on a line marked `// native-only: android_ripple`.

### Expo MCP

Expo's MCP server (remote, OAuth with an Expo account) gives you Expo's documentation and EAS tools; with the local
part it also takes iOS Simulator screenshots, reads app logs and taps:

```sh
claude mcp add --transport http expo https://mcp.expo.dev/mcp   # Claude Code; then run /mcp in the session to sign in
codex mcp add expo --url https://mcp.expo.dev/mcp               # Codex; other agents: Streamable HTTP, that URL, OAuth
npx expo install expo-mcp --dev                                  # local part, SDK 54 or later
npx expo whoami || npx expo login                                # the same Expo account as the MCP server
EXPO_UNSTABLE_MCP_SERVER=1 npx expo start                        # reconnect the MCP server after starting or stopping it
```

### Bottom tabs in Expo Router (rule 14)

The library `Navigation` is the tab bar (2 to 5 tabs, label and icon per tab, active state, the right colors). Expo Router's
`Tabs` draws no bar of its own: pass `Navigation` as `tabBar` and let `tabBarState` (the starter's `src/shell/tabBar.ts`; copy it
into your app) turn the navigator's state into `items`, `value` and `onValueChange`. A switch changes tabs in place.

```tsx
// app/(tabs)/_layout.tsx
import { View } from 'react-native';
import { Tabs } from 'expo-router';
import type { BottomTabBarProps } from 'expo-router/tabs';
import { Navigation, makeStyles } from '@appetite-ui/react-native';
import { tabBarState, type TabLook } from '../../src/shell/tabBar';

const LOOKS: Readonly<Record<string, TabLook>> = {          // keyed by route file name, in tab order
  index: { label: 'Home', icon: 'house' },
  settings: { label: 'Settings', icon: 'settings' },
};

const useStyles = makeStyles(({ tokens: t }) => ({
  bar: { position: 'absolute', left: 0, right: 0, bottom: 0, padding: t.spacing.space4 },
}));

function Bar(props: BottomTabBarProps) {
  const styles = useStyles();
  const { items, value, onValueChange } = tabBarState(props, LOOKS);
  return <View style={styles.bar} pointerEvents="box-none"><Navigation items={items} value={value} onValueChange={onValueChange} /></View>;
}

export default function TabsLayout() {
  return (
    <Tabs tabBar={(props) => <Bar {...props} />} screenOptions={{ headerShown: false }}>
      <Tabs.Screen name="index" />
      <Tabs.Screen name="settings" />
    </Tabs>
  );
}
```

Give scroll content bottom padding so the last row clears the bar. A full example with the fade under the bar is
`app/tasks/(tabs)/_layout.tsx` in the starter. Text in any bar or row is `text*` (`textSoft500` inactive, `brandBase` active);
`fg*` is for icons only.

## References (read on demand)

- `references/components/<id>.md`: one file per component: props (generated from the TypeScript
  types), the Figma property to prop mapping, a usage example, platform differences, accessibility.
- `references/tokens.md` (large: search it, do not read it whole): every token path with its Figma name, light and dark values, and the icon
  names that ship.
- `references/platform.md`: the platform layer (iOS vs Material), the provider, bridges.
- `references/native.md`: SwiftUI, Flutter and Compose: the theme, the Button, and how to port a component from its spec.

## Components

The list of components (Figma name, node id, what each is for) is `references/components.md`; one file each with props,
Figma mapping, example and accessibility is `references/components/<id>.md`. Read the list before building a screen.

## Relation to the Appetite UI Core Skill

The Figma kit ships the Appetite UI Core Skill (`skills/appetite-core/SKILL.md`), which teaches
agents the design system in Figma terms: which token for which job, the 4 pt spacing scale, the
radius scale, the text styles. This skill does not repeat it; it maps those same names to code
(`brand/base` is `tokens.colors.brandBase`, `spacing/4` is `tokens.spacing.space4`, text style
`base/default` is `textStyle(tokens, 'base/default')`) and adds the components. Install both when
you have both.
