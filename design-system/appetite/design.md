# design.md

**Appetite UI 2.6. The system reference for humans and agents.**

This file is the contract. It tells you which value to use, which component to reach for,
and which platform pattern belongs on which platform. Read it before you generate a screen,
write a component, or pick a color.

Companion files: `tokens/tokens.md` holds every value and every code name in table form.
`tokens/tokens.json` is the machine-readable DTCG source. `skills/` holds the agent skills. If
a number here disagrees with `tokens.json`, `tokens.json` wins.

- **Version** 2.6
- **Typefaces** Inter and Inter Display, SIL Open Font License
- **Icons** Lucide, ISC License. 1,676 icon components: 1,667 Lucide icons, 4 filled and
  5 animated, plus the Icon Toggle set
- **Scope** Mobile apps. iOS, Android and the two displays of iPhone Duo. Not web, not
  desktop, not responsive.

---

## 1. How to use this file

If you are an AI agent building inside a Figma file or writing app code:

1. Read section 2. Those rules are not preferences, they are the definition of on-system.
2. Look up the value you need in `tokens.md` before you type a literal.
3. Search the component library before you draw. The library is in section 10.
4. Pick the platform pattern from section 11, not from habit.
5. When you cannot find a token that fits, say so. Do not invent one and do not fall back
   to a hex.

If you are a designer: the same five points apply. The system is opinionated so that you
spend your judgement on the product, not on the twelfth decision about a border radius.

---

## 2. The rules

Twelve rules. Breaking one is a defect, not a style choice.

1. **Semantic tokens only.** Apply `bg/weak-50`, never `colors/gray/50`, never `#F4F5F5`.
   Primitives are internal. They exist so semantic tokens have something to point at.
2. **Every spacing value comes from the 4pt scale.** `spacing/1` is 4px, `spacing/4` is 16px.
   The step number is the multiplier. A 15px gap is a bug.
3. **Every radius comes from the radius scale.** A pill is `radius/full`, not 999.
4. **Type comes from the twenty text styles.** Ten steps, two styles per step. No ad hoc
   size, weight, family, line height or tracking.
5. **Color on a brand surface uses the on-color tokens.** `text/on-color/strong` and
   `icon/on-color` do not flip with the theme, because a blue button stays blue in dark mode.
6. **Both modes, always.** Every surface you build must resolve in Light and Dark. If you
   bound a token, this is free. If you typed a hex, it is broken and you will not see it.
7. **Pressed and focus come from tokens.** A brand fill presses to `brand/pressed`. Keyboard
   focus is `focusRing/brand`, or `focusRing/error` on a destructive control.
8. **Compose from components.** Search the library first. Detaching an instance to change one
   value means the value should have been a variable.
9. **Touch targets are at least 44 by 44.** Apple publishes 44pt, Material publishes 48dp.
   Use 44 as the floor and 48 where the platform is Android.
10. **Platform patterns follow the platform.** A bottom sheet on iOS is not a Material bottom
    sheet. Section 11 is the decision table.
11. **Motion comes from the Motion collection.** Springs on iOS and Android, the duration and
    easing pair on web. Every animation has a Reduce Motion path.
12. **Name things after what they are.** `Frame 12` is a defect. A layer name is the only
    documentation a developer gets when they open your file.

---

## 3. Architecture

Three collections, three jobs. The separation is the reason the system survives a rebrand.

```
Foundations          202 vars   raw values, internal, never applied
   |                            colors/gray/500, dimensions/spacing/4
   v
Color Tokens         191 vars   meaning, Light and Dark modes, the designer API
   |                            bg/weak-50, text/strong-950, brand/base
   v
Platform Bridge      115 vars   Apple and Material role names, Brand and Native modes
                                M3/sys/color/primary, iOS/label, iOS/sys/shape/corner-medium
```

Plus three support collections: **Typography** (33), **Motion** (31), **Platform** (20).
592 variables in total.

**What changed in 2.6.** The Bridge modes are Brand and Native. Brand carries your palette,
so Apple and Material components draw in your colors by default. Shape and type sizes hold
the platform value in both modes, so a platform control keeps its native proportions. New:
`M3/sys/color/primary-state-layer` with its baseline `platform/m3/primary-state-layer`, and
`M3/sys/shape/corner-large-increased`, 20, for the medium FAB.

