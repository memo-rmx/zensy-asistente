<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# AIMessage (`AIMessage`)

Figma: AIMessage `12850:84`. Source: `src/components/AIMessage.tsx`.
`import { AIMessage } from '@appetite-ui/react-native';`

AIMessage is one turn of an AI chat. The user speaks in a grey bubble on the right, the assistant answers in plain text on the page, and while an answer streams in or fails the message shows it.

## Figma property → prop

Role → `role` ('user' default, 'assistant'); State Default → `state` 'default' (default); State Streaming (Assistant) → `state="streaming"` (the three-dot trail; `streamingLabel` for screen readers); State Error (Assistant) → `state="error"` + `onRetry` (the nested Button Error Weak sm; `retryText`, default "Try again"); Message → `message` (in State=Error the error text, which Figma does not wire to the property); also `children` (assistant only: more content below the text in the Answer column; not a Figma property), `style`, `testID`

## Usage

An AIMessage fills the width it is given. Stack the turns in a column and set the gap yourself (the AI screens use 24 between turns and 16 inside an answer).

```tsx
import { AIMessage } from '@appetite-ui/react-native';

<AIMessage message="Summarize the Q3 report and pull out anything about churn." />

<AIMessage role="assistant" message="Churn rose to 4.1 percent in Q3, up from 3.2 in Q2." />

// While the answer arrives: the text so far, then the three-dot trail.
<AIMessage role="assistant" state="streaming" message={partialAnswer} />

// When the request fails: the red box with a retry button.
<AIMessage role="assistant" state="error" message="The request timed out before a full answer came back." onRetry={retry} />

// More than text in the answer: children sit below the text, in the same column.
<AIMessage role="assistant" message="Here is the short version.">
<MyTable rows={rows} />
</AIMessage>
```

**Do:** Render one message per turn and pass the streaming state while the answer arrives.

**Don't:** Draw your own chat bubble or recolor the user bubble per screen.

SwiftUI (`AppetiteAIMessage`):

```swift
AppetiteAIMessage("Here are three quick dinner ideas for tonight.", role: .assistant)
```

Jetpack Compose (`AppetiteAIMessage`):

```kotlin
AppetiteAIMessage(message = "Here are three quick dinner ideas for tonight.", role = AIMessageRole.Assistant)
```

Flutter (`AIMessage`):

```dart
const AIMessage(message: 'Here are three quick dinner ideas for tonight.', role: AIMessageRole.assistant)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `role` | 'user' \| 'assistant' | "user" | Figma Role=User. Default "user". / Figma Role=Assistant. / Figma Role=Assistant (State=Error exists for the Assistant only). |
| `state` | 'default' \| 'streaming' \| 'error' | "default" | Figma State=Default, the only State a User message has. Default "default". / Figma State=Default or Streaming. Streaming draws the three-dot trail under the content, while the answer is still arriving (an empty `message` shows only the dots). Default "default". / Figma State=Error: the red box with the retry button. |
| `message` | string |  | Figma Message: the text in the bubble. / Figma Message: the answer text. Leave it out when `children` carries the whole answer. / What went wrong, in the box (Figma's text, for example "The request timed out before a full answer came back."). |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, alignSelf). The message fills the width it is given. |
| `testID` | string |  |  |
| `children` | ReactNode |  | More content in the answer, drawn below the text in the same column (Figma's "Answer" frame, gap spacing/2): formatted text, a list, a table. Not a Figma property; the Figma instances hold plain text, and anything richer sits beside the AIMessage in the screen's own frame. |
| `streamingLabel` | string | "Generating" | Read by screen readers for the streaming dots. Default "Generating". |
| `onRetry` | () => void |  | The retry button's press (Figma's nested Button "Try again"). |
| `retryText` | string | "Try again" | Figma's nested Button text. Default "Try again". |

## Figma mapping

Every property of AI / Message 12850:84 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Role` User \| Assistant (default User) | `role` 'user' \| 'assistant' (default 'user') |
| `State` Default | `state` 'default' (default) |
| `State` Streaming (Assistant) | `state="streaming"` |
| `State` Error (Assistant) | `state="error"` with `onRetry` |
| `Message` | `message` (in State=Error it is the error text) |
| nested Button "Try again" (State=Error) | `onRetry` + `retryText` (default "Try again") |
| Typing frame (State=Streaming) | drawn from `state="streaming"`; `streamingLabel` is its screen reader label |

Figma has four variants: User/Default, Assistant/Default, Assistant/Streaming and Assistant/Error. The types follow that: a user message has no streaming or error state. In Figma the error text is not wired to the Message property; code takes it from `message`, which is what the AI screens put there. `children` is not a Figma property: the Figma instances hold plain text, and the AI screens place tables, source cards and actions beside the Message in their own frame. Use it when your answer is more than a string (formatted text, a list). The Streaming dots are still, as in Figma, and are not the Typing Indicator component.

## Platform

The same on iOS and Material: the Figma component binds no platform values. The retry button is the library Button, which brings its own pressed feedback and a hit area of 44 pt (iOS) or 48 dp (Android).

`Platform behaviour.` The answer and the user's bubble text are selectable: a long press selects and copies with the native menu on iOS and Android (the selection highlight is brand/base on Android). The error text is not. Nothing changes at rest.

## Accessibility

Text is read as written; no "You said" prefix is added, so your app can add one with `accessibilityLabel` on a wrapper if it wants. In State=Error the icon and text are one element with the alert role (a polite live region on Android) and the retry button is a separate button. The streaming dots are one element labelled `streamingLabel` (default "Generating") and reported as busy.
