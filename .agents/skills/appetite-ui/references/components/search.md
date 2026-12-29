<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Search (`Search`)

Figma: Search `8271:6883`. Source: `src/components/Search.tsx`.
`import { Search } from '@appetite-ui/react-native';`

Search takes a query. Field is the flat pill for a list header or a bar; Hero is the raised pill with a filter button, for a screen that opens on search.

## Figma property → prop

Style → `variant` ('field' or 'hero', default 'field'); State Default, Searched → from `value` (empty, not empty); State Active → runtime (keyboard focus); Placeholder → `placeholder` (default "Search"); Show Mic → `showMic` + `onMicPress` (Field only; default false); clear icon (x, Field Searched and Active) → built in, `clearLabel`; Hero action button (sliders-horizontal) → `onFilterPress` + `filterLabel` (required with Hero); plus controlled `value` + `onChangeText` and React Native TextInput props

## Usage

Controlled: pass value and onChangeText. State Default is an empty value, State Searched a non-empty one, State Active the keyboard focus.

```tsx
import { Search } from '@appetite-ui/react-native';

const [query, setQuery] = useState('');
<Search value={query} onChangeText={setQuery} onSubmitEditing={runSearch} />

<Search value={query} onChangeText={setQuery} placeholder="Search recipes" showMic onMicPress={startVoice} />

<Search variant="hero" value={query} onChangeText={setQuery} onFilterPress={openFilters} />
```

**Do:** Use Field in a list header and Hero on a screen that opens on search.

**Don't:** Build a search bar from a Text Input and an icon.

SwiftUI (`AppetiteSearch`):

```swift
AppetiteSearch(value: $query, placeholder: "Search recipes")
```

Jetpack Compose (`AppetiteSearch`):

```kotlin
AppetiteSearch(value = query, onChangeText = { query = it }, placeholder = "Search recipes")
```

Flutter (`Search`):

```dart
Search(value: query, onChangeText: (String text) => query = text, placeholder: 'Search recipes')
```

## Props

Generated from the TypeScript types. Every other React Native TextInput prop (autoFocus, onSubmitEditing, keyboardType…) passes through, except those the component owns (style, editable, placeholderTextColor, selectionColor, cursorColor, secureTextEntry, multiline).

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `showMic` | false \| true | false | Figma Show Mic. Default false. / Draws the mic at the end of an empty Field (Figma's Show Mic is true by default, code's is false). Requires `onMicPress`. |
| `variant` | 'field' \| 'hero' | "field" | Figma Style. Default "field". / Figma Style=Hero: the raised pill with the filter button. |
| `placeholder` | string | "Search" | Figma Placeholder (the text property). Default "Search". |
| `value` (required) | string |  | The query. Controlled: an empty value draws Figma's empty state, a non-empty one State=Searched. |
| `onChangeText` (required) | (text: string) => void |  |  |
| `clearLabel` | string | "Clear search" | Screen reader label of the clear button (Field, once there is a value). Default "Clear search". |
| `style` | StyleProp<ViewStyle> |  | Layout of the pill (margins, width, alignSelf). The pill fills the width it is given. |
| `onMicPress` | () => void |  | Starts your voice search. |
| `micLabel` | string | "Voice search" | Screen reader label of the mic button. Default "Voice search". |
| `onFilterPress` | () => void |  | Figma's Action button (Button Neutral Filled md, sliders-horizontal). Always drawn in Hero, so it needs a handler. |
| `filterLabel` | string | "Filters" | Screen reader label of the filter button. Default "Filters". |

## Figma mapping

Every property of Search 8271:6883 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Style` Field \| Hero | `variant` 'field' \| 'hero' (default 'field') |
| `State` Default, Searched | derived from `value` (empty, not empty) |
| `State` Active | runtime (keyboard focus) |
| `Placeholder` | `placeholder` (default "Search") |
| `Show Mic` | `showMic` + `onMicPress` (variant 'field'; code default false) |
| Clear icon (x, Field Searched and Active) | the clear button, `clearLabel` |
| Action button (sliders-horizontal, Hero) | `onFilterPress` + `filterLabel` (variant 'hero') |

Figma's Show Mic is true by default; in code it is false, and `showMic` requires `onMicPress`, so a mic that does nothing cannot be drawn. Hero always draws its filter button (Figma has no property to hide it), so it requires `onFilterPress`. Show Mic does not touch Hero: Hero has no mic and no clear button in Figma. Figma draws Active only with text; an Active field with an empty value shows the Active frame with the mic when it is on. The caret is the native one in `brand/base`.

## Platform

The same pill on iOS and Material: Figma's Search has no platform-specific values. Field is 44 pt tall and Hero 60 pt. The mic and clear icons (24 pt) and the Field pill grow their hit area to `platform/min-touch-target` (44 pt, 48 dp); the filter button is Button md icon-only (44 pt) and grows to 48 dp on Material. Tapping anywhere on the pill puts the caret in the field.

`Platform behaviour.` The input defaults to `returnKeyType="search"`, `autoCapitalize="none"`, `autoCorrect` off and `spellCheck` off (a query is not prose; override any of them). On Android, Back with the keyboard open hides the keyboard: the system does that, the component adds nothing. Put the results in a ScrollView with `keyboardShouldPersistTaps="handled"` so the first tap on a result opens it.

`Platform behaviour.` The mic and the clear button have no Pressed variant in Figma: on an Android device with convention `material` they draw a borderless native ripple of the icon color at M3's pressed opacity (10 %), as wide as the minimum touch target; iOS shows nothing.

## Accessibility

The input has role `search` and is labelled by `accessibilityLabel`, else `placeholder`. The mic reads "Voice search" (`micLabel`), the clear button "Clear search" (`clearLabel`) and the filter button "Filters" (`filterLabel`); all three are buttons. Figma's Search has no Disabled state, so none is reported. The search icon is decorative and hidden from screen readers.
