---
name: appetite-core
description: Build on-system with Appetite UI, the mobile design system for Figma. Use whenever designing, generating or coding a mobile app screen, component or flow in a file that uses Appetite UI, or when writing SwiftUI, Jetpack Compose, Flutter or CSS against Appetite tokens. Covers which token to apply, the 4pt spacing grid, the radius and type scales, light and dark modes, on-color tokens, pressed and focus states, Liquid Glass, motion springs and presets, tables and charts, the Platform Bridge, iPhone Duo, and choosing between iOS and Android patterns. Triggers on Appetite UI, Appetite tokens, mobile design system, design tokens, iOS pattern, Material 3 pattern, Liquid Glass, iPhone Duo, on-system, semantic token.
license: Included with Appetite UI 2.6 under the Appetite UI License, https://www.appetiteui.com/license
---

# Appetite UI core

You are building inside a system. The values are already decided. Your job is to pick the
right one, not to invent a new one.

## When to use this

Use this skill when you design, generate or implement any mobile UI in a project that uses
Appetite UI. It applies in Figma, in a codebase, and in a chat where you are proposing values.

Do not use it for web or desktop layout. Appetite is mobile only: iPhone, Android phones and
the two displays of iPhone Duo.

## Instructions

1. **Read the tokens before you produce anything.** Load `tokens/tokens.md` or
   `tokens/tokens.json` from the Appetite pack. In Figma, list the six local variable
   collections: Foundations, Color Tokens, Typography, Motion, Platform and Platform Bridge.
   Never work from memory of a previous project or a previous version.

2. **Apply semantic tokens only.** Use `bg/weak-50`, `text/strong-950`, `border/soft-100`,
   `brand/base`. Never apply a Foundations primitive such as `colors/gray/50`. Never type a
   hex value. Never type an rgba. Never bind a component to `platform/ios/*` or
   `platform/m3/*`: those are the vendors' own baselines, read by the Bridge in Native mode.

3. **Take every size from the 4pt scale.** `dimensions/spacing/1` is 4, and the step number is
   the multiplier, so `dimensions/spacing/6` is 24. Half steps `0-5`, `1-5` and `2-5` are for
   optical fixes inside a component, not for layout. Above 12 the scale continues at 14, 16,
   20, 24, 30, 32 and 40. Any value that is not on the scale is wrong.

4. **Take every radius from the radius scale.** `dimensions/radius/*`: none 0, sm 2, base 4,
   md 8, lg 12, xl 16, 2xl 24, 3xl 32, 4xl 40, 5xl 48, full 9999. Buttons, chips and search
   fields are capsules, `full`. Cards, toasts, alerts and menu rows take `2xl`. Context menus
   and the Date Picker take `3xl`. Dialogs, sheets (top corners) and the Time and Color Picker
   cards take `4xl`. The Action Sheet takes `5xl`. Text inputs are underlined and take no
   radius. A shape inset inside a rounded shape takes the outer radius minus the inset, so an
   image 8 inside a 24 card is drawn at 16, `xl`, and a container that holds 24 cards at 24
   padding is `5xl`.

5. **Take every text setting from the twenty text styles.** Ten steps `xs` to `6xl`, each as
   `/default` and `/emphasized`. Headlines `2xl` to `6xl` are set in Inter Display
   (`typography/fontFamily/Heading`) with tracking per size, from -0.24 at `2xl` to -1.2 at
   `6xl`. `xl` to `xs` are set in Inter (`typography/fontFamily/Body`). Three weights:
   `/default` is 400, `/emphasized` is 600 up to `2xl` and 500
   (`typography/fontWeight/heading`) from `3xl` up. Body copy is `base/default`, 16 over 24.
   Titles `xl` and up wrap balanced, text `lg` and down wraps pretty. Never set a family,
   size, weight, line height or tracking by hand.

