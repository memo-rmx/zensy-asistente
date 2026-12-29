<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Tabs (`Tabs`)

Figma: Tabs `215:1212`. Source: `src/components/Tabs.tsx`.
`import { Tabs } from '@appetite-ui/react-native';`

Tabs switch between sibling views of the same screen, such as Overview, Details and Reviews. They do not change the top-level destination: that is Navigation.

## Figma property → prop

Size → `size` ('small' or 'default', default 'default'); Tabs → length of `items` (2 to 5); selector Active → `value` (the active key) + `onValueChange` (not called on re-tapping the active tab, like Segmented Control); selector text → `items[].label` (with `items[].key`); selector Icon + Icon Swap → `items[].icon`; also `accessibilityLabel` (the tab list), `items[].accessibilityLabel`, `style`, `testID`. **Native** (SwiftUI `AppetiteTabs`, Flutter `Tabs` (also `AppetiteTabs`), Compose `AppetiteTabs`): Size → `size` (SwiftUI `.default` / `.small`, Flutter `TabsSize.standard` / `.small`, Compose `TabsSize.Default` / `Small`); Tabs → length of `items` (`AppetiteTabsItem` / `TabsItem`: `key`, `label`, `icon` (Icon + Icon Swap, an icon slot), `accessibilityLabel`); selector Active → `value` + `onValueChange`; also `accessibilityLabel` (SwiftUI, Flutter) and Compose `modifier`

## Usage

```tsx
import { Tabs } from '@appetite-ui/react-native';

const [section, setSection] = useState('overview');
<Tabs
value={section}
onValueChange={setSection}
items={[
    { key: 'overview', label: 'Overview' },
    { key: 'details', label: 'Details' },
    { key: 'reviews', label: 'Reviews' },
]}
accessibilityLabel="Product sections"
/>
<Tabs size="small" value={tab} onValueChange={setTab} items={[{ key: 'home', label: 'Home', icon: 'house' }, { key: 'saved', label: 'Saved', icon: 'bookmark' }]} />
```

The strip fills the width it is given (340 pt in Figma) and the tabs share it equally. Render the content of the active tab yourself, below the strip; `Tabs` only draws the strip and reports taps.

**Do:** Switch between sibling views of one screen.

**Don't:** Use it for top-level destinations; that is Navigation.

SwiftUI (`AppetiteTabs`):

```swift
AppetiteTabs(items: [AppetiteTabsItem(key: "all", label: "All"), AppetiteTabsItem(key: "unread", label: "Unread")],
             value: filter) { filter = $0 }
```

Jetpack Compose (`AppetiteTabs`):

```kotlin
AppetiteTabs(items = listOf(TabsItem(key = "all", label = "All"), TabsItem(key = "unread", label = "Unread")),
    value = filter, onValueChange = { filter = it })
```

Flutter (`Tabs`):

