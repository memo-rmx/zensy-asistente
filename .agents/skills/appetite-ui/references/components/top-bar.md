<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Top Bar (`TopBar`)

Figma: Top Bar `4484:20197`. Source: `src/components/TopBar.tsx`.
`import { TopBar } from '@appetite-ui/react-native';`

Top Bar sits at the top of a screen: a back button, a title with an optional caption, and either one main button or a pill of secondary actions. Three sizes, the same properties as the Figma component.

## Figma property → prop

Size → `size` ('lg' default, 'sm', 'md'); Actions False → `actions` omitted; Actions Main Button → `actions` { type: 'mainButton', icon?, accessibilityLabel, onPress } (Button Brand Filled md icon-only, icon default check); Actions Secondary Actions → `actions` { type: 'secondaryActions', items: { icon, accessibilityLabel, onPress }[] } (a pill of Neutral Link icon Buttons); Actions Text Buttons → `actions` { type: 'textButtons', leading: { text, onPress, disabled? }, trailing: {...} } (Neutral Link md and Brand Link md, title centered; SwiftUI `.textButtons(leading:trailing:)` + `AppetiteTopBarTextButton`, Compose `TopBarActions.TextButtons` + `TopBarTextButton`, Flutter `TopBarTextButtons` + `TopBarTextButton`; drawn at every size, no back button); Title → `title`; Show Caption + Caption Text → `caption`; Show Back Chevron → `onBack` (shows the back button) + `backLabel`; Glass → `glass` (the bg/glass fill and the backdropBlur/md blur, expo-blur; Android needs a `BlurTarget` around the content behind the bar); **not in Figma:** `avatar` (any element, usually an Avatar lg; trailing, centered against the title block in lg, last item of the row in sm and md) + `onAvatarPress` (makes it a button) + `avatarLabel` (required with the handler); also `style` (layout, paddingTop for the safe area), `testID`

## Usage

Size defaults to lg, like the Figma component. The bar fills the width it is given.

```tsx
import { TopBar } from '@appetite-ui/react-native';

// A detail screen: a back button and a title (Size sm).
<TopBar size="sm" title="Order AP 4192" onBack={() => navigation.goBack()} />

// A tab root: no back button, secondary actions on the right (Size md).
<TopBar
size="md"
title="Portfolio"
actions={{
    type: 'secondaryActions',
    items: [
      { icon: 'bookmark', accessibilityLabel: 'Saved', onPress: openSaved },
      { icon: 'search', accessibilityLabel: 'Search', onPress: openSearch },
    ],
}}
/>

// A large title with a caption and a main button (Size lg, Actions Main Button).
<TopBar
title="Account setup"
caption="Update your account"
onBack={goBack}
actions={{ type: 'mainButton', accessibilityLabel: 'Done', onPress: save }}
/>
```

An avatar goes in the `avatar` slot, which Figma does not have (see the Figma mapping):

```tsx
<TopBar title="My work" caption="Wednesday, 10 September" avatar={<Avatar type="photo" size="lg" source={photo} accessibilityLabel="Maren Lindqvist" />} onAvatarPress={openAccount} avatarLabel="Account" />
```

The bar does not read the safe area: Figma's component has none, the status bar is a separate component above it. Put
the bar below the inset, or pass the inset as `paddingTop` in `style`; the Glass fill and blur then reach
under the status bar.

**Do:** Put it at the top of every screen below the top safe area, with a back button on pushed screens.

**Don't:** Rebuild a header from Text and icons.

SwiftUI (`AppetiteTopBar`):

```swift
AppetiteTopBar(title: "Settings", onBack: { leaving = true })
```

Jetpack Compose (`AppetiteTopBar`):

```kotlin
AppetiteTopBar(title = "Settings", onBack = { goBack() })
```

Flutter (`TopBar`):

