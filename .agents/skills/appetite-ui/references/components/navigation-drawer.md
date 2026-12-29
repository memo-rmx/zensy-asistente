<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Navigation Drawer (`NavigationDrawer`)

Figma: Navigation Drawer `15411:1094`. Source: `src/components/NavigationDrawer.tsx`.
`import { NavigationDrawer } from '@appetite-ui/react-native';`

Navigation Drawer holds the destinations that do not fit a bottom Navigation. It slides in from the leading edge over a scrim.

## Figma property → prop

Exports NavigationDrawerItem (Figma: _Drawer Item) and NavigationDrawerSection. Layout → composition, not a prop (V12): the top row → `title` + `onSearch` or `header`, the sections → `children` (NavigationDrawerSection `title`, `size` 'default' / 'small', `action`), the footer → `footer`, floating buttons over the Scroll Edge fade → `actions`; Slot → `children`; **not in Figma:** `open`, `onClose`, `presentation` ('modal' default, 'inline'), `closeLabel`, `searchLabel`, motion (sheet tokens, V13). Item: Size → `size` ('small' default); Trailing → `trailing` ('none' default) with `badge` text and `onMorePress` / `moreLabel`; State Pressed → runtime, Active → `active`, Accent → `accent`; Label → `label`; Icon + Icon Swap → `icon`; **not in Figma:** `expanded` (chevron-down) and `level` 1 (40 pt indent), Figma's instance overrides (V14)

## Usage

```tsx
import { NavigationDrawer, NavigationDrawerItem, NavigationDrawerSection } from '@appetite-ui/react-native';

<NavigationDrawer open={open} onClose={() => setOpen(false)} title="Menu" onSearch={search}>
<NavigationDrawerSection title="Library">
    <NavigationDrawerItem label="Home" icon="house" active onPress={goHome} />
    <NavigationDrawerItem label="Inbox" icon="inbox" trailing="badge" badge="3" onPress={goInbox} />
    <NavigationDrawerItem label="Projects" icon="folder" trailing="chevron" expanded onPress={toggle} />
    <NavigationDrawerItem label="Research notes" icon="file-text" level={1} onPress={openNotes} />
</NavigationDrawerSection>
</NavigationDrawer>
```

Figma's five Layouts (Sections, Compact, Profile, Slot, Workspace) are examples of what goes inside, not a property:
pass a `title` or your own `header`, sections as children, a `footer`, and floating
`actions` over a fade at the bottom. With `presentation="inline"` the surface is drawn in place
without the overlay.

**Do:** Use it for many destinations or workspaces that do not fit a bottom Navigation.

**Don't:** Put the three to five main sections only in the drawer; keep them in Navigation.

SwiftUI (`AppetiteNavigationDrawerItem`):

```swift
AppetiteNavigationDrawer(title: "Menu") {
    AppetiteNavigationDrawerSection("Library") {
        AppetiteNavigationDrawerItem("Home", icon: .glyph(.house), active: true) {}
        AppetiteNavigationDrawerItem("Inbox", icon: .glyph(.inbox), trailing: .badge, badge: "3") {}
    }
}
```

Jetpack Compose (`AppetiteNavigationDrawer`):

```kotlin
AppetiteNavigationDrawer(Modifier.height(480.dp), title = "Menu") {
    AppetiteNavigationDrawerSection(title = "Library") {
        AppetiteNavigationDrawerItem("Home", icon = AppetiteIconSlot.Named("house"), active = true, onPress = {})
        AppetiteNavigationDrawerItem("Inbox", icon = AppetiteIconSlot.Named("inbox"), trailing = NavigationDrawerItemTrailing.Badge, badge = "3", onPress = {})
    }
}
```

Flutter (`AppetiteNavigationDrawer`):

```dart
const AppetiteNavigationDrawer(
title: 'Menu',
presentation: NavigationDrawerPresentation.inline,
children: <Widget>[
    NavigationDrawerSection(
      title: 'Library',
      children: <Widget>[
        NavigationDrawerItem(label: 'Home', icon: AppetiteIconSlot.name('house'), active: true, onPress: openRecipe),
        NavigationDrawerItem(label: 'Inbox', icon: AppetiteIconSlot.name('inbox'), trailing: NavigationDrawerItemTrailing.badge, badge: '3', onPress: openRecipe),
      ],
    ),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` | string |  | The top row's title (Sections, Compact, Slot: "Appetite AI", "Chats"). Replaced by `header`. |
| `onSearch` | () => void |  | Shows the Search button in the top row. |
| `searchLabel` | string | "Search" | Screen reader name of Search. Default "Search". |
| `header` | ReactNode |  | Your own top block instead of the title row (Profile's account, Workspace's switcher). |
| `children` | ReactNode |  | Figma Slot: the scrolling content, usually NavigationDrawerSection and NavigationDrawerItem. |
| `footer` | ReactNode |  | A block pinned under the content (Slot's account row, Profile's utilities). |
| `actions` | ReactNode |  | Floating actions over the bottom scroll edge (Sections and Compact: Chat and Settings). |
| `open` | boolean |  | Shown or hidden. Ignored with presentation "inline". |
| `onClose` | () => void |  | Called by the scrim and Android's back button. |
| `presentation` | 'modal' \| 'inline' |  | "modal" (default) slides the drawer in over the app; "inline" draws only the surface where it is placed. |
| `closeLabel` | string | "Close" | Screen reader name of the scrim. Default "Close". |
| `style` | StyleProp<ViewStyle> |  | Layout only (height when inline). |
| `testID` | string |  |  |

## Figma mapping

Every property of Navigation Drawer 15411:1094 and its row _Drawer Item 12885:868, and the prop each maps to.

| Figma property | Code |
| --- | --- |
| `Layout` Sections, Compact, Profile, Slot, Workspace | composition: `title` and `onSearch` or `header`, `children`, `footer`, `actions` |
| `Slot` | `children` |
| _Drawer Item `Size` Default, Large, Small | NavigationDrawerItem `size` ('small' default, as in Figma) |
| _Drawer Item `Trailing` None, Chevron, More, Badge | `trailing` ('none' default), with `badge`, `onMorePress` and `moreLabel` |
| _Drawer Item `State` Pressed | runtime (the press) |
| _Drawer Item `State` Active, Accent | `active`, `accent` |
| _Drawer Item `Label`, `Icon` and `Icon Swap` | `label`, `icon` |
| instance overrides (chevron-down, 40 pt indent) | `expanded`, `level` |
| none in Figma | `open`, `onClose`, `presentation`, `closeLabel`, `searchLabel`, NavigationDrawerSection, `style`, `testID` |

## Platform

The same 300 pt surface on iOS and Material (the Figma component has no platform values), with no corners. Figma
defines no motion, so the drawer reuses the sheet motion: the scrim fades in, the surface slides in from the leading
edge with a spring, and both leave with the sheet exit; with Reduce Motion the surface fades instead of sliding. Small
rows are 44 pt, grown to 48 dp on Android. In a right-to-left layout it opens from the right.

## Accessibility

The open drawer is modal for screen readers; the scrim and the escape gesture close it. Items are buttons: Active is
announced as selected and a chevron row as expanded or collapsed. More is a separate button with its touch area grown
to the minimum.
