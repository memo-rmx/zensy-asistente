<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Native stacks (SwiftUI, Flutter, Compose)

Same model as React Native: tokens and a theme are the installed part, components are source you copy in. Today the base
ships with the **Button** in each stack; port the other components from `docs/specs/components/<Name>.json` (props, enums,
color tokens per state, sizes, a11y, platform differences) and the React Native source, in that order.

Every stack has the same theme API: a color scheme (system, light, dark), a platform convention (`ios` or `material`,
default from the OS), and a brand override equal to `brand.ts` (`color`, `radiusScale`, `fonts`). Read colors, sizes and text
styles from the theme, never write a hex value. The platform picks the pressed look: iOS shows Figma's Pressed colors,
Material keeps the fill and adds a state layer of the label color at 10 %. The hit area grows to 44 (iOS) or 48 (Material)
without changing the layout.

## SwiftUI (iOS 17, macOS 14)

```swift
import AppetiteCore
ContentView().appetiteTheme()   // or .appetiteTheme(scheme: .dark, platform: .material, brand: AppetiteBrand(color: "#0f766e", radiusScale: 1))
AppetiteButton(text: "Pay", type: .brand, variant: .filled, size: .md, iconRight: .glyph(.arrowRight)) { pay() }
AppetiteButton(icon: .glyph(.plus), accessibilityLabel: "Add") { add() }
```

Add `swiftui/` as a Swift package (product `AppetiteCore`), copy `components/AppetiteButton.swift`, `AppetiteGlyph.swift` and
`AppetiteLoadingArc.swift` into your target. The Inter fonts register with the first `.appetiteTheme()`. It is
`AppetiteButton` because SwiftUI owns `Button`.

## Flutter (3.47, Dart 3.13)

```dart
import 'package:appetite_ui/appetite.dart';
AppetiteScope(colorScheme: AppetiteColorScheme.system, brand: const AppetiteBrand(color: '#155dfc', radiusScale: 1), child: MyApp());
Button(text: 'Save', size: ButtonSize.md, iconLeft: AppetiteIconSlot.name('plus'), onPress: save);
```

Add `flutter/` as a path dependency; fonts are declared in its `pubspec.yaml`. `AppetiteTheme` is a `ThemeExtension`:
`AppetiteTheme.of(context)`. `lib/components/button.dart` is copy-in.

## Jetpack Compose (Kotlin 2.4, Compose 1.12, minSdk 24)

```kotlin
AppetiteTheme(colorScheme = AppetiteSchemePreference.System, brand = AppetiteBrand(color = "#155dfc", radiusScale = 1f)) { MyApp() }
AppetiteButton(text = "Save", size = ButtonSize.Md, iconLeft = AppetiteIconSlot.Named("plus"), onPress = ::save)
```

Include the modules `:core` (theme, tokens, Inter font resources) and `:components` from `compose/`; `Button.kt` is copy-in.
Composables carry the `Appetite` prefix (`AppetiteButton`, `AppetiteList`, ...) so they never collide with Material 3;
props, enums and helper types keep the Figma names (`ButtonSize`, `ListTrailing`).
`AppetiteTheme.current` gives the colors and text styles.

Screen readers: SwiftUI, Flutter and Compose have no "busy" or "expanded" flag, so Loading is spoken as "Loading" and
expanded as "Expanded" or "Collapsed". An icon-only Button needs its `accessibilityLabel`.
