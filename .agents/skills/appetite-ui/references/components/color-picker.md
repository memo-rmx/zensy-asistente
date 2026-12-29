<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Color Picker (`ColorPicker`)

Figma: Color Picker `15757:1016`. Source: `src/components/ColorPicker.tsx`.
`import { ColorPicker } from '@appetite-ui/react-native';`

Color Picker chooses a color from the spectrum or from the product palette. It is controlled.

## Figma property → prop

Type → `type` ('custom' default, 'palette') with `onTypeChange` and `customLabel`, `paletteLabel`; color → `value` / `onValueChange` ("#RRGGBB", hex field editable); swatch Selected → the swatch equal to `value`; Palette grid → `palette` (21, default Figma's token colors); saved row → `saved` (7) and plus → `onSave` (drawn only when given); pipette → `onEyedropperPress` (drawn only when given); Actions (code only, Figma draws them) → `actions` (default true), `onDismiss`, `onSubmit`, `dismissLabel`, `submitLabel`; also `accessibilityLabel`, `style`, `testID`

## Usage

```tsx
import { ColorPicker } from '@appetite-ui/react-native';

const [color, setColor] = useState('#155DFC');
<ColorPicker value={color} onValueChange={setColor} onSubmit={save} accessibilityLabel="Label color" />
<ColorPicker type="palette" value={color} onValueChange={setColor} actions={false} />
```

The palette and the saved row default to Figma's brand and state colors from the theme; pass `palette` and `saved` for your own. The pipette and the plus are drawn only when you pass `onEyedropperPress` and `onSave`.

**Do:** Let people pick a label or theme color from the product palette, with Custom for anything else.

**Don't:** Use it to choose between a few named options; that is a Segmented Control or a List.

SwiftUI (`AppetiteColorPicker`):

```swift
AppetiteColorPicker(value: color, onSave: { _ in }, onDismiss: {}, onSubmit: {}, accessibilityLabel: "Label color") { color = $0 }
```

Jetpack Compose (`AppetiteColorPicker`):

```kotlin
AppetiteColorPicker(value = color, onValueChange = { color = it }, onSave = {}, onDismiss = {}, onSubmit = {}, accessibilityLabel = "Label color")
```

Flutter (`ColorPicker`):

```dart
ColorPicker(value: color, onValueChange: (String c) => color = c, onSave: saveColor, onDismiss: goBack, onSubmit: saveChanges, accessibilityLabel: 'Label color')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | string |  | The color, "#RRGGBB" (or "#RRGGBBAA"). Controlled. |
| `onValueChange` (required) | (color: string) => void |  | Called with the new color as "#RRGGBB" while the handles move, on a swatch and on a typed hex. |
| `type` | 'custom' \| 'palette' | "custom" | Figma Type: the tab shown. Controlled with `onTypeChange`; otherwise the picker keeps it. Default "custom". |
| `onTypeChange` | (type: ColorPickerType) => void |  |  |
| `palette` | readonly string[] |  | The Palette grid, 21 colors in Figma. Default: Figma's state and brand colors from the theme. |
| `saved` | readonly string[] |  | The saved row of Custom, 7 in Figma. Default: Figma's brand and state colors from the theme. |
| `onSave` | (color: string) => void |  | The plus after the saved colors: called with the current value. Without it the plus is not drawn. |
| `onEyedropperPress` | () => void |  | The pipette button. Without it the button is not drawn (React Native has no system eyedropper). |
| `actions` | boolean | true | Figma Buttons: Dismiss and Submit. Default true. |
| `onDismiss` | () => void |  |  |
| `onSubmit` | () => void |  |  |
| `dismissLabel` | string | "Dismiss" | Default "Dismiss". |
| `submitLabel` | string | "Submit" | Default "Submit". |
| `customLabel` | string | "Custom" | The tab labels. Default "Custom" and "Palette". |
| `paletteLabel` | string |  |  |
| `accessibilityLabel` | string |  | Names the picker for screen readers, for example "Label color". |
| `style` | StyleProp<ViewStyle> |  | Layout only. The picker fills the width it is given (Figma 340 pt). |
| `testID` | string |  |  |

## Figma mapping

Every property of Color Picker 15757:1016 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Type` Custom \| Palette | `type` 'custom' \| 'palette' (default 'custom'; with `onTypeChange`), the Segmented Control tabs `customLabel`, `paletteLabel` |
| Spectrum, Hue (handles) | `value` + `onValueChange` (saturation and brightness, hue) |
| Value: Eyedropper (Compact Button) | `onEyedropperPress` (not drawn without it) |
| Value: Color, Hex, Opacity | `value`: the dot, the editable hex, the alpha as a percent |
| Saved (_Color Swatch x 7), Add | `saved` (default Figma's 7 colors), `onSave` (the plus, not drawn without it) |
| Palette (_Color Swatch x 21) | `palette` (default Figma's 21 colors) |
| _Color Swatch `State` Selected | the swatch equal to `value` |
| Buttons Dismiss, Submit | `actions` (default true), `onDismiss`, `onSubmit`, `dismissLabel`, `submitLabel` |

Figma's Color Picker has no Actions boolean; code's `actions` matches the Date Picker's. The spectrum and hue colors are computed from the value, not tokens. Figma places the spectrum handle 8 pt from the top for a 99 % bright value; code centers it on the value and keeps it inside the field.

## Platform

The kit draws the same picker on iOS and Material: Figma binds no platform token. React Native has no system eyedropper, so the pipette calls your handler. Swatch selection crossfades (docs/motion.md M41) and plays the selection haptic.

## Accessibility

The spectrum and the hue track are adjustable elements: swipe up or down to change brightness or hue, and the value is announced in words. Each swatch is a button named by its hex with the selected state announced; the selected swatch also has a ring, so the state does not depend on color alone. Swatches (32 pt) grow to 44 pt (iOS) or 48 dp (Android). The hex is a text field named "Hex color".
