<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Side Sheet (`SideSheet`)

Figma: Side Sheet `16:66580`. Source: `src/components/SideSheet.tsx`.
`import { SideSheet } from '@appetite-ui/react-native';`

Side Sheet holds details or settings beside the main content. It also stands in for iOS / Sheet - Inspector where a stack has no inspector.

## Figma property → prop

Type → `type` ('standard' default, 'modal'); Show back → `onBack` (leave it out for False); Headline text → `title`; Show actions → `primaryAction` + `secondaryAction` ({ label, onPress }); close icon button → `onClose`; Content slot → `children`; **not in Figma:** `width` (320), `backLabel` ('Back'), `closeLabel` ('Close'), `accessibilityLabel`, `style`, `testID`

## Usage

Type defaults to standard. The sheet does not present itself: lay it out beside the content or inside a Modal with a scrim.

```tsx
import { SideSheet } from '@appetite-ui/react-native';

<View style={{ flexDirection: 'row', flex: 1 }}>
<Main />
<SideSheet title="Details" onClose={close} primaryAction={{ label: 'Save', onPress: save }} secondaryAction={{ label: 'Cancel', onPress: close }}>
    <DetailsForm />
</SideSheet>
</View>
```

Figma binds the Standard headline to M3 title-large (22) and the Modal headline to typography xl (20); code follows both as drawn (docs/figma-2.7-proposals.md).

**Do:** Show details or settings for the selected item beside the main content on a wide screen.

**Don't:** Use it for navigation or on a phone, where a Modal Sheet fits the screen.

SwiftUI: no Appetite component; use the native `.inspector(isPresented:content:)`.

Jetpack Compose (`AppetiteSideSheet`):

```kotlin
AppetiteSideSheet(
    title = "Details",
    onClose = { goBack() },
    modifier = Modifier.height(400.dp),
    primaryAction = SideSheetAction("Save") { saveChanges() },
    secondaryAction = SideSheetAction("Cancel") { goBack() },
)
```

Flutter (`SideSheet`):

```dart
const SizedBox(
height: 400,
child: SideSheet(title: 'Details', onClose: goBack,
      primaryAction: SideSheetAction(label: 'Save', onPress: saveChanges), secondaryAction: SideSheetAction(label: 'Cancel', onPress: goBack)),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `title` (required) | string |  | Figma Headline text. |
| `type` | 'standard' \| 'modal' | "standard" | Figma Type. Default "standard". |
| `onBack` | () => void |  | Figma Show back=True: the back affordance before the title. Leave it out for Show back False. |
| `onClose` (required) | () => void |  | The close affordance. |
| `primaryAction` | SideSheetAction |  | Figma Show actions: the filled primary action. |
| `secondaryAction` | SideSheetAction |  | Figma Show actions: the outlined secondary action. |
| `children` | ReactNode |  | The sheet's content (Figma's Content slot). |
| `width` | number | 320 | Sheet width. Default 320 (Figma). |
| `backLabel` | string | "Back" | Screen reader label of the back affordance. Default "Back". |
| `closeLabel` | string | "Close" | Screen reader label of the close affordance. Default "Close". |
| `accessibilityLabel` | string | title | Label of the sheet for screen readers. Default `title`. |
| `style` | StyleProp<ViewStyle> |  |  |
| `testID` | string |  |  |

## Figma mapping

Every property of M3 / Side Sheet 16:66580 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Standard \| Modal (default Standard) | `type` 'standard' \| 'modal' (default 'standard') |
| `Show back` True \| False | `onBack`; leave it out for False |
| `Headline text` | `title` (required) |
| `Show actions` | `primaryAction` and `secondaryAction` |
| Content slot | `children` |
| Close icon button | `onClose` (required) |

## Limits

| Limit | What to do |
| --- | --- |
| It fills the height its parent gives it and is 320 wide. | Pass `width` for a narrower pane. |
| It does not animate in or out, and Modal draws no scrim. | Mount it beside the content, or inside a Modal with the app's scrim. |
| Figma stretches the actions divider to 86 pt (a file error). | Code draws 1 pt; the parity targets mask that band. |

## Platform

Figma draws this component only as the Material 3 mirror; code shows the same M3 roles on iOS and Material (Platform Bridge).

| | ios | material |
| --- | --- | --- |
| Colors | M3 roles (Brand mode fills them from the Appetite palette) | the same |
| Press | state layer, text buttons scale | state layer, native ripple on a device |
| Hit areas | 48 pt | 48 dp |

SwiftUI keeps `.inspector`. Flutter and Compose have no side sheet (Flutter 3.47.6, Compose material3 1.5.0 measured), so they use the Appetite port.

## Accessibility

The sheet is a group labelled `accessibilityLabel` or the title; the title is a header; back, close and the actions are buttons with 48 pt hit areas.