**Why three layers and not two.** A primitive answers "what color is this". A semantic token
answers "what is this for". A bridge entry answers "what does the platform call this". Collapse
any two and you lose the ability to change one without breaking the others.

**The Bridge is the product.** A variable named `M3/sys/color/primary` pointing at
`brand/base` is what lets a developer open Dev Mode on a Material button and read
`MaterialTheme.colorScheme.primary` instead of a hex. It carries no platform artwork. It is a
reference to a public API name.

**Brand and Native modes.** Every Bridge color resolves two ways. Brand gives your value.
Native gives the untouched platform baseline. Switch the mode on a frame to see exactly what
you changed and what you inherited.

**Code names live on the variables.** Every variable stores its web, iOS and Android name as
code syntax, so Dev Mode, `tokens.md` and the generated code use the same name. Flutter
derives its name from the web one.

---

## 4. Color

### Families

| Family | What it is for |
|---|---|
| `bg/*` | Surfaces. Page, card, sheet, inset, elevated, raised, grouped, glass, scrim. |
| `text/*` | Text. Four levels of emphasis plus disabled. |
| `fg/*` | Glyphs and icons that are not text. Same ladder as text. |
| `border/*` | Hairlines and outlines. Three weights plus white. |
| `brand/*` | Your color. Five steps, a pressed fill and five alphas. |
| `state/*` | Ten meanings: error, warning, success, information, away, feature, verified, highlighted, stable, faded. Four steps each, plus `state/error/dark-700` and `state/pressed/on-strong`. |
| `chart/*` | Four series colors, muted and soft. |
| `glass/*` | The Liquid Glass recipe: tints per level, lift, edge, rim, fills and separators. |
| `static/*` | Values that must not flip. Use only where a theme switch would break the result. |
| `annotation/*` | Redlines on documentation boards. Never in a shipped screen. |
| `platform/ios/*`, `platform/m3/*` | Vendor baselines. Read by Native mode. Never bound to a component. |
| `text/on-color/*`, `icon/on-color` | Content on a brand or state surface. Does not flip. |

### The numeric suffix

`bg/weak-50` carries the primitive step it points at in Light mode. It is a memory aid, not a
promise: in Dark mode `bg/weak-50` resolves to `gray/900`. Read the name, not the number.

### The surface ladder

```
bg/white-0        page background            Light #FFFFFF   Dark #0E0E0F
bg/weak-50        raised surface, cards      Light #F4F5F5   Dark #242427
bg/soft-100       inset, wells, disabled     Light #E9E9EA   Dark #48484A
bg/sub-200        pressed and hover fills    Light #D1D1D6   Dark #636366
bg/sub-300        nested containers          Light #C7C7CC   Dark #8E8E93
bg/elevated       on a filled track          Light #FFFFFF   Dark #48484A
bg/elevated-1     first elevation step       Light #E9E9EA   Dark #2F2F31
bg/elevated-2     pressed on elevated        Light #D1D1D6   Dark #48484A
bg/surface-top    highest neutral surface    Light #DEDEE0   Dark #48484A
bg/raised         floating surfaces          Light #FFFFFF   Dark #242427
bg/strong-950     inverted surfaces          Light #0E0E0F   Dark #FFFFFF
bg/grouped-canvas canvas behind a form       Light #F4F5F5   Dark #0E0E0F
bg/grouped-cell   the row inside that form   Light #FFFFFF   Dark #242427
bg/glass          floating chrome material   white 72% Light, #242426 55% Dark
bg/glass-thick    sheets and alerts          white 92% Light, #242426 88% Dark
bg/scrim          dim behind a modal         black 40% Light, 48% Dark
```

**Floating surfaces sit on `bg/raised`.** Sheets, dialogs, menus, pickers and toasts. In
Light it is the page white. In Dark a shadow barely separates a surface from the page, so
`bg/raised` lifts to the value of `bg/weak-50`. Lift with the token, not with a deeper shadow.

**A grouped list inside a glass sheet does not paint its own canvas.** The sheet material is
the background. Make the canvas transparent and step the row group up one surface, otherwise
the sheet reads as two different colors above and below the toolbar.

### Pressed

`brand/pressed` is the pressed fill of brand filled controls: `blue/700` in Light and
`blue/500` in Dark, one step darker than `brand/base` in both modes, so a white label measures
8.82:1 in Light and 5.25:1 in Dark. `brand/dark` is not a pressed state: in Dark it resolves
lighter than `brand/base`.