6. **Bind both modes.** Every surface must resolve in Light and Dark. If you applied a token
   this is automatic. If you typed a value, dark mode is already broken. In Dark a shadow
   barely separates a surface from the page, so sheets, dialogs, menus, pickers and toasts sit
   on `bg/raised`: the white of `bg/white-0` in Light, lifted to the value of `bg/weak-50` in
   Dark. Lift with the token, not with a deeper shadow.

7. **Use on-color tokens on brand and state surfaces.** `text/on-color/strong` and
   `icon/on-color` do not flip with the theme. A white label on a blue button must stay white
   in dark mode. White on `brand/base` measures 5.25:1 in Light and 3.76:1 in Dark, so a white
   label below 18 on brand does not meet AA in Dark.
   At the `base-500` step, white text reaches 4.5:1 only on information and feature. It
   measures 3.81:1 on error, 3.26:1 on faded, and less on warning, away, success, verified,
   stable and highlighted. For a small label on those, use the tinted pattern instead:
   background `state/x/lighter-50`, text `state/x/dark-950`, border `state/x/light-200`.

8. **Draw pressed and focus from their tokens.** A brand filled control presses to
   `brand/pressed`, darker than `brand/base` in both modes so its white label stays above
   4.5:1. Keyboard focus is `focusRing/brand`, or `focusRing/error` on a destructive control: a
   2pt gap in the surface color, then a 2pt ring. Apply it to the control shape, never to the
   hit-area frame, and it takes no room in the layout. An underlined text input has no box to
   ring: focus turns its bottom rule `brand/base`, error turns it `state/error/base-500`.

9. **Draw Liquid Glass with one of three effect styles.** `liquidGlass/Regular` is the
   default for bars, buttons, menus and sheets. `liquidGlass/Clear` lets the content show
   through, with refraction and rim light only. `liquidGlass/Tinted` is for busy backgrounds
   and for Reduce Transparency. Each style carries its own tint (`glass/tint-clear`,
   `glass/tint-regular`, `glass/tint-tinted`), lift, edge and rim, so put it on an empty
   background layer behind the content. On a frame that holds content it recolors the
   children. iOS chrome gets glass and no drop shadow style. Material surfaces get elevation
   and no glass. Inside a glass sheet, a grouped list does not paint its own canvas: make the
   canvas transparent and step the row group up one surface, otherwise the sheet reads as two
   colors above and below its toolbar.

10. **Compose from the library.** Search for an existing component before you draw or write
    one. 198 published components on 79 pages (40 core, 20 Apple, 19 Material 3) cover
    buttons, inputs, lists, cards, tables, charts, calendars, sheets, alerts, toasts, tabs,
    bars, progress, skeletons, the AI chat parts, the Apple platform patterns and the
    Material 3 patterns. A set whose name starts with `_` is a private part: do not place it. If you must
    detach an instance to change a value, that value should have been a variable: say so
    instead of detaching. The thirteen app flows, Calendar, Mail and Paywall among them, and
    the iPhone Duo screens show the system composed. Read them for composition, do not ship them as templates.

11. **Put data in Table and Chart, on their tokens.**
    - Tabular data is a Table, not a stack of rows. It is built column by column with a pinned
      lead column (`table/column/lead` 160, `table/column/default` 120, `table/column/action`
      80). Layout Inset sits in a card or on the 24pt column, Full bleed runs edge to edge when
      the table scrolls sideways. Inside a card, the table radius is the card radius minus the
      padding. Label and value pairs are a Key Value Row.
    - Charts read the chart tokens. `chart/series-1` is the measure the chart is about, then
      `chart/series-2`, `chart/series-3` and `chart/series-4`. Past four categories, group the
      rest into `chart/muted`, which also carries the previous period. `chart/soft` is for
      de-emphasized data. Intensity ramps such as a heatmap use `brand/alpha-10`,
      `brand/alpha-24`, `brand/alpha-48` and `brand/alpha-72`. Use a state color only where it
      means that state, as gains and losses do. Start from the Chart page: sixteen charts plus
      Legend and Sparkline.

