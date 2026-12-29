<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Button (`Button`)

Figma: Button `53:4429`. Source: `src/components/Button.tsx`.
`import { Button } from '@appetite-ui/react-native';`

Button performs an action. Type carries the meaning, Style carries the weight, the same two axes as the Figma component.

## Figma property → prop

Type → `type`; Style → `variant`; Size → `size` (default `sm`); State Pressed, Focused → runtime (press, keyboard focus); State Loading → `loading`; State Disabled → `disabled`; Icon Only → `iconOnly`; Text → `text`; Icon Left + Icon Left Swap → `iconLeft`; Icon Right + Icon Right Swap → `iconRight`; Icon Swap → `icon` (with `iconOnly`, plus required `accessibilityLabel`); also `onPress`, `style` (layout); **not in Figma:** `expanded` (the screen reader's expanded state, for a button that opens something: FloatingActionButton)

## Usage

Size defaults to sm, like the Figma component. A Button hugs its content (alignSelf flex-start): in a row, center it with style={{ alignSelf: 'center' }}; to fill, alignSelf 'stretch'.

```tsx
import { Button } from '@appetite-ui/react-native';

<Button text="Confirm transfer" size="lg" iconRight="arrow-right" onPress={confirm} />
<Button text="Cancel" type="neutral" variant="link" size="lg" onPress={cancel} />
<Button iconOnly icon="plus" accessibilityLabel="Add item" variant="weak" size="md" onPress={add} />
<Button text="Pay $1,200.00" size="md" loading={paying} style={{ alignSelf: 'stretch' }} />
```

**Do:** Use one brand filled Button per screen for the main action; weaker styles for the rest.

**Don't:** Set a color, height or radius on it; Type, Style and Size carry the look.

SwiftUI (`AppetiteButton`):

```swift
AppetiteButton(text: "Save changes") { saved = true }
```

Jetpack Compose (`AppetiteButton`):

```kotlin
AppetiteButton(text = "Save changes", onPress = { saveChanges() })
```

Flutter (`Button`):

```dart
const Button(text: 'Save changes', onPress: saveChanges)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `iconOnly` | false \| true |  | Figma Icon Only=False. / Figma Icon Only=True: a circle at the same height, no label. |
| `text` | string |  | Figma Text. |
| `iconLeft` | IconSlot |  | Figma Icon Left + Icon Left Swap. An icon name draws the Figma icon at the size's size and stroke. |
| `iconRight` | IconSlot |  | Figma Icon Right + Icon Right Swap. |
| `accessibilityLabel` | string |  | Defaults to text. / Required: an icon-only button has no visible text. |
| `type` | 'brand' \| 'neutral' \| 'error' | "brand" | Figma Type. Default "brand". |
| `variant` | 'filled' \| 'outline' \| 'weak' \| 'link' | "filled" | Figma Style. Default "filled". |
| `size` | 'sm' \| 'md' \| 'lg' | "sm" | Figma Size. Default "sm" (the Figma default). |
| `loading` | boolean | false | Figma State=Loading: hides the label and icons, shows the loading arc, ignores presses. Default false. |
| `disabled` | boolean | false | Figma State=Disabled. Default false. |
| `onPress` | () => void |  |  |
| `expanded` | boolean |  | Not in Figma: the screen reader state of a button that opens or closes something (FloatingActionButton). Leave out otherwise. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf: 'stretch' for a full-width button). Colors come from the props. |
| `testID` | string |  |  |
| `icon` | IconSlot |  | Figma Icon Swap. |

## Figma mapping

Every property of Button 53:4429 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Brand \| Neutral \| Error | `type` 'brand' \| 'neutral' \| 'error' |
| `Style` Filled \| Outline \| Weak \| Link | `variant` 'filled' \| 'outline' \| 'weak' \| 'link' |
| `Size` sm \| md \| lg (default sm) | `size` (default 'sm') |
| `State` Default, Pressed, Focused | runtime: press and keyboard focus |
| `State` Loading | `loading` |
| `State` Disabled | `disabled` |
| `Icon Only` False \| True | `iconOnly` |
| `Text` | `text` |
| `Icon Left` + `Icon Left Swap` | `iconLeft` (icon name or element) |
| `Icon Right` + `Icon Right Swap` | `iconRight` |
| `Icon Swap` (Icon Only) | `icon` |

Figma shows both icons by default with the circle placeholder; in code they are off until you pass an icon name. A name draws the Figma icon at the size's own size and stroke (16, 18, 20 pt with a label; 20, 22, 24 pt icon only).

## Platform

One prop on the provider switches the convention, like the Figma Platform mode.

| | ios | material |
| --- | --- | --- |
| Pressed | Figma State=Pressed colors (Brand Filled: brand/pressed) | Default fill plus press feedback of the label color at M3 pressed opacity (10 %): a native ripple on an Android device, a state layer on an iOS device that previews material |
| Hit area | 44 pt (`platform/min-touch-target`) | 48 dp |

`Platform behaviour.` On an Android device with convention `material` a press draws a native ripple of the label color at M3's pressed opacity (10 %), clipped to the pill; iOS keeps Figma's Pressed colors; Material keeps the default fill under the ripple, so nothing changes at rest. On an iOS device that previews `platform="material"` the state layer stays. Buttons give no haptic feedback of their own: report outcomes with `useHaptics().notify('success' | 'warning' | 'error')`, which plays the platform's notification haptic (iOS notification feedback, Android Confirm or Reject from API 30) and does nothing under `{'<AppetiteProvider haptics={false}>'}`.

## Accessibility

Role button. The label is `text` unless `accessibilityLabel` is set; icon-only buttons require `accessibilityLabel` (TypeScript enforces it). `disabled` and `loading` are reported as disabled and busy. The sm button is 36 pt tall; hitSlop grows every size to the platform minimum without changing the visual. The loading arc keeps spinning when Reduce Motion is on: system activity indicators do the same on iOS and Android, and a frozen arc would look like a hung button.