### On-color, and the rule the contrast table forces

`text/on-color/strong` is static white. On the `base-500` step it reaches 4.5:1 only on
information (5.25:1) and feature (4.79:1). It measures 3.81:1 on error, 3.26:1 on faded,
3.16:1 on highlighted, 2.89:1 on warning, 2.28:1 on success, 2.13:1 on away, 2.01:1 on
verified and 1.89:1 on stable.

**So use the tinted pattern for those states.** Background `state/x/lighter-50`, text
`state/x/dark-950`, border `state/x/light-200`. It passes in both modes, it reads as a badge
rather than a button, and it is what a banner should look like anyway.

### Known contrast constraints

| Combination | Light | Dark | What to do |
|---|---|---|---|
| `text/on-color/strong` on `brand/base` | 5.25 AA | 3.76, large text only | Fine on buttons at 16 semibold in Light. Do not use for 12px labels in Dark. |
| `text/on-color/strong` on `state/error/base-500` | 3.81 | 3.81 | Large text only. Small labels take the tinted pattern. |
| `text/soft-500` on `bg/white-0` | 3.26 | 8.73 | Placeholder and metadata only. Never body copy in Light. |
| `text/disabled-400` on `bg/white-0` | 2.21 | 5.92 | Disabled state only, which is exempt from AA. |
| `border/sub-200` on `bg/white-0` | 1.52 | 2.11 | Below the 3:1 WCAG asks of an interactive boundary. Never identify a control by its border alone. |

`brand/base` resolves to `blue/500` in Light and `blue/400` in Dark. The Dark step is lighter
so brand text on a dark page passes. The cost is that white on brand in Dark drops to 3.76.

---

## 5. Typography

Ten steps, twenty styles. Headlines `2xl` to `6xl` are set in Inter Display, `xl` and below
in Inter.

| Step | Size / line height | Family | Emphasized weight | Tracking | Dynamic Type anchor |
|---|---|---|---|---|---|
| `6xl` | 60 / 64 | Inter Display | 500 | -1.2 | `.largeTitle` |
| `5xl` | 48 / 52 | Inter Display | 500 | -0.96 | `.largeTitle` |
| `4xl` | 36 / 40 | Inter Display | 500 | -0.54 | `.largeTitle` |
| `3xl` | 30 / 36 | Inter Display | 500 | -0.45 | `.title` |
| `2xl` | 24 / 32 | Inter Display | 600 | -0.24 | `.title2` |
| `xl` | 20 / 28 | Inter | 600 | 0 | `.title3` |
| `lg` | 18 / 28 | Inter | 600 | 0 | `.headline` |
| `base` | 16 / 24 | Inter | 600 | 0 | `.body` |
| `sm` | 14 / 20 | Inter | 600 | +0.1 | `.footnote` |
| `xs` | 12 / 16 | Inter | 600 | +0.1 | `.caption` |

Every `/default` style is 400. Titles `xl` and up wrap balanced, text `lg` and down wraps
pretty, so headings break evenly and paragraphs do not end on a single word. Large type
tightens, small type opens.

**The size is brand. The unit is platform.** The ten steps are one number each and they do not
change between iOS and Android. What changes is how that number scales: `relativeTo:` on iOS,
`sp` on Android, `px` with the user's zoom on web. Never replace them with a fixed size.

**The Bridge carries both type scales.** `iOS/sys/typography/*` and `M3/sys/typescale/*` hold
every Apple text style and every Material type role at the vendor's own size, in Brand and in
Native, so platform chrome keeps its native proportions: Apple's body is 17pt, Material's
display large is 57sp. The twenty Appetite text styles set your own content.

**Three families, by who draws the surface.** `typography/fontFamily/Body` (Inter) and
`typography/fontFamily/Heading` (Inter Display) feed the twenty text styles.
`typography/fontFamily/System` is the face for surfaces the operating system draws: it is
bound directly on text inside the pure platform mirror components, such as the keyboard and
the status bar, and no text style can reach it. `platform/font/brand` and
`platform/font/system` hold a face per Platform mode for a fork that wants one; the text
styles do not route through them.

**Space does not scale, text does.** Never express a padding in a text unit. On Android since
14, `sp` is non-linear, so `4sp + 20sp` is not `24sp` and any layout arithmetic in `sp` is wrong
at every scale but 100 percent. Padding is `dp`, text is `sp`.