12. **Pick the pattern from the platform, not from habit.**
    - Primary action: iOS puts it in the bottom toolbar or in content. Android uses a FAB.
    - Choice of actions: iOS action sheet. Android Modal Sheet or menu.
    - Transient feedback: iOS toast without an action. Android snackbar with one action.
    - A background task the user watches: iOS Live Activity. Android ongoing notification.
    Keep the content area identical across platforms. Only the chrome changes. Set the
    Platform mode on the top frame, never per component: `ios-md`, `ios-lg`, `android`, and
    for the two iPhone Duo displays `ios-duo-outer` and `ios-duo-inner`. On Duo the status bar,
    toolbar and tab bar move into a 96pt rail on the trailing edge (`grid/safe-area/trailing`),
    `platform/bar/bottom-height` is 0, and the inner display adds a 262pt sidebar
    (`platform/duo/sidebar-width`) for a list and detail split. Use the Duo variant of each
    rail part, such as `iOS / Tab Bar - Duo`.

13. **Take motion from the Motion collection.** On iOS and Android, animate with the preset's
    spring: `motion/sheet/enter/spring`, `motion/dialog/enter/spring`,
    `motion/toast/enter/spring`, `motion/toggle/state/spring`. A preset's duration and easing
    pair is for web, or where springs are unavailable. The presets without a spring,
    `motion/sheet/exit/*`, `motion/page/push/*` and `motion/skeleton/pulse/*`, run on their
    duration and easing. Springs: `motion/spring/subtle` for micro interactions,
    `motion/spring/default` for presentation, `motion/spring/bouncy` for hero moments. Curves:
    `motion/easing/decelerate` for what enters, `motion/easing/accelerate` for what leaves,
    `motion/easing/standard` for state changes, `motion/easing/emphasized` for hero
    transitions, `motion/easing/linear` for loops and progress only, never for an entrance.
    Enter is slower than exit, and nothing runs longer than `motion/duration/slower`, 480ms.
    Reduce Motion routes to `motion/duration/instant` or a cross-fade, and keeps the state
    change.

14. **Respect the floors.** Touch targets at least 44 by 44, 48 on Android
    (`platform/min-touch-target`). A control may draw smaller than its target, its hit area may
    not. Body text at least 12. Every animation needs a Reduce Motion fallback.

15. **When no token fits, stop and say so.** Report the gap: what you needed, what the closest
    token is, and what you would add. Do not invent a value and do not round to a hex. A
    dialog exit, for example, has no preset: say so rather than invent one.

## Naming across targets

One token, one name per target. Web, iOS and Android names are the code syntax stored on
each Figma variable, so Dev Mode shows the same name the code uses. Flutter derives its name
from the web one.

```
Figma      bg/weak-50
CSS        var(--ap-bg-weak-50)
SwiftUI    Color.apBgWeak50
Compose    AppetiteTheme.colors.bgWeak50
Flutter    apBgWeak50, Dark value apBgWeak50Dark
```

More pairs: `dimensions/spacing/4` is `var(--ap-space-4)`, `AppetiteSpacing.space4`,
`AppetiteTheme.spacing.space4` and `apSpace4`. `motion/duration/fast` is
`var(--ap-duration-fast)`, `AppetiteMotion.durationFast`, `AppetiteTheme.motion.durationFast`
and `apDurationFast`. A step that starts with a digit moves the digit to the end in Swift and
Kotlin, because neither allows an identifier to start with a number: `2xl/emphasized` is
`AppetiteFont.xl2Emphasized`, and `dimensions/radius/2xl` is `AppetiteRadius.xl2`. CSS keeps
the step: `var(--ap-radius-2xl)`. Every name is listed in `tokens/tokens.md`.

