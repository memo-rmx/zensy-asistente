<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Social Button (`SocialButton`)

Figma: Social Button `60:2154`. Source: `src/components/SocialButton.tsx`.
`import { SocialButton } from '@appetite-ui/react-native';`

Social Button starts a third-party sign-in: a pill with the provider mark and a title, or the mark alone.

## Figma property → prop

Decision: its own component (Company is not a Button Type; same precedent as Quick Action Button). Company → `company` ('google' default); Style → `variant` ('filled' default); State Pressed → runtime (iOS scales, M14); Disabled → `disabled`; Loading → `loading`; Icon Only → `iconOnly`; Text → Facebook, X: `text` (default "Continue"); Google, Apple: `action` ('signIn', 'signUp', 'continue' default) builds the provider title, `text` only translates it; **not in Figma:** `onPress`, `accessibilityLabel`, `style`, `testID`. Google and Apple follow their providers' rules where Figma differs (themes, titles, padding, Apple 140 pt min and 8 % title margin; docs/components/social-button.mdx)

## Usage

```tsx
import { SocialButton } from '@appetite-ui/react-native';

<SocialButton company="apple" action="signIn" onPress={signInWithApple} />
<SocialButton company="google" action="signIn" variant="outline" onPress={signInWithGoogle} />
<SocialButton company="facebook" text="Continue with Facebook" variant="outline" onPress={signInWithFacebook} />
```

For Google and Apple the title comes from `action` ("Sign in with", "Sign up with" or "Continue with" and the provider's
name); pass `text` only to translate that same title. Facebook and X take any `text`. The component draws the button; the
sign-in itself (Sign in with Apple, Google Identity Services) is your app's.

**Do:** Offer Sign in with Apple and Sign in with Google at the same size and weight as the other sign-in buttons, with the providers' own titles.

**Don't:** Recolor a brand mark, write your own provider title, or show a provider mark without a button around it.

SwiftUI (`AppetiteSocialButton`):

```swift
VStack(spacing: 8) {
    AppetiteSocialButton(company: .apple, action: .signIn) {}
    AppetiteSocialButton(company: .google, variant: .outline, action: .signIn) {}
    AppetiteSocialButton(company: .facebook, variant: .outline, text: "Continue with Facebook") {}
}
```

Jetpack Compose (`AppetiteSocialButton`):

```kotlin
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    AppetiteSocialButton(company = SocialButtonCompany.Apple, action = SocialButtonAction.SignIn, onPress = {})
    AppetiteSocialButton(company = SocialButtonCompany.Google, variant = SocialButtonVariant.Outline, action = SocialButtonAction.SignIn, onPress = {})
    AppetiteSocialButton(company = SocialButtonCompany.Facebook, variant = SocialButtonVariant.Outline, text = "Continue with Facebook", onPress = {})
}
```

Flutter (`SocialButton`):

```dart
const Column(
spacing: apSpace2,
children: <Widget>[
    SocialButton(company: SocialButtonCompany.apple, action: SocialButtonAction.signIn, onPress: uploadFile),
    SocialButton(variant: SocialButtonVariant.outline, action: SocialButtonAction.signIn, onPress: uploadFile),
    SocialButton(company: SocialButtonCompany.facebook, variant: SocialButtonVariant.outline, text: 'Continue with Facebook', onPress: uploadFile),
],
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `company` | 'google' \| 'facebook' \| 'apple' \| 'x' | "google" | Figma Company. Default "google". |
| `variant` | 'link' \| 'filled' \| 'outline' \| 'weak' | "filled" | Figma Style. Default "filled". |
| `text` | string |  | Figma Text. Facebook and X: the label, default "Continue" (Figma's default). Google and Apple: only a translation of the title `action` builds (the providers fix the wording); leave it out in English. |
| `action` | 'signIn' \| 'signUp' \| 'continue' |  | Google and Apple: "Sign in with", "Sign up with" or "Continue with" (default, Figma's "Continue"). |
| `iconOnly` | boolean |  | Figma Icon Only. |
| `disabled` | boolean |  | Figma State=Disabled. |
| `loading` | boolean |  | Figma State=Loading. |
| `onPress` | () => void |  |  |
| `accessibilityLabel` | string |  | Read by screen readers. Default: the title (Facebook and X: the text and "with Facebook" / "with X" when Icon Only). |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins, width). |
| `testID` | string |  |  |

## Figma mapping

Every property of Social Button 60:2154 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Company` Google, Facebook, Apple, X | `company` ('google' default, as in Figma) |
| `Style` Link, Filled, Outline, Weak | `variant` ('filled' default); Google and Apple map it to a provider theme (below) |
| `State` Default, Pressed | runtime (the press) |
| `State` Disabled, Loading | `disabled`, `loading` |
| `Icon Only` | `iconOnly` |
| `Text` ("Continue") | Facebook, X: `text` (default "Continue"); Google, Apple: `action` ('continue' default) builds the fixed title, `text` only translates it |
| none in Figma | `onPress`, `accessibilityLabel`, `style`, `testID` |