---

## 6. Space, radius, border, icon

**Spacing.** 4pt grid. `spacing/1` = 4, `spacing/2` = 8, `spacing/4` = 16, `spacing/6` = 24.
Half steps `0-5` (2), `1-5` (6) and `2-5` (10) exist for optical corrections inside a
component. They are not layout values. `spacing/px` is 1, for hairline offsets. Above 12 the
scale runs 14, 16, 20, 24, 30, 32, 40.

Standard rhythm:

```
4    icon to label inside a chip
8    icon to label inside a button, gap between related controls
12   between list rows in a card
16   gap between cards, padding inside a card
24   screen margin in the example apps, between sections
32   above a screen title
```

**Radius.**

```
radius/none 0    radius/sm 2      radius/base 4    radius/md 8
radius/lg 12     radius/xl 16     radius/2xl 24    radius/3xl 32
radius/4xl 40    radius/5xl 48    radius/full 9999
```

Buttons, chips and search fields are capsules, `radius/full`. Cards, toasts, alerts and menu
rows take `radius/2xl`. Context menus and the Date Picker take `radius/3xl`. Dialogs, the top
corners of sheets and the Time and Color Picker cards take `radius/4xl`. The Action Sheet
takes `radius/5xl`. Text inputs are underlined and take no radius. Small surfaces inside a
component, such as the Checkbox box and chart bars, take `radius/md`. Avatars and circles are
`radius/full`, never a manual half-width.

**Concentric corners.** A shape inset inside a rounded shape takes the outer radius minus the
inset. An image 8 inside a 24 card is drawn at 16, `radius/xl`. A container that holds 24
cards at 24 padding is `radius/5xl`. Get this wrong and the corners read as a mistake even
when nobody can name why.

**Border.** `border/1` is the hairline. `border/2` is a selected outline. `border/0-75`
exists for high-density platform mirrors. `border/4` is decorative. Focus is not a border: it
is the `focusRing/*` effect, see section 7.

**Icons.** Four sizes: `icon/size/sm` 16, `icon/size/md` 20, `icon/size/base` 24,
`icon/size/lg` 32, plus `icon/size/display` 96 for marks that sit beside a logo.
`icon/stroke` is 2: 1,670 of the 1,676 icon masters bind their stroke to it, and instances at
22 and 24 inherit it. Smaller instances carry their own lighter weight (1.75 at 18 and 20, 1.5
or 1.33 at 16, 1.17 to 1.25 at 12 and 14) and larger ones a heavier one (2.25 at 28 to 34,
2.5 at 36 and up). A 2px stroke on a 14px glyph reads as a blob. The platform mirror pages
keep the native weights instead, because there the glyph belongs to the operating system.

> Naming note: the icon scale reads sm 16, md 20, base 24, lg 32, so `base` sits above `md`.
> `base` is the default size, not the middle of the scale. Read the value, not the position.

---

## 7. Elevation, blur, focus and glass

Four families, four jobs. Do not mix them.

**Drop shadows**, six steps `xs` through `2xl`, plus `dropShadow/edge` for a pinned column or
a panel that content scrolls under. Each step is a two-layer shadow: a tight contact shadow
plus a wide ambient one. Use on Material surfaces and on cards. Elevation on Material is
correct and expected.

**Backdrop blur**, four steps `sm` 8, `md` 16, `lg` 24, `xl` 40. Use behind bars and scrims
where content must stay legible through the surface. Four progressive styles, `edgeTop`,
`edgeBottom`, `edgeLeft` and `edgeRight`, ramp from 0 to 12 toward the outer edge and belong to
Scroll Edge: content that scrolls under a bar or past the end of a row gets a Scroll Edge
instance, never a hand-drawn gradient.

**Focus rings**, `focusRing/brand` and `focusRing/error`: a 2pt gap in the surface color, then
a 2pt ring. Apply to the control shape, never to a hit-area frame. They take no room in the
layout.

**Liquid Glass**, three effect styles, the three stops of the iOS 27 transparency setting.

| Style | Use |
|---|---|
| `liquidGlass/Regular` | The default, for bars, buttons, menus and sheets. |
| `liquidGlass/Clear` | Content shows through, refraction and rim light only. For controls over media. |
| `liquidGlass/Tinted` | Busy backgrounds, and the Reduce Transparency fallback. |