```dart
const TopBar(title: 'Settings', onBack: goBack)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `avatar` | undefined \| ReactNode |  | Avatar slot (not in Figma): any element, usually an Avatar (lg, 32 pt, is what the Tasks home screen draws). Trailing, centered against the title block. Not pressable without `onAvatarPress`. / Avatar slot (not in Figma): any element, usually an Avatar. With `onAvatarPress` it becomes a button. |
| `onAvatarPress` | undefined \| () => void |  | Makes the avatar a button (an account or profile entry) and calls the handler when it is pressed. |
| `avatarLabel` | undefined \| string |  | Screen reader label of the avatar. / Required with `onAvatarPress`: the avatar has no visible text. For example "Account". |
| `title` (required) | string |  | Figma Title (text property). |
| `caption` | string |  | Figma Show Caption + Caption Text: pass the text to show the caption, leave it out to hide it. |
| `size` | 'lg' \| 'sm' \| 'md' | "lg" | Figma Size. Default "lg" (the Figma default). |
| `actions` | TopBarActions |  | Figma Actions: a main button or secondary actions on the trailing side. Leave it out for Actions=False. |
| `onBack` | () => void |  | Figma Show Back Chevron: passing a handler shows the back button and calls the handler when it is pressed. |
| `backLabel` | string | "Back" | Screen reader label of the back button. Default "Back". |
| `glass` | boolean | false | Figma Glass. Draws the bg/glass fill and Figma's background blur (backdropBlur/md) behind the bar. Android needs a BlurTarget around the content behind the bar for the blur. Default false. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, position, paddingTop for the safe area). The bar fills the width it is given. |
| `testID` | string |  |  |

## Figma mapping

Every property of Top Bar 4484:20197 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Size` lg \| sm \| md | `size` 'lg' \| 'sm' \| 'md' (default 'lg') |
| `Actions` False | `actions` left out |
| `Actions` Main Button (nested Button: Brand, Filled, md, icon only, check icon) | `actions` `{'{ type: "mainButton", icon?, accessibilityLabel, onPress }'}` (icon defaults to "check") |
| `Actions` Secondary Actions (a pill with two nested icon Buttons: bookmark, search) | `actions` `{'{ type: "secondaryActions", items: { icon, accessibilityLabel, onPress }[] }'}` |
| `Title` | `title` |
| `Show Caption` + `Caption Text` | `caption`: pass the text to show it, leave it out to hide it |
| `Show Back Chevron` (nested Button: Neutral, icon only, chevron-left) | `onBack`: a handler shows the back button and is called when it is pressed (and `backLabel`, default "Back") |
| `Glass` | `glass` (default false) |
| no Figma property: an avatar at the trailing end | `avatar` (any element, usually an Avatar lg), `onAvatarPress` and `avatarLabel` (required with the handler) |

Figma's default shows the back button and the caption; in code both are off until you pass `onBack` or `caption`, because each needs content (a handler, a text). Figma sets no truncation. Size sm and md are a fixed 64 pt row, so code keeps the title and the caption on one line with an ellipsis; Size lg hugs its texts and wraps them, like Figma.

The avatar slot is not in Figma: no Top Bar instance in the file holds an avatar (checked on the Tasks, Foodie, AI, Booking, Social and Top Bars pages). The only Figma evidence is the Tasks / My work header (15568:239), which is built by hand next to the Top Bar: the title block on the left, an Avatar lg (32 pt) on the right, centered against the title block, a 12 pt gap, 24 pt padding. Code follows that. Size lg puts the avatar at the right end of the title block, below the navigation row; Size sm and md make it the last item of the row, after the actions. With `onAvatarPress` the avatar is a button: its hit area grows to 44 pt (iOS) or 48 dp (Material), and on Material it shows the pressed state layer (Figma has no pressed look for it). It is on the Figma 2.6 proposal list; it has no Figma render to compare with, so it has no parity target.