```dart
Tabs(items: const <TabsItem>[TabsItem(key: 'all', label: 'All'), TabsItem(key: 'unread', label: 'Unread')],
    value: filter, onValueChange: (String key) => filter = key)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `items` (required) | readonly TabsItem[] |  | The tabs, two to five (Figma Tabs{2, 3, 4, 5}). They share the width equally and their labels wrap to two lines whenever they do not fit, at any text size. Figma draws no scrolling strip, so there is none. |
| `value` (required) | string |  | Key of the active tab (Figma selector Active). Controlled. A key that is not in `items` marks no tab. |
| `onValueChange` (required) | (key: string) => void |  | Called with the key of the tapped tab. Not called when the active tab is tapped again. |
| `size` | 'small' \| 'default' | 'default' | Figma Size. Default 'default'. |
| `accessibilityLabel` | string |  | Names the tab list for screen readers (for example "Order status"). The tabs are named by their labels. |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins, position). The strip fills the width it is given. |
| `testID` | string |  |  |

Each item is `{'{ key, label, icon?, accessibilityLabel? }'}`: `key` identifies the tab (unique) and is what `value` and `onValueChange` carry, `label` is its text, `icon` an icon name or element, `accessibilityLabel` an optional screen reader label.

## Figma mapping

Every property of Tabs 215:1212 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` Small \| Default | `size` (`'small'` \| `'default'`, default `'default'`) |
| `Tabs` 2 \| 3 \| 4 \| 5 | the length of `items` |
| _Tabs Selector `Active` | `value` (the active tab's key) + `onValueChange` |
| _Tabs Selector text "Option" | `items[].label` (and `items[].key`, which identifies the tab) |
| _Tabs Selector `Icon` + `Icon Swap` | `items[].icon` (an icon name or an element; omitted = Icon off) |

Figma exposes the size and the tab count; the text, the active state and the icon live on the nested selector, so in code they are fields of each item. Every variant of the set turns the selector's Icon off, and the nested instance is exposed so a designer can turn it on per tab; `items[].icon` is that switch. Measured against the standalone selectors (215:1346 to 215:1361) the icon is 16 pt with a 1.5 pt stroke, 6 pt left of the label.

## SwiftUI, Flutter and Compose

The same strip as copy-in source in each native package.

| Figma property | SwiftUI `AppetiteTabs` | Flutter `Tabs` (also `AppetiteTabs`) | Compose `Tabs` |
| --- | --- | --- | --- |
| `Size` | `size` (.default, .small) | `size` (TabsSize.standard default, small) | `size` (TabsSize.Default, Small) |
| `Tabs` | `items: [AppetiteTabsItem]`, two to five | `items: List<TabsItem>` | `items: List<TabsItem>` |
| Selector `Active` | `value` + `onValueChange` | `value` + `onValueChange` | `value` + `onValueChange` |
| Selector text | `key`, `label` of the item | `key`, `label` | `key`, `label` |
| Selector `Icon` + `Icon Swap` | item `icon` (`.glyph(.circle)`) | item `icon` (`AppetiteIconSlot.name`) | item `icon` (`AppetiteIconSlot.Named`) |
| (screen reader) | `accessibilityLabel`, item `accessibilityLabel` | `accessibilityLabel`, item `accessibilityLabel` | item `accessibilityLabel`, `modifier` |

`onValueChange` is not called when the active tab is tapped again. The label grows up to 1.353 times the system text size; above the default size it wraps to two lines instead of truncating, as in React Native. Files: `packages/swiftui/components/AppetiteTabs.swift`, `packages/flutter/lib/components/tabs.dart`, `packages/compose/components/src/main/kotlin/com/appetiteui/components/Tabs.kt`.

## Platform

The same strip on iOS and Material, as in the Figma component, which binds no platform values. Tabs are 48 pt (Default) or 36 pt (Small) tall; Small grows to `platform/min-touch-target` (44 pt on iOS, 48 dp on Android) with `hitSlop` on each tab and on the strip. The 1 pt hairline under the strip is Figma's outside stroke: it takes no layout space, so the content below the strip may cover it. Figma defines no Pressed, Focused or Disabled state, so there is no press feedback, focus ring or `disabled` prop. The underline slides to the tapped tab (`motion/duration/base`, `motion/easing/standard`) and jumps with Reduce Motion on.

`Platform behaviour.` On an Android device with convention `material` a tab draws a native ripple of its label color at M3's pressed opacity (10 %), a rectangle over the tab; on an iOS device that previews `platform="material"` it shows the Material state layer, and iOS shows no pressed feedback (Figma draws none). Tabs play no haptics: they switch content, not a value.

## Accessibility

The strip is a tablist, optionally named with `accessibilityLabel`. Each tab has role tab, its label (or `items[].accessibilityLabel`) and the selected state. Tapping the active tab again does nothing and does not call `onValueChange`. Labels stay on one line and end with an ellipsis when a tab is too narrow, so keep them short.