Each style carries its own tint (`glass/tint-regular`, `glass/tint-clear`,
`glass/tint-tinted`), a lift (`glass/lift`), a darkened edge (`glass/edge-shade`) and a top rim
(`glass/rim-light`), all bound to Color Tokens, so it follows Light and Dark. Put the style on
an empty background layer behind the content. On a frame that holds content it recolors the
children.

**The one hard rule.** iOS chrome gets glass and no drop shadow style. A Material surface gets
elevation and no glass. A Material card with a glass effect is wrong, and so is an iOS sheet
with `dropShadow/xl`.

---

## 8. Motion

**Durations.** `instant` 0, `fast` 120, `base` 200, `slow` 320, `slower` 480 ms.

**Easing.** `standard` for most state changes. `decelerate` for things entering.
`accelerate` for things leaving. `linear` for loops and progress, never for an entrance.
`emphasized` for hero transitions.

**Springs.** `subtle` (response 0.30, damping 0.90), `default` (0.40 / 0.80), `bouncy`
(0.50 / 0.65). Springs are first class because that is how SwiftUI and Material 3 actually
animate. Prefer a spring over a curve for anything a finger drives.

**Presets.** Seven: sheet enter and exit, dialog enter, toast enter, toggle state, page push,
skeleton pulse. Each carries a duration and an easing. Sheet enter, dialog enter, toast enter
and toggle state also carry a spring, and on iOS and Android the spring is the one to use. The
duration and easing pair is for web, or where springs are unavailable.

**Animated components.** Ten components on `❖ Motion` play their own state change on the Figma
timeline with the timing of a preset: `Motion / Toggle`, `Motion / Checkbox`, `Motion / Radio`,
`Motion / Button`, `Motion / Toast`, `Motion / Dialog`, `Motion / Sheet`, `Motion / Page Push`,
`Motion / Skeleton` and `Motion / Confetti`. Every chart except Legend animates, and eight
example screens enter in reading order.

**In code.** SwiftUI gets `Animation.spring` values, Compose an `AppetiteSpring` with `spec()`,
Flutter a `SpringDescription`, and CSS a `linear()` curve per spring with a matching
`-duration` variable, so the web can run the same spring.

Rules:

- Enter is slower than exit. A sheet arrives at `base`, it leaves at `fast`.
- Nothing on a phone runs longer than `slower`. If it needs more, it is a transition between
  screens, not a micro interaction.
- Every animation degrades under Reduce Motion: route to `instant` or a cross-fade, and keep
  the state change.

---

## 9. Platform: how one system covers both

One collection, `Platform`, five modes: `ios-md`, `ios-lg`, `android`, and the two iPhone
Duo displays, `ios-duo-outer` and `ios-duo-inner`. Twenty variables. Set the mode on a
top-level frame: the grid styles, the safe areas and every component that binds a Platform
variable follow it. There is no second component library and no second token set.

| Token | ios-md | ios-lg | android | ios-duo-outer | ios-duo-inner |
|---|---|---|---|---|---|
| `grid/safe-area/top` | 59 | 62 | 52 | 24 | 24 |
| `grid/safe-area/bottom` | 34 | 34 | 24 | 24 | 24 |
| `grid/safe-area/trailing` | 0 | 0 | 0 | 96 | 96 |
| `grid/columns` | 4 | 4 | 4 | 4 | 6 |
| `platform/min-touch-target` | 44 | 44 | 48 | 44 | 44 |
| `platform/bar/top-height` | 44 | 44 | 64 | 44 | 44 |
| `platform/bar/bottom-height` | 49 | 49 | 64 | 0 | 0 |
| `platform/list-row/min-height` | 44 | 44 | 56 | 44 | 44 |
| `platform/control/corner` | 8 | 8 | full | 8 | 8 |
| `platform/card/corner` | 12 | 12 | 12 | 12 | 12 |
| `platform/sheet/corner` | 12 | 12 | 28 | 12 | 12 |
| `platform/dialog/corner` | 12 | 12 | 28 | 12 | 12 |
| `platform/switch/track-width` | 64 | 64 | 52 | 64 | 64 |
| `platform/switch/track-height` | 28 | 28 | 32 | 28 | 28 |
| `platform/screen-padding` | 16 | 16 | 16 | 16 | 16 |
| `platform/font/brand` | Inter | Inter | Inter | Inter | Inter |
| `platform/font/system` | Inter | Inter | Inter | Inter | Inter |
| `platform/duo/sidebar-width` | 0 | 0 | 0 | 0 | 262 |
| `platform/duo/device-corner` | 48 | 48 | 48 | 48 | 48 |
| `platform/duo/pane-corner` | 26 | 26 | 26 | 26 | 26 |