Glass is the bg/glass fill (72 % white in Light, dark gray in Dark) over the whole bar, on top of Figma's effect style backdropBlur/md, a background blur of 16. The blur is drawn with expo-blur (a peer dependency, bundled in Expo Go). On iOS it blurs whatever is behind the bar. On Android the blur is drawn from a view, so wrap the content that scrolls behind the bar in `BlurTarget` and keep the bar outside it (`<BlurTarget style={{ flex: 1 }}><ScrollView … /></BlurTarget>`); without one Android draws the fill and no blur. The strength is matched to Figma's, not copied: a Figma blur of 16 is a Gaussian with a standard deviation of about 6.9 pt (measured on the Modal Sheet example's 24 blur, 10.3 pt, and scaled; the other sizes are UNVERIFIED), and the code picks the expo-blur intensity that gives that on each platform. No Figma render has Glass on, so the blur is checked on a test pattern in the showcase and not covered by a parity target.

Figma's Size lg Secondary Actions and Main Button variants hold an invisible 44 x 44 "Alignment" rectangle between the back button and the actions, so the actions stay on the right when Show Back Chevron is off. The code keeps that layout. In lg with neither a back button nor actions the navigation row has nothing to show and is only its 16 pt of padding high; Figma has no render of that combination (UNVERIFIED).

The back button and the secondary actions sit on a raised surface in Figma: fill bg/raised, a 1 pt inside stroke border/soft-100, and the effect style dropShadow/xs. Figma draws the back button as a Weak Button with its fill replaced, and the actions as Link Buttons inside a container. Code draws that surface and puts Link Buttons (same icon color, same 44 pt size) on it. Pressing a button shows the Link pressed fill (bg/weak-50) on iOS, which Figma has no render for.

## Platform

One prop on the provider switches the convention, like the Figma Platform mode.

| | ios | material |
| --- | --- | --- |
| Bar height (sm, md) | 64 pt (spacing/16) | 64 dp (spacing/16) |
| Layout and colors | the same | the same |
| Button pressed | Figma State=Pressed fills | Default fill plus press feedback at M3 pressed opacity (10 %): a native ripple on an Android device, a state layer on an iOS device that previews material |
| Button hit area | 44 x 44 pt | 48 x 48 dp (hitSlop grows each button by 2 dp) |

The Figma component binds spacing/16 for its height, not platform/bar/top-height (44 pt on iOS, 64 dp on Android), so the bar is 64 high on both platforms. Pressed feedback and hit areas come from Button.

`Platform behaviour.` The bar has no safe area of its own: put it below the device's top inset (pass `paddingTop` in `style`). Its avatar button and icon buttons show their label in the iOS Large Content Viewer (long press) at larger text sizes. The title alignment is the same on both platforms (sm and md centred, lg leading). The iOS edge swipe back is the router's.

`Platform behaviour.` The avatar button (not in Figma, so no Pressed variant) draws a borderless native ripple on an Android device with convention `material`, the state layer on an iOS device that previews material, and nothing on iOS; the icon buttons are Button and behave as it does.

## Accessibility

The title has role header. The back button, the main button and every secondary action are Buttons with role button; the back button reads `backLabel` ("Back"), and the main button and each action require an `accessibilityLabel` because they have no visible text. Each button is 44 x 44 pt on iOS and gets a 48 x 48 dp hit area on Material through hitSlop. The bar itself has no role.

The avatar slot is one element for screen readers and the Avatar inside it is hidden from them: with `onAvatarPress` it is a button read as `avatarLabel` (required then, for example "Account"); with only `avatarLabel` it is an image read as that label; with neither, the Avatar reads its own label. Hit area of the pressable avatar, measured with taps on the Pixel_9 around a 32 dp Avatar: 7 dp outside it hits and 9 dp misses, which is 48 dp; the iOS 44 pt area uses the same hitSlop formula, its tap is not measured (no iOS tap tool on this machine).
