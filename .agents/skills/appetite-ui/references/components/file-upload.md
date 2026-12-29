<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# File Upload (`FileUpload`)

Figma: File Upload `4107:175`. Source: `src/components/FileUpload.tsx`.
`import { FileUpload } from '@appetite-ui/react-native';`

File Upload lets people pick a file, follow its upload and remove or retry it. The app opens the picker; the component shows the result.

## Figma property → prop

State → derived: Default (no `fileName`), Active → runtime press or `active` (drag-over), Uploading → `fileName` + `progress` (0 to 1), Error → `fileName` + `error` (message), Upload → `fileName` without `progress` or `error`, Disabled → `disabled`; Label → `label`; Supporting Text → `supportingText`; File Name → `fileName`; the meta line → `fileMeta`; the source buttons (camera, image, folder) → `sources` [{ type, label?, onPress }]; **not in Figma:** `onPress` (the drop zone), `onCancel`, `onRemove`, `onRetry` and their labels, `style`, `testID`. Takes handlers, imports no picker

## Usage

```tsx
import { FileUpload } from '@appetite-ui/react-native';

<FileUpload
label="Upload a file"
supportingText="PNG, JPG or PDF, up to 10 MB"
onPress={openPicker}
sources={[{ type: 'camera', onPress: openCamera }, { type: 'files', onPress: openPicker }]}
/>

<FileUpload label="Upload a file" fileName="brief.pdf" fileMeta="1.4 of 2.4 MB · 60%" progress={0.6} onCancel={cancel} />
```

The component imports no picker. Open PhotosPicker or fileImporter on iOS and the Photo Picker or GetContent on Android
from the handlers, then pass the file back: `fileName` alone shows it uploaded, with `progress`
(0 to 1) it is uploading, and with `error` it failed. Set `active` while a file is dragged over.

**Do:** Open the system picker from the handlers and pass back the file name, progress and errors.

**Don't:** Hide the size and type limits; say them in Supporting Text.

SwiftUI (`AppetiteFileUpload`):

```swift
AppetiteFileUpload(
    label: "Upload a file",
    supportingText: "PNG, JPG or PDF, up to 10 MB",
    sources: [AppetiteFileUploadSource(.files) {}],
    onPress: {}
)
```

Jetpack Compose (`AppetiteFileUpload`):

```kotlin
AppetiteFileUpload(
    "Upload a file",
    supportingText = "PNG, JPG or PDF, up to 10 MB",
    sources = listOf(FileUploadSource(FileUploadSourceType.Files) {}),
    onPress = {},
)
```

Flutter (`FileUpload`):

```dart
const FileUpload(
label: 'Upload a file',
supportingText: 'PNG, JPG or PDF, up to 10 MB',
sources: <FileUploadSource>[FileUploadSource(type: FileUploadSourceType.files, onPress: uploadFile)],
onPress: uploadFile,
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `label` (required) | string | "Upload a file" | Figma Label. Default "Upload a file" in Figma; required here. |
| `supportingText` | string |  | Figma Supporting Text, for example the accepted types and size. |
| `sources` | FileUploadSource[] |  | The source buttons under the copy. Left out: none. |
| `onPress` | () => void |  | A tap on the drop zone (for example opens the files picker). |
| `active` | boolean |  | Figma State=Active for a drag-over the app detects (a press shows it on its own). |
| `disabled` | boolean |  | Figma State=Disabled. |
| `fileName` | string |  | Figma File Name. Set: the file row (Uploading, Upload or Error) replaces the drop zone. |
| `fileMeta` | string |  | The line under the file name, for example "1.4 of 2.4 MB · 60%" or "2.4 MB · Uploaded". |
| `progress` | number |  | 0 to 1 while the file uploads (Figma State=Uploading). Left out with a file name: uploaded (State=Upload). |
| `error` | string |  | Figma State=Error: the message under the file name. |
| `onCancel` | () => void |  | Uploading: the x button. |
| `onRemove` | () => void |  | Upload: the trash button. |
| `onRetry` | () => void |  | Error: the retry button. |
| `cancelLabel` | string |  |  |
| `removeLabel` | string |  |  |
| `retryLabel` | string |  |  |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). |
| `testID` | string |  |  |

## Figma mapping

Every property of File Upload 4107:175 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `State` Default | no `fileName` |
| `State` Active | runtime (the press), or `active` for a drag-over |
| `State` Uploading | `fileName` and `progress` |
| `State` Upload | `fileName` without `progress` or `error` |
| `State` Error | `fileName` and `error` (the message) |
| `State` Disabled | `disabled` |
| `Label` | `label` |
| `Supporting Text` | `supportingText` |
| `File Name` | `fileName` |
| the meta line | `fileMeta` |
| the Camera, Photos and Files buttons | `sources` |
| none in Figma | `onPress`, `onCancel`, `onRemove`, `onRetry` and their labels, `style`, `testID` |

## Platform

The same on iOS and Material (the Figma component has no platform values). The drop zone has a dashed 1 pt border and
radius xl (16); the file row is 72 pt tall with a 40 pt file icon, the name, the meta line and, while uploading, a 4 pt
progress track. Cancel, Remove and Retry are icon-only Buttons with their touch area grown to the minimum.

## Accessibility

The drop zone is a button named by Label and Supporting Text. While uploading, the track is a progress bar that
reports its percentage. Cancel, Remove and Retry are buttons with their own labels (`cancelLabel`,
`removeLabel`, `retryLabel`); the error message is read with the file name.
