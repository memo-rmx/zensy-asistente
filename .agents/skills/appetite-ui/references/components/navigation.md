<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Navigation (`Navigation`)

Figma: Navigation `8015:2800`. Source: `src/components/Navigation.tsx`.
`import { Navigation } from '@appetite-ui/react-native';`

Navigation switches between the top-level sections of an app. It is the floating pill from the Figma component; you place it above the bottom safe area.

## Figma property → prop

Tabs → length of `items`; tab Active → `value` (key) + `onValueChange`; tab Label → `items[].label`; tab Icon Swap → `items[].icon`; tab Badge → `items[].badge`

## Usage

```tsx
import { Navigation } from '@appetite-ui/react-native';

const [tab, setTab] = useState('home');
<Navigation
value={tab}
onValueChange={setTab}
items={[
    { key: 'home', label: 'Home', icon: 'house' },
    { key: 'search', label: 'Search', icon: 'search' },
    { key: 'inbox', label: 'Inbox', icon: 'inbox', badge: true },
    { key: 'profile', label: 'Profile', icon: 'user' },
]}
style={{ position: 'absolute', left: 16, right: 16, bottom: insets.bottom }}
/>
```

**Do:** Switch between three to five top-level sections, above the bottom safe area.

**Don't:** Use it for views of the same screen; that is Tabs.

SwiftUI (`AppetiteNavigation`):

```swift
AppetiteNavigation(items: [
    AppetiteNavigationItem(key: "home", label: "Home", icon: .glyph(.house)),
    AppetiteNavigationItem(key: "inbox", label: "Inbox", icon: .glyph(.inbox), badge: true),
    AppetiteNavigationItem(key: "profile", label: "Profile", icon: .glyph(.user)),
], value: tab) { tab = $0 }
```

Jetpack Compose (`AppetiteNavigation`):

```kotlin
AppetiteNavigation(items = listOf(
    NavigationItem(key = "home", label = "Home", icon = AppetiteIconSlot.Named("house")),
    NavigationItem(key = "inbox", label = "Inbox", icon = AppetiteIconSlot.Named("inbox"), badge = true),
    NavigationItem(key = "profile", label = "Profile", icon = AppetiteIconSlot.Named("user")),
), value = tab, onValueChange = { tab = it })
```

Flutter (`Navigation`):

```dart
Navigation(items: const <NavigationItem>[
NavigationItem(key: 'home', label: 'Home', icon: AppetiteIconSlot.name('house')),
NavigationItem(key: 'inbox', label: 'Inbox', icon: AppetiteIconSlot.name('inbox'), badge: true),
NavigationItem(key: 'profile', label: 'Profile', icon: AppetiteIconSlot.name('user')),
], value: tab, onValueChange: (String key) => tab = key)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `items` (required) | readonly NavigationItem[] |  | The tabs, two to five (Figma Tabs{2, 3, 4, 5}). |
| `value` (required) | string |  | Key of the active tab (Figma Active). Controlled. |
| `onValueChange` (required) | (key: string) => void |  |  |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins, position). The pill fills the width it is given. |
| `testID` | string |  |  |

## Figma mapping

Every property of Navigation 8015:2800 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Tabs` 2 \| 3 \| 4 \| 5 | the length of `items` |
| _Navigation Label `Active` | `value` (the active item's key) + `onValueChange` |
| _Navigation Label `Label` | `items[].label` |
| _Navigation Label `Icon Swap` | `items[].icon` |
| _Navigation Label `Badge` | `items[].badge` |

Figma exposes only the tab count; labels, icons and badges are properties of the nested tab, so in code they are fields of each item.

## Platform

The same floating pill on iOS and Material, as in the Figma component (no platform values). Tabs are 58 pt tall, above both touch minimums.

`Platform behaviour.` On iOS each tab shows its label in the Large Content Viewer (long press) for users with a larger text size, because the bar does not grow with text. Place the bar above the device's bottom inset (edge-to-edge on Android 15 and up draws the app under the system navigation bar). Pressing the active tab again still calls `onValueChange`, so an app can scroll to top or pop to root, the iOS tab re-tap convention.

`Platform behaviour.` On an Android device with convention `material` a tab draws a native ripple of its label color at M3's pressed opacity (10 %), clipped to the tab's pill; on an iOS device that previews `platform="material"` it shows the Material state layer, and iOS shows no pressed feedback (Figma draws none). No haptics.

## Accessibility

The pill is a tablist; each tab has role tab, its label (plus ", new" with a badge) and the selected state.
