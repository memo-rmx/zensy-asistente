<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# AIPromptComposer (`AIPromptComposer`)

Figma: AIPromptComposer `12852:118`. Source: `src/components/AIPromptComposer.tsx`.
`import { AIPromptComposer } from '@appetite-ui/react-native';`

AIPromptComposer is where the user writes to the assistant. It is a controlled input in a raised card: the Figma states Empty and Typing follow from the text, Generating and Disabled are props, and Attachment appears when files are attached.

## Figma property → prop

State Empty, Typing → from `value` (controlled, with `onChangeText`; Send active while the text is not empty); State Generating → `generating` (Stop replaces Send; `onStop`); State Disabled → `disabled`; State Attachment → `attachments` ({ file, meta?, onRemove, removeLabel? }[]); State Listening → `listening` (Waveform → `waveform`, bar heights, default Figma's 36; Timer text → `listeningTime`; Stop → `onStop`; `listeningLabel`); Voice button in Empty (2.6, mic) → `onVoicePress` + `voiceLabel` (shown only with the handler and in Empty: no text to send, no attachment, not generating, listening or disabled); Value → `value`; File → `attachments[].file`; fixed "Ask anything" → `placeholder` (default "Ask anything"); fixed "PDF, 2.4 MB" → `attachments[].meta`; "+" button → `onToolsPress` + `toolsLabel`; Send → `onSubmit` + `sendLabel`; Stop → `stopLabel`; plus every React Native TextInput prop except style, editable, placeholder styling, multiline, numberOfLines, secureTextEntry and onSubmitEditing, `style`, `ref`

## Usage

Controlled: pass value and onChangeText. Send is active while the text is not empty. The card fills the width it is given and grows with the text.

```tsx
import { AIPromptComposer } from '@appetite-ui/react-native';

const [text, setText] = useState('');
const [generating, setGenerating] = useState(false);
const [files, setFiles] = useState<{ name: string; size: string }[]>([]);

<AIPromptComposer
value={text}
onChangeText={setText}
generating={generating}
attachments={files.map((f) => ({ file: f.name, meta: f.size, onRemove: () => remove(f) }))}
onSubmit={() => { send(text); setText(''); setGenerating(true); }}
onStop={() => setGenerating(false)}
onToolsPress={openToolsMenu}
/>
```

**Do:** Keep it controlled (value plus change handler) and pin it above the bottom safe area.

**Don't:** Put a separate send Button next to it; the composer has its own.

SwiftUI (`AppetiteAIPromptComposer`):

```swift
AppetiteAIPromptComposer(value: $prompt, placeholder: "Ask anything", onSubmit: { prompt = "" })
```

Jetpack Compose (`AppetiteAIPromptComposer`):

```kotlin
AppetiteAIPromptComposer(value = prompt, onChangeText = { prompt = it }, onSubmit = { sendPrompt() })
```

Flutter (`AIPromptComposer`):

```dart
AIPromptComposer(value: prompt, onChangeText: (String text) => prompt = text, onSubmit: sendPrompt)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `value` (required) | string |  | Figma Value (State=Typing and Attachment). Controlled: Empty is an empty string, Typing is any text. |
| `onChangeText` (required) | (text: string) => void |  |  |
| `placeholder` | string | "Ask anything" | The hint in State=Empty and Generating. Default "Ask anything" (Figma's text). |
| `generating` | boolean | false | Figma State=Generating: the Stop button replaces Send. Set it while the answer streams in. Default false. |
| `disabled` | boolean | false | Figma State=Disabled: weak fill, the input does not take text, "+" and Send are inert. Default false. |
| `listening` | boolean | false | Figma State=Listening (2.6): the waveform, the elapsed time and Stop replace the text and the "+" button. Default false. |
| `listeningTime` | string |  | Listening: Figma's Timer text, the elapsed time, for example "0:07". |
| `waveform` | readonly number[] | Figma's | Listening: the bar heights in points (0 to 32), left to right, spread over the width. Default Figma's 36 bars. |
| `listeningLabel` | string | "Listening" | Listening: screen reader label of the waveform and timer, announced when listening starts. Default "Listening". |
| `attachments` | readonly AIPromptComposerAttachment[] |  | Figma State=Attachment: the attached files, drawn above the text. Leave it out (or empty) for no attachment. |
| `onSubmit` | () => void |  | Send was pressed. Send is active only while `value` has text and the composer is not disabled. |
| `onStop` | () => void |  | Stop was pressed while `generating` or `listening`. |
| `onToolsPress` | () => void |  | The "+" button was pressed (open a menu of tools or the file picker). |
| `onVoicePress` | () => void |  | Figma 2.6 State=Empty Voice button (mic): shown next to Send only when this is passed and the composer is empty (no text, no attachment, not generating, listening or disabled). Start voice input here, typically by setting `listening`. |
| `voiceLabel` | string | "Voice" | Screen reader label of the Voice button. Default "Voice" (Figma's layer name). |
| `toolsLabel` | string | "Tools" | Screen reader label of the "+" button. Default "Tools". |
| `sendLabel` | string | "Send" | Screen reader label of the Send button. Default "Send". |
| `stopLabel` | string | "Stop" | Screen reader label of the Stop button. Default "Stop". |
| `style` | StyleProp<ViewStyle> |  | Layout of the whole card (margins, width). |
| `ref` | Ref<TextInputInstance> |  | The native input, for focus() and blur(). |

## Figma mapping

Every property of AI / Prompt Composer 12852:118 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Empty | `value` is an empty string (shows `placeholder`, Send inactive) |
| `State` Typing | `value` has text (Send active) |
| `State` Generating | `generating` (Stop replaces Send; `onStop`) |
| `State` Disabled | `disabled` |
| `State` Attachment | `attachments` (one or more) |
| `State` Listening (2.6) | `listening` (Waveform: `waveform`; Timer: `listeningTime`; Stop: `onStop`) |
| `Value` | `value` |
| `File` | `attachments[].file` |
| "Ask anything" (plain text in Empty and Generating) | `placeholder` (default "Ask anything") |
| "PDF, 2.4 MB" (plain text in Attachment) | `attachments[].meta` |
| "+" button in Tools | `onToolsPress` + `toolsLabel` |
| Voice button in Empty (2.6, mic) | `onVoicePress` + `voiceLabel` (shown only when the handler is passed) |
| Send button | `onSubmit` + `sendLabel` |
| Remove button in Attachment | `attachments[].onRemove` + `removeLabel` |

Figma shows one attachment; several stack in the card with the same gap. The detail line under the file name is shown only when `meta` is passed. Send is active only while `value` has text: Figma's Attachment variant always carries text, so an attachment alone does not enable Send. The composer grows with its text and has no maximum height, as in Figma. Figma 2.6 draws a Voice button (mic) next to Send in Empty only; code shows it only when `onVoicePress` is passed and the composer is empty (no text to send, no attachment, not generating, listening or disabled), so a composer without the handler looks as it did in 1.1. Start voice input in the handler, typically by setting `listening`.

## Platform

The same card on iOS and Material: Figma binds no platform values. Figma has no Pressed variant for the round buttons, so Material shows press feedback and iOS shows no pressed colour (see Platform behaviour). The card's shadow is the Figma effect style dropShadow/sm. On iOS the typed text is moved up by half the leading (2.32 pt for Inter 16 in a 24 pt line) because UIKit draws multi-line text at the bottom of the line box where Figma centers it. The placeholder is drawn as text, not as the native hint, which Android lays out 2 pt too high.

`Platform behaviour.` Return inserts a new line on both platforms and the send button sends. For a chat that sends on Return, pass `submitBehavior="submit"` and handle `onSubmitEditing`. The chat's ScrollView wants `keyboardShouldPersistTaps="handled"` and `keyboardDismissMode="interactive"` (iOS only; on Android it acts like none, so use `"on-drag"` where one value must serve both). Keyboard avoiding is the app's: `KeyboardAvoidingView` with `behavior="padding"` on iOS, and on Android with edge-to-edge either react-native-keyboard-controller or the `Keyboard` events.

`Platform behaviour.` On an Android device with convention `material` the three round buttons (tools, send or stop) and the attachment's remove button draw a borderless native ripple of the icon color at M3's pressed opacity (10 %), as wide as the button; on an iOS device that previews `platform="material"` they show the Material state layer. Sending plays no haptic of its own; report the outcome of the request with `useHaptics().notify`.

## Accessibility

The input is labelled by `accessibilityLabel`, else `placeholder`, and reports `disabled`. Tools, Send, Stop and Remove are buttons with the labels above; Send is announced disabled while there is no text. The 32 pt buttons and the 20 pt Remove button grow their hit area to 44 pt on iOS and 48 dp on Android with `hitSlop`; the visual does not change.
