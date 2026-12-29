<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Breadcrumb (`Breadcrumb`)

Figma: Breadcrumb `169:1123`. Source: `src/components/Breadcrumb.tsx`.
`import { Breadcrumb } from '@appetite-ui/react-native';`

Breadcrumb shows where a screen sits in a deep hierarchy and lets people jump back to any level above it.

## Figma property → prop

Quantity → derived from `items.length`; item State → derived (the last item Active, the others Default); item Text + Edit Text → `items[].text` (left out: no text); item Icon (layout-dashboard, no swap) → `items[].icon` (IconName or element; left out: no icon); **not in Figma:** `items[].onPress` (earlier items are links, the last is never pressable), `items[].accessibilityLabel`, no pressed color, no wrap or truncation

## Usage

```tsx
import { Breadcrumb } from '@appetite-ui/react-native';

<Breadcrumb
items={[
    { text: 'Home', icon: 'layout-dashboard', onPress: () => router.navigate('home') },
    { text: 'Projects', onPress: () => router.navigate('projects') },
    { text: 'Tokens' },
]}
/>
```

The last item is the current page: it is drawn in the strong color and is never pressable. Keep the trail short on a phone;
the component does not wrap or truncate (a five-level trail is 668 pt wide in Figma), so put a long trail in a horizontal
ScrollView.

**Do:** Show the path of a deep drill-down, a few short levels, the current page last.

**Don't:** Use it instead of Back or the tab bar on a shallow screen; it is rare on mobile.

SwiftUI (`AppetiteBreadcrumb`):

```swift
AppetiteBreadcrumb([
    AppetiteBreadcrumbItem("Home", icon: .layoutDashboard, onPress: {}),
    AppetiteBreadcrumbItem("Projects", onPress: {}),
    AppetiteBreadcrumbItem("Tokens"),
])
```

Jetpack Compose (`AppetiteBreadcrumb`):

```kotlin
AppetiteBreadcrumb(
    listOf(
        BreadcrumbItem("Home", AppetiteIconSlot.Named("layout-dashboard"), onPress = {}),
        BreadcrumbItem("Projects", onPress = {}),
        BreadcrumbItem("Tokens"),
    ),
)
```

Flutter (`Breadcrumb`):

```dart
Breadcrumb(
items: <BreadcrumbItem>[
    BreadcrumbItem(text: 'Home', icon: const AppetiteIconSlot.name('layout-dashboard'), onPress: () {}),
    BreadcrumbItem(text: 'Projects', onPress: () {}),
    const BreadcrumbItem(text: 'Tokens'),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `items` (required) | readonly BreadcrumbItem[] |  | The trail, root first. The last one is the current page (Figma State=Active). Figma Quantity is its length. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). |
| `testID` | string |  |  |

## Figma mapping

Every property of Breadcrumb 169:1123 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Quantity` 2, 3, 4, 5 | derived: the length of `items` |
| _Breadcrumb Item `State` Default, Active | derived: the last item is Active, the others Default |
| _Breadcrumb Item `Text` + `Edit Text` | `items[].text` (left out: no text) |
| _Breadcrumb Item `Icon` (layout-dashboard) | `items[].icon`: an icon name drawn at 20 pt, or any element (left out: no icon) |
| none in Figma | `items[].onPress`, `items[].accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material (the Figma component has no platform values). Items are 20 pt tall with a gap of 8 pt
around each chevron-right separator (16 pt, fg/soft-500); the separators mirror in a right-to-left layout. Figma has no
pressed state for an item, so none is drawn; on iOS a pressed item scales down slightly like every press target. The
hit area grows to 44 pt (iOS) or 48 dp (Android) without changing the layout.

## Accessibility

Earlier items with `onPress` are links; the last item is text marked selected, the current page. An item
with only an icon needs `accessibilityLabel`. The separators are hidden from screen readers.