## Provider rules

Where Figma's drawing differs, the provider's rule wins for Google and Apple (Bob, 18 Nov 2026). Read 18 Nov 2026.

Google, from the Sign in with Google branding guidelines (developers.google.com/identity/branding-guidelines):

- Title: "Sign in with Google", "Sign up with Google" or "Continue with Google"; translating it is allowed, the word
"Google" alone is not a label.
- Themes, each with its own colors: Light fill #FFFFFF, 1 px inside stroke #747775, text #1F1F1F; Dark fill #131314,
stroke #8E918F, text #E3E3E3; Neutral fill #F2F2F2, no stroke, text #1F1F1F. Figma Filled is Dark (Light in the dark
scheme), Outline and Link are Light (Dark in the dark scheme), Weak is Neutral (Dark in the dark scheme).
- The "G" is the standard four-color mark, never recolored, at a fixed size, never without a button boundary (so Link
draws the Light theme with its stroke). Icon only is allowed.
- Padding: iOS 16 pt before the G, 12 pt between the G and the text, 16 pt after the text; Android 12, 10, 12.
- Not applied: the font Google Sans Medium 14/20 (Inter base/emphasized as in Figma, Google Sans is not bundled; 2.7 V17).
UNVERIFIED: whether the Dark theme needs a white area behind the G (the page says the G appears on a white background,
its Dark theme table does not); the G's size relative to the button (the page gives no number; 24 pt in a 56 pt
button as in Figma).

Apple, from the Human Interface Guidelines, Sign in with Apple (developer.apple.com/design/human-interface-guidelines/sign-in-with-apple):

- Title: "Sign in with Apple", "Sign up with Apple" or "Continue with Apple"; the first word and "Apple" capitalized.
- Logo and title are both black or both white: black style (black fill, white content), white style (white fill, black
content), white outline style (white style with a black outline). Black is not used on dark backgrounds and the white
outline is not used on dark backgrounds, so Filled is black (white in the dark scheme) and Outline, Weak and Link are
white outline (white in the dark scheme).
- Minimum 140 x 30 pt (the button is 56 pt tall); the margin after the title is at least 8 % of the button's width;
leave a margin of at least 1/10 of the button's height around it in your layout. Capsule corners are allowed.
- Title font and size may be adjusted: Inter base/emphasized as in Figma.
- The glyph was checked against Apple's official Sign in with Apple logo (Apple Design Resources) on 19 Nov 2026; the mark is that logo's apple, at the height of Figma's glyph.

Pressed and disabled are not in either palette: a press draws the content color at 10 % (M3 pressed opacity) over the
theme, disabled draws the button at 38 % (M3 disabled content opacity), and the marks keep their colors. Facebook and
X follow Figma exactly.

## Platform

A 56 pt pill on iOS and Material with a 24 pt mark and the label in base/emphasized; Icon Only is a 56 pt circle.
Google's padding follows the platform's rule. On iOS a pressed button also scales down a little. Loading hides the
content and shows the spinning arc.

## Accessibility

A button named by its title; Icon Only keeps the title as its label (Facebook and X: the text and "with Facebook" or
"with X"). Announced as disabled, and as busy while loading. 56 pt, above the 44 pt and 48 dp touch minimum.
