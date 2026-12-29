<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Composer (`Composer`)

Figma: Composer `16110:738`. Source: `src/components/Composer.tsx`.
`import { Composer } from '@appetite-ui/react-native';`

Composer is the bar where people write a message or a comment. It is a controlled input: the Figma states Empty and Typing follow from the text, and Style Overlay sits on photos and video.

## Figma property → prop

Style → `variant` ('default' default, 'overlay'); State Empty, Typing → from `value` (controlled, with `onChangeText`; Send active while the text is not empty); Placeholder → `placeholder` (default "Message"); Value → `value`; Avatar → `avatar` (an Avatar of Size xl, none by default); Action + Action Icon → `action` ({ icon, onPress, accessibilityLabel }, none by default); Accessory + Accessory Icon → `accessory` (default a decorative paperclip, `null` hides it); Send → `onSubmit` + `sendLabel` (default "Send"); also `style`, `ref`

## Usage

Controlled: pass value and onChangeText. Send is active while the text is not empty. Put it in a bar that adds the bottom safe area.

```tsx
import { Avatar, Composer } from '@appetite-ui/react-native';

const [text, setText] = useState('');

<Composer
value={text}
onChangeText={setText}
avatar={<Avatar type="symbol" size="xl" accessibilityLabel="You" />}
onSubmit={() => { send(text); setText(''); }}
/>
```

**Do:** Keep it controlled and above the keyboard, submitting with its send action.

**Don't:** Nest it inside a scroll view that hides it behind the keyboard.

SwiftUI (`AppetiteComposer`):

```swift
AppetiteComposer(value: $message, placeholder: "Message", onSubmit: { message = "" })
```

Jetpack Compose (`AppetiteComposer`):

```kotlin
AppetiteComposer(value = message, onChangeText = { message = it }, onSubmit = { sendMessage() })
```

Flutter (`Composer`):

```dart
Composer(value: message, onChangeText: (String text) => message = text, onSubmit: sendMessage)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | string |  | Figma Value. Controlled: State Empty is an empty string, Typing is any text. |
| `onChangeText` (required) | (text: string) => void |  |  |
| `placeholder` | string | "Message" | Figma Placeholder. Default "Message". |
| `variant` | 'default' \| 'overlay' | "default" | Figma Style. Default "default". "overlay" sits on photos and video. |
| `avatar` | ReactElement |  | Figma Avatar: an Avatar of Size xl to lead the bar. Leave it out for none (Figma default false). |
| `action` | ComposerIcon |  | Figma Action + Action Icon: a 40 round button before the field. Leave it out for none (Figma default false). |
| `accessory` | ComposerIcon \| null |  | Figma Accessory + Accessory Icon (Figma default true). Left out, a decorative paperclip shows; null hides it. |
| `onSubmit` | () => void |  | Send was pressed. Send is active while `value` has text. |
| `sendLabel` | string | "Send" | Screen reader label of Send. Default "Send". |
| `style` | StyleProp<ViewStyle> |  | Layout of the bar (margins, width). |
| `ref` | Ref<TextInputInstance> |  | The native input, for focus() and blur(). |

## Figma mapping

Every property of Composer 16110:738 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| Style (Default, Overlay) | `variant` ("default", "overlay") |
| State (Empty, Typing) | follows from `value` (empty string, any text) |
| Placeholder | `placeholder` (default "Message") |
| Value | `value` |
| Avatar | `avatar` (an Avatar of Size xl) |
| Action + Action Icon | `action` (icon, onPress, accessibilityLabel) |
| Accessory + Accessory Icon | `accessory` (default a decorative paperclip; null hides it) |
| Send button | `onSubmit` + `sendLabel` |

Overlay draws the field, the action and the dormant send on colors/alpha/black/alpha-24 or alpha/white/alpha-24 with Figma's 8 pt background blur (backdropBlur/sm). On Android the blur needs a BlurTarget around the media behind the bar. The Action icon keeps the icon's own fg/strong-950 in both styles, as Figma's instance does.

## Platform

The same bar on iOS and Material: Figma binds no platform values. Figma has no Pressed variant, so iOS scales the round buttons to 0.96 on press (motion M14) and Material shows a borderless ripple or state layer at 10 % of the icon color. The placeholder is drawn as text, not as the native hint, so it sits in the 24 pt line like Figma.

## Accessibility

The input is labelled by `accessibilityLabel`, else `placeholder`. Send is a button announced disabled while there is no text; Action and the accessory are buttons when they have `onPress`. The 40 pt buttons and the 20 pt accessory grow their hit area to 44 pt on iOS and 48 dp on Android with `hitSlop`; the visual does not change.
