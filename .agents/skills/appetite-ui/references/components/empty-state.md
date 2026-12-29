<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Empty State (`EmptyState`)

Figma: Empty State `13265:307`. Source: `src/components/EmptyState.tsx`.
`import { EmptyState } from '@appetite-ui/react-native';`

Empty State is the placeholder for a list or screen with nothing to show: no transactions yet, a failed load, a finished setup.

## Figma property → prop

Type → `type` ('info' default, 'error', 'success'); Title → `title`; Body → `body`; Show secondary + nested Secondary Button (Brand Weak lg) → `secondaryAction` ({ text, onPress }); Primary Button (Brand Filled lg, always shown, no property) → `primaryAction` ({ text, onPress }); Icon Swap (Type Info only) → `icon` (default 'wallet-minimal'; a type error on error and success); Error and Success badge (nested _Alert Status) → drawn from `type`; also `style`, `testID`

## Usage

Type defaults to info, like the Figma component. The component fills the width of its parent.

```tsx
import { EmptyState } from '@appetite-ui/react-native';

<EmptyState
title="No transactions yet"
body="Your activity will appear here once you make your first payment."
primaryAction={{ text: 'Add money', onPress: addMoney }}
secondaryAction={{ text: 'Go back', onPress: goBack }}   // leave it out for Show secondary=false
/>

<EmptyState type="error" title="Something went wrong" body="We couldn't load your data." primaryAction={{ text: 'Try again', onPress: retry }} />
<EmptyState type="success" title="You're all set" body="Your account is ready." primaryAction={{ text: 'Continue', onPress: next }} />

// Type info takes any icon (Figma Icon Swap): a name or your own element.
<EmptyState icon="search" title="No results" body="Try a different word." />
```

**Do:** Say what is missing and offer the one action that fixes it.

**Don't:** Show it while data is still loading; that is Skeleton.

SwiftUI (`AppetiteEmptyState`):

```swift
AppetiteEmptyState(title: "No saved recipes", body: "Recipes you save show up here.", icon: .glyph(.bookmark),
                   primaryAction: AppetiteEmptyStateAction(text: "Browse recipes") { browsing = true })
```

Jetpack Compose (`AppetiteEmptyState`):

```kotlin
AppetiteEmptyState(title = "No saved recipes", body = "Recipes you save show up here.", icon = AppetiteIconSlot.Named("bookmark"),
    primaryAction = EmptyStateAction("Browse recipes") { browseRecipes() })
```

Flutter (`EmptyState`):

```dart
const EmptyState(title: 'No saved recipes', body: 'Recipes you save show up here.',
    icon: AppetiteIconSlot.name('bookmark'), primaryAction: EmptyStateAction(text: 'Browse recipes', onPress: browseRecipes))
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `type` | 'info' \| 'error' \| 'success' | "info" | Figma Type. "info" draws the icon from `icon`. Default "info". / Figma Type. "error" draws the x badge, "success" the check badge. |
| `icon` | IconSlot \| undefined | "wallet-minimal" | Figma Icon Swap (Type Info only). An icon name draws the Figma icon at 36 pt, stroke 2.5, in brand/base. Default "wallet-minimal" (the Figma default). / Only Type Info has an Icon Swap: Error and Success use the fixed status icon. |
| `title` (required) | string |  | Figma Title. |
| `body` (required) | string |  | Figma Body. |
| `primaryAction` | EmptyStateAction |  | The first button (Button, Type Brand, Style Filled, Size lg). Figma always shows it. |
| `secondaryAction` | EmptyStateAction |  | Figma Show secondary + the second button (Button, Type Brand, Style Weak, Size lg). Leave it out for Show secondary=false. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). Colors and sizes come from the theme. |
| `testID` | string |  |  |

## Figma mapping

Every property of Empty State 13265:307 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Info, Error, Success | `type` 'info' \| 'error' \| 'success' (default 'info') |
| `Title` | `title` |
| `Body` | `body` |
| `Show secondary` | `secondaryAction` (set = on, left out = off) |
| `Icon Swap` (Type Info) | `icon` (icon name or element; default 'wallet-minimal'); a type error on error and success |
| Primary Button (Brand Filled lg, no property) | `primaryAction` { text, onPress } |
| Secondary Button (Brand Weak lg, controlled by Show secondary) | `secondaryAction` { text, onPress } |
| Error and Success badge (nested _Alert Status 125:490, 125:486, no property) | drawn from `type` |

Only Type Info has an Icon Swap: Error and Success nest the internal _Alert Status component (the x and the check) with no swap. The button texts are overrides on the nested Button instances, not Empty State properties, so code takes them from the actions. Figma has no property that hides the Primary button; code allows leaving `primaryAction` out for a screen with no next step. Figma's component is 345 pt wide; code fills the width its parent gives it (the Application Screens use a 345 pt content column on a 393 pt screen).

## Platform

The same layout and values on iOS and Material: the Figma component binds no platform token. The two nested Buttons are Size lg (56 pt) and bring their own pressed feedback per platform. Info draws its icon at 36 pt with a 2.5 pt stroke in brand/base on a state/information/lighter-50 disc; Error and Success draw a white x (35 pt, stroke 2.5) or check (28 pt, stroke 2.25) on a state/error/base-500 or state/success/base-500 disc, as Figma stores them on the instances.

## Accessibility

The title is a header and the body plain text. The icon badge is decorative and hidden from screen readers, so the title should say what happened ("Something went wrong"). Each action is a Button: role button, its text as the label, and a 56 pt high hit area, above the 44 pt (iOS) and 48 dp (Material) minimum. The component is not interactive itself.