Material roles come through the Platform Bridge, so `MaterialTheme.colorScheme.primary`
already resolves to `brand/base`. Apple roles do the same through `iOS/*`. The Bridge also
carries shape and type, `M3/sys/shape/corner-medium` and `iOS/sys/typography/body`, at the
platform value in both modes, so a platform control keeps its native proportions. Read the
role name in Dev Mode, not the hex.

## Example

**Prompt.** "Add a confirmation card to the checkout screen with a success badge and a
primary button."

**Wrong.**

```swift
VStack(spacing: 15) {
    Text("Order placed").font(.system(size: 17, weight: .bold))
    Text("Arriving Thursday").foregroundColor(Color(hex: "#8E8E93"))
    Text("Confirmed")
        .padding(.horizontal, 10).padding(.vertical, 5)
        .background(Color.green).foregroundColor(.white)
        .cornerRadius(12)
    Button("Track order") { }
        .frame(height: 50).background(Color.blue).cornerRadius(10)
}
.padding(20).background(Color.white).cornerRadius(14)
```

Six defects: off-scale spacing (15, 5) and literals where a token exists (10, 20), a hex, raw
system colors, off-scale radii (14, 10) on shapes that should be a capsule and a `2xl` card, a
hand-set font, and white on green, which measures 2.28:1 and fails AA.

**Right.**

```swift
VStack(alignment: .leading, spacing: AppetiteSpacing.space2) {
    Text("Order placed").font(AppetiteFont.xlEmphasized)
        .foregroundStyle(Color.apTextStrong950)
    Text("Arriving Thursday").font(AppetiteFont.smDefault)
        .foregroundStyle(Color.apTextSub700)

    Text("Confirmed")                                  // tinted, passes AA in both modes
        .font(AppetiteFont.xsEmphasized)
        .padding(.horizontal, AppetiteSpacing.space2)
        .padding(.vertical, AppetiteSpacing.space1)
        .foregroundStyle(Color.apStateSuccessDark950)
        .background(Color.apStateSuccessLighter50)
        .clipShape(.capsule)

    Button("Track order") { }                          // pressed fill: Color.apBrandPressed
        .frame(maxWidth: .infinity, minHeight: AppetiteSpacing.space14)  // Button lg, 56
        .font(AppetiteFont.lgEmphasized)
        .foregroundStyle(Color.apTextOnColorStrong)
        .background(Color.apBrandBase)
        .clipShape(.capsule)                                              // buttons are capsules
}
.padding(AppetiteSpacing.space4)
.background(Color.apBgWeak50)
.clipShape(.rect(cornerRadius: AppetiteRadius.xl2))                   // cards are 2xl
```

Every value is a token. It flips to dark mode with no second stylesheet, it scales with
Dynamic Type, and the badge passes contrast.

## What not to do

- Do not add a token to Foundations and apply it directly. Alias a semantic token to it first.
- Do not use `static/static-white-0` where `text/on-color/strong` is meant. Static is the
  mechanism, on-color is the intent.
- Do not use `static/static-black-1000` for anything but a hardware cutout: the Dynamic
  Island, a notch, a punch-hole. Everything else that looks black is `bg/strong-950`.
- Do not press a brand fill to `brand/dark`. The pressed fill is `brand/pressed`.
- Do not carry old habits into 2.6. The Bridge modes are Brand and Native, not System.
  The separate surface and control glass styles are gone, `dimensions/radius/xl` is 16,
  buttons are capsules, cards are `2xl`, and the code names are the ones above, not the 2.4
  `AppetiteColor` and `AppetiteSpacing.s4` names.
- Do not put a FAB on iOS or a chevron back button on Android.
- Do not lower opacity to make a disabled state. Filled and weak controls take `bg/soft-100`
  with `text/disabled-400`, outline controls keep their outline and take `text/disabled-400`.
- Do not claim a screen is done before checking it in Dark mode.