**iPhone Duo.** The outer display is 466 by 678 pt, the inner display 951 by 669 pt in
landscape. The status bar, toolbar and tab bar move into a 96pt rail on the trailing edge, so
the bottom bar height is 0. The inner display adds a 262pt sidebar for a list and detail
split. Use the Duo variant of each rail part, such as `iOS / Tab Bar - Duo`.

**In code, not just in Figma.** All four targets carry the five modes, so the mock-up and the
build agree:

```css
[data-platform="android"] { /* --ap-platform-min-touch-target: 48px */ }
```

```swift
AppetitePlatform.values(for: .android).minTouchTarget   // 48
```

```kotlin
AppetiteTheme(platform = AppetitePlatformMode.ANDROID) {
    // AppetiteTheme.platform.minTouchTarget is 48.dp
}
```

```dart
AppetitePlatformValues.android.platformMinTouchTarget   // 48.0
```

**Where these numbers come from, honestly.** Apple publishes almost no control geometry. The
public figures are the 44pt minimum target and the 11pt minimum text size. Material publishes
exact values for nearly everything, and those are cited in each variable's description. Every
other iOS number here is an Appetite decision taken on the Appetite scale. The file says so on
each variable rather than implying a specification that does not exist.

**What it does not cover.** Platform chrome is different, not just differently sized. A tab
bar is not a navigation bar with other numbers, and a FAB has no iOS equivalent at all.
Chrome lives in the platform pattern pages. Content lives in the Appetite components. Section
11 is the dividing line.

---

## 10. Components

Search here before you draw. Every component set is documented in the file, and every
component carries a description that states intent and names its platform equivalent.

198 published components (160 component sets and 38 standalone components) with 2,203
variants, on 79 component pages: 40 core, 20 Apple, 19 Material 3.

### Core library, 40 pages

**Input and control**
Button (Button, Quick Action Button, Social Button, Compact Button, Floating Action Button,
Button / Overlay, Slide Button), Checkbox, Radio, Toggle, Slider and Range Slider, Segmented Control, Text
Input, Text Area, Chip Input, Counter Input, Digit Input, Stepper, Composer, Search, File
Upload, Rating and Rating / Score, Date Picker, Time Picker, Color Picker, DropdownMenu,
Progress Steps and Timeline Step.

**Content and structure**
Vertical Card, Horizontal Card, Icon Card, Plan Card, Payment Card, Brand Backdrop, List,
Price Row, Section Header,
Accordion, Divider, Avatar and Avatar group, Icon Tile, Badge and Badge / Overlay, Chip, Breadcrumb, Tabs, Top Bar,
Toolbar, Navigation, Navigation Drawer, Scroll Edge, Pagination.

**Data**
Table with a pinned lead column, sixteen charts plus Chart / Legend and Sparkline, Trend Chip,
Key Value Row, and Live Card in five types: Progress, Steps, Route, Ring and Bars.

**Calendar**
Calendar Event, Time Grid, Week Strip and Now Indicator, for day, week and agenda views.

**Feedback and overlay**
Alert, Empty State, Modal, Modal Sheet, Action Sheet, Toast, Tooltip, Context Menu, Spinner,
Progress Bar, Progress Ring, Typing Indicator, Skeleton.

**AI**
AI / Message and AI / Prompt Composer, the two parts an assistant screen cannot borrow from
anywhere else.

**Motion**
The ten animated components on `❖ Motion`, see section 8.

### Apple platform, 20 pages

Action Sheet, Activity View, Alert, Button, Controls, Dynamic Island, Face ID, Keyboard, List,
Live Activity, Menu, Notification, Page Control, Picker, Sheet, Status Bar, Tab Bar, Text
Field, Toggle, Toolbar.

### Material 3 platform, 19 pages

App Bar, Button, Card, Checkbox, Chip, Dialog, Keyboard, List, Navigation Bar, Picker,
Progress, Radio Button, Sheet, Snackbar, Status Bar, Switch, Text Field, Toolbar, Tooltip.
Button covers the three FAB sizes, Button group, Split button and FAB menu.

### Naming conventions

- A component set prefixed `_` is a private building block. Do not place it directly. It lives
  in a section titled `_Unpublished Components` on a `bg/weak-50` background.
- Variant property names describe the axis: `Type`, `Style`, `Size`, `State`. A Button is
  `Type=Brand, Style=Filled, Size=md, State=Default`.
- Components ship empty. Sample content belongs on the example boards and in the app screens.

### Application screens

Thirteen app flows with 116 screens, plus 8 iPhone Duo screens, each in Light and Dark:
Onboarding, Settings, Empty State, Finance, Fitness, Social, AI, Booking, Foodie, Tasks,
Calendar, Mail and Paywall. They exist to show the system composed, not as templates to ship.
The App Store and Google Play pages hold the store icons and screenshots.

---

## 11. Choosing a platform pattern

The single most common mistake in a cross-platform mobile design is a pattern that belongs to
the other platform. Use this table.

| Job | iOS | Android, Material 3 |
|---|---|---|
| Primary action on a screen | Bottom toolbar action, or a prominent button in content | Floating action button |
| Top-level navigation | Tab bar, bottom, minimizes on scroll | Navigation bar, bottom, 64dp |
| Screen title | Large title that collapses to inline on scroll | Top app bar, small to large |
| Present a choice of actions | Action sheet from the bottom | Bottom sheet or menu |
| Confirm a destructive action | Alert, destructive role last | Basic dialog, confirming action right |
| Transient feedback | Toast, no action | Snackbar, one optional action |
| Secondary panel | Sheet with medium and large detents | Bottom sheet, drag handle |
| Switch a boolean | Toggle | Switch, with the icon variant where state is not obvious |
| Show progress in a flow | Progress Steps | Progress Steps |
| Reveal actions on a row | Swipe actions, destructive furthest from the thumb | Swipe to dismiss, or an overflow menu |
| Long-press actions | Context menu with a preview | Context menu, no preview |
| Back | Swipe from the left edge plus a chevron | System back plus an up arrow |
| Search | Field in the bottom toolbar, or a search tab | Search bar, 56dp, elevated |
| Background task the user watches | Live Activity, Lock Screen and Dynamic Island | Ongoing notification |
| Chrome on iPhone Duo | Status bar, toolbar and tab bar in the trailing rail | Not applicable |

**Do not:** put a FAB on iOS. Put a Material snackbar with an action on iOS. Use an iOS
segmented control as Android tabs. Put a chevron back button on Android where the system
already provides back.

**Do:** keep the content area identical across platforms. Only the chrome changes. That is
the whole point of a token layer under a native shell.

---

## 12. Developer handoff

What a developer gets, and where each piece comes from. Every file below is generated by
Style Dictionary v5 from `tokens/tokens.json`, which is exported from the Figma library.

| Artifact | Contents |
|---|---|
| `tokens/tokens.json` | W3C DTCG source. Aliases intact, modes, code syntax and descriptions in `$extensions`. Text and effect styles included. |
| `tokens/tokens.light.json`, `tokens.dark.json` | Fully resolved, no aliases, for simple pipelines. |
| `tokens/tokens.md` | Every token, every value, every code name, in table form. |
| `tokens/css/appetite.css` | Custom properties, Dark through `[data-theme="dark"]`, `.dark` or the media query, `[data-platform]` and `[data-bridge]` blocks, text style classes, shadows, focus rings and Liquid Glass classes. |
| `tokens/swift/AppetiteTokens.swift` | Dynamic colors as `Color.ap*`, spacing, radius, type, motion springs, platform values, Dynamic Type text styles. |
| `tokens/compose/AppetiteTokens.kt` | `AppetiteTheme` with colors, spacing, shapes, type, motion, grid and platform, plus a Material 3 color scheme, shapes and typography from the Bridge. |
| `tokens/flutter/appetite_tokens.dart` | `ap*` constants, an `AppetiteColors` theme extension, text styles, shadows, and `AppetiteTheme.light()` and `.dark()`. |
| `tokens/build/` | The Style Dictionary configuration that regenerates every file above. |

**Naming across targets.** One token, one name per target:

```
Figma      bg/weak-50
CSS        var(--ap-bg-weak-50)
SwiftUI    Color.apBgWeak50
Compose    AppetiteTheme.colors.bgWeak50
Flutter    apBgWeak50, Dark value apBgWeak50Dark
```

Type steps that start with a digit are moved to the end in Swift and Kotlin, because neither
allows an identifier to start with a number: `2xl/emphasized` is `AppetiteFont.xl2Emphasized`.

**Material 3 comes for free.** `AppetiteTheme { }` in Compose and `AppetiteTheme.light()` in
Flutter build a real color scheme from the Platform Bridge, so
`MaterialTheme.colorScheme.primary` already carries your brand. The five shape roles and the
fifteen type roles keep the Material 3 metrics, and the type roles are set in your fonts. Pass
`AppetiteBridgeMode.Native` to see the untouched Material baseline.

**Regenerate, do not edit.** Every generated file carries a do-not-edit header. Change a value
in `tokens.json`, then run `npm install` and `npm run build` in `tokens/build`. Editing an
output means the next build silently reverts your change.

---

## 13. Accessibility

- **Touch targets.** 44 minimum, 48 on Android. Applies to the hit area, not the visible box.
  A 24px icon button still needs a 44px target.
- **Contrast.** White text on `state/*/base-500` reaches AA only on information and feature.
  Use the tinted pattern. See section 4.
- **Focus.** Button, Social Button, Checkbox, Radio, Toggle and the text inputs have a
  Focused state drawn with `focusRing/brand`.
- **Dynamic Type.** The Swift output is anchored. Test at the largest accessibility size.
  A screen that breaks at AX5 is not done.
- **Reduce Motion.** Every animation needs a cross-fade or instant fallback.
- **Reduce Transparency.** Liquid Glass falls back to `liquidGlass/Tinted`.
- **Do not encode meaning in color alone.** A state color always ships with an icon or a
  label.

---

## 14. Out of scope, on purpose

Naming what the system does not do is part of the specification.

- **Web and desktop.** No responsive breakpoints, no hover-first patterns, no viewport units.
- **Tablets.** iPad layouts are not built. The inner display of iPhone Duo is the one wide
  layout, with its sidebar and rail.
- **A unified component layer.** Tokens are shared across platforms. Components are not.
  Appetite ships tokens as code and components as specification. There is no cross-platform
  UI package, because a real one does not exist.
- **Vendor design kits.** No Apple or Google asset ships inside this file. Platform patterns
  are drawn in Appetite geometry against public API names. If you need Apple's own kit, get it
  from Apple.
- **Deliberate hardcoded values.** Country flags and third-party brand marks, which must not
  be recolored. Native metrics with no Appetite equivalent inside the platform mirrors. Cover
  art and photography. And `static/static-black-1000`, the unlit panel of a hardware cutout,
  which is pure black in both modes.

---

## 15. Quick answers

**Which background do I use for a card?** `bg/weak-50` on a `bg/white-0` page, at
`radius/2xl`. If the card is already inside a sheet, go one step further to `bg/soft-100` or
`bg/sub-300`.

**What color is a disabled button?** Filled and weak buttons take `bg/soft-100` with
`text/disabled-400`. Outline buttons keep their outline and take `text/disabled-400`. Do not
lower the opacity of the enabled state.

**What does a pressed brand button use?** `brand/pressed`. Not `brand/dark`.

**How do I tint an icon inside a button?** `icon/on-color` on a brand container.
`fg/strong-950` on a neutral one. Never `text/*` on a glyph.

**What is the gap between a label and its input?** `spacing/2`, 8px. Between field groups,
`spacing/4`.

**Which effect on a bottom sheet?** On iOS, `liquidGlass/Regular` on the sheet's background
layer, and no shadow style. On Android, `dropShadow/xl` on `bg/raised`.

**How long should a sheet take to appear?** On iOS and Android, `motion/sheet/enter/spring`,
the default spring. On web, `motion/sheet/enter/duration`, 200ms, with easing `decelerate`.

**Why does my glass panel recolor its content?** The `liquidGlass/*` style sits on the frame
that holds the content. Move it to an empty background layer behind the content.

**Can I add a color?** Add it to Foundations, alias a semantic token to it, then use the
semantic token. Never apply a new primitive directly.

---

Appetite UI 2.6. Questions: hi@appetiteui.com
