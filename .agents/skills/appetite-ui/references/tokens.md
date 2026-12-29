<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Tokens

Every value a screen needs, by its React Native path on `useAppetiteTheme().tokens`, with the Figma
variable name (what Dev Mode shows) and the resolved values. Semantic color tokens change with the
color scheme; use them, not the primitives. Values are resolved for the default Platform Bridge mode
(`brand`).

```tsx
const { tokens: t } = useAppetiteTheme();
t.colors.bgWhite0; t.spacing.space4; t.shapes.lg; textStyle(t, 'base/emphasized');
```

## Text styles

Use `textStyle(tokens, name)` with one of Figma's 20 text styles: `xs/default`, `xs/emphasized`, `sm/default`, `sm/emphasized`, `base/default`, `base/emphasized`, `lg/default`, `lg/emphasized`, `xl/default`, `xl/emphasized`, `2xl/default`, `2xl/emphasized`, `3xl/default`, `3xl/emphasized`, `4xl/default`, `4xl/emphasized`, `5xl/default`, `5xl/emphasized`, `6xl/default`, `6xl/emphasized`.

## Colors (semantic: light and dark)

| Token | Figma | Light | Dark | Use |
| --- | --- | --- | --- | --- |
| `colors.staticWhite0` | static/static-white-0 | #ffffff | #ffffff | Non-flipping white. |
| `colors.staticBlack950` | static/static-black-950 | #0e0e0f | #0e0e0f | Non-flipping black. |
| `colors.staticBlack1000` | static/static-black-1000 | #000000 | #000000 | Pure black for hardware surfaces: Dynamic Island, notch, punch-hole. |
| `colors.staticWhiteAlpha20` | static/static-white-alpha-20 | #ffffff33 | #ffffff33 | Alpha lives in the token, never in the paint. |
| `colors.staticWhiteAlpha25` | static/static-white-alpha-25 | #ffffff40 | #ffffff40 | Alpha lives in the token, never in the paint. |
| `colors.staticWhiteAlpha40` | static/static-white-alpha-40 | #ffffff66 | #ffffff66 | Alpha lives in the token, never in the paint. |
| `colors.staticWhiteAlpha60` | static/static-white-alpha-60 | #ffffff99 | #ffffff99 | Alpha lives in the token, never in the paint. |
| `colors.staticWhiteAlpha70` | static/static-white-alpha-70 | #ffffffb2 | #ffffffb2 | Alpha lives in the token, never in the paint. |
| `colors.staticWhiteAlpha45` | static/static-white-alpha-45 | #ffffff73 | #ffffff73 | Alpha lives in the token, never in the paint. |
| `colors.staticBlackAlpha20` | static/static-black-alpha-20 | #00000033 | #00000033 | Alpha lives in the token, never in the paint. |
| `colors.staticBlackAlpha40` | static/static-black-alpha-40 | #00000066 | #00000066 | Alpha lives in the token, never in the paint. |
| `colors.staticBlackAlpha60` | static/static-black-alpha-60 | #00000099 | #00000099 | Alpha lives in the token, never in the paint. |
| `colors.staticFacebookBlue` | static/static-facebook-blue | #1877f2 | #1877f2 | Facebook brand blue for Social Button, identical in both modes. |
| `colors.staticFacebookBluePressed` | static/static-facebook-blue-pressed | #106be1 | #106be1 | Pressed state of the Facebook Social Button. |
| `colors.bgWhite0` | bg/white-0 | #ffffff | #0e0e0f | Page background. |
| `colors.bgWeak50` | bg/weak-50 | #f4f5f5 | #242427 | Subtle raised surface. |
| `colors.bgSoft100` | bg/soft-100 | #e9e9ea | #48484a | Second surface step. |
| `colors.bgSub200` | bg/sub-200 | #d1d1d6 | #636366 | Third surface step. |
| `colors.bgSurface800` | bg/surface-800 | #2f2f31 | #d1d1d6 | Inverted surface, one step below strong. |
| `colors.bgStrong950` | bg/strong-950 | #0e0e0f | #ffffff | Fully inverted surface. |
| `colors.bgSub300` | bg/sub-300 | #c7c7cc | #8e8e93 | Deepest non-inverted surface. |
| `colors.bgGlass` | bg/glass | #ffffffb8 | #2424268c | Translucent chrome surface. |
| `colors.bgGlassThick` | bg/glass-thick | #ffffffeb | #242426e0 | Thick Liquid Glass for surfaces that carry content: sheets, alerts, action sheets, activity views. |
| `colors.bgGroupedCanvas` | bg/grouped-canvas | #f4f5f5 | #0e0e0f | Canvas behind grouped lists and forms. |
| `colors.bgGroupedCell` | bg/grouped-cell | #ffffff | #242427 | Cell surface inside grouped lists and forms. |
| `colors.bgElevated` | bg/elevated | #ffffff | #48484a | Elevated surface on a filled track, light white-0, dark soft-100. |
| `colors.bgScrim` | bg/scrim | #00000066 | #0000007a | Dimming layer behind a modal, sheet or drawer. |
| `colors.bgElevated1` | bg/elevated-1 | #e9e9ea | #2f2f31 | First elevation step above the page. |
| `colors.bgElevated2` | bg/elevated-2 | #d1d1d6 | #48484a | Second elevation step. |
| `colors.bgSurfaceTop` | bg/surface-top | #dedee0 | #48484a | color.bg.surface-top · Highest neutral surface in the stack, one step above elevated-1. |
| `colors.bgRaised` | bg/raised | #ffffff | #242427 | Floating surfaces: sheets, dialogs, menus, pickers and toasts. |
| `colors.textWhite0` | text/white-0 | #ffffff | #0e0e0f | Text on an inverted surface. |
| `colors.textDisabled400` | text/disabled-400 | #aeaeb2 | #8e8e93 | Disabled label text. |
| `colors.textSoft500` | text/soft-500 | #636366 | #aeaeb2 | Tertiary text. |
| `colors.textSub700` | text/sub-700 | #48484a | #c7c7cc | Secondary text. |
| `colors.textStrong950` | text/strong-950 | #0e0e0f | #ffffff | Primary text. |
| `colors.textOnColorStrong` | text/on-color/strong | #ffffff | #ffffff | Primary text on a brand or colored surface. |
| `colors.textOnColorSubtle` | text/on-color/subtle | #ffffffe0 | #ffffffe0 | Secondary text on a brand or colored surface. |
| `colors.fgWhite0` | fg/white-0 | #ffffff | #0e0e0f | Icon on an inverted surface. |
| `colors.fgDisabled400` | fg/disabled-400 | #aeaeb2 | #8e8e93 | Disabled icon. |
| `colors.fgSoft500` | fg/soft-500 | #8e8e93 | #aeaeb2 | Tertiary icon. |
| `colors.fgSub700` | fg/sub-700 | #48484a | #c7c7cc | Secondary icon. |
| `colors.fgStrong950` | fg/strong-950 | #0e0e0f | #ffffff | Primary icon. |
| `colors.borderWhite0` | border/white-0 | #ffffff | #0e0e0f | Border on an inverted surface. |
| `colors.borderSoft100` | border/soft-100 | #e9e9ea | #2f2f31 | Hairline divider. |
| `colors.borderSub200` | border/sub-200 | #d1d1d6 | #48484a | Default border. |
| `colors.borderStrong950` | border/strong-950 | #0e0e0f | #ffffff | High-emphasis border. |
| `colors.brandLighter` | brand/lighter | #eff6ff | #132150 | Brand tint background. |
| `colors.brandLight` | brand/light | #dbeafe | #0d2673 | Brand tint, one step stronger. |
| `colors.brandBase` | brand/base | #155dfc | #2b7fff | The brand color. |
| `colors.brandDark` | brand/dark | #193cb8 | #82bfff | Strong brand step. |
| `colors.brandDarker` | brand/darker | #1c398e | #bedbff | Brand text on a brand tint background. |
| `colors.brandAlpha10` | brand/alpha-10 | #2b7fff1a | #2b7fff1a | Brand at 10% alpha. |
| `colors.brandAlpha16` | brand/alpha-16 | #2b7fff29 | #2b7fff29 | Brand at 16% alpha. |
| `colors.brandAlpha24` | brand/alpha-24 | #2b7fff3d | #2b7fff3d | Brand at 24% alpha. |
| `colors.brandAlpha48` | brand/alpha-48 | #2b7fff7a | #2b7fff7a | Brand at 48 percent. |
| `colors.brandAlpha72` | brand/alpha-72 | #2b7fffb8 | #2b7fffb8 | Brand at 72 percent. |
| `colors.brandPressed` | brand/pressed | #193cb8 | #155dfc | Pressed fill of brand filled controls. |
| `colors.stateFadedLighter50` | state/faded/lighter-50 | #f4f5f5 | #6a728229 | Semantic status: neutral, no status. |
| `colors.stateFadedLight200` | state/faded/light-200 | #d1d1d6 | #6a72823d | Semantic status: neutral, no status. |
| `colors.stateFadedBase500` | state/faded/base-500 | #8e8e93 | #636366 | Semantic status: neutral, no status. |
| `colors.stateFadedDark950` | state/faded/dark-950 | #0e0e0f | #c7c7cc | Semantic status: neutral, no status. |
| `colors.stateInformationLighter50` | state/information/lighter-50 | #eff6ff | #2b7fff29 | Semantic status: informational. |
| `colors.stateInformationLight200` | state/information/light-200 | #bedbff | #2b7fff3d | Semantic status: informational. |
| `colors.stateInformationBase500` | state/information/base-500 | #155dfc | #155dfc | Semantic status: informational. |
| `colors.stateInformationDark950` | state/information/dark-950 | #132150 | #82bfff | Semantic status: informational. |
| `colors.stateErrorLighter50` | state/error/lighter-50 | #fef2f2 | #fb2c3629 | Semantic status: destructive and error. |
| `colors.stateErrorLight200` | state/error/light-200 | #ffc9c9 | #fb2c363d | Semantic status: destructive and error. |
| `colors.stateErrorBase500` | state/error/base-500 | #fb2c36 | #fb2c36 | Semantic status: destructive and error. |
| `colors.stateErrorDark950` | state/error/dark-950 | #460809 | #ffa2a2 | Semantic status: destructive and error. |
| `colors.stateErrorDark700` | state/error/dark-700 | #c10007 | #ffa2a2 | Destructive text one step lighter than dark-950. |
| `colors.stateWarningLighter50` | state/warning/lighter-50 | #fff7ed | #ff690029 | Semantic status: warning and caution. |
| `colors.stateWarningLight200` | state/warning/light-200 | #ffd6a7 | #ff69003d | Semantic status: warning and caution. |
| `colors.stateWarningBase500` | state/warning/base-500 | #ff6900 | #f54900 | Semantic status: warning and caution. |
| `colors.stateWarningDark950` | state/warning/dark-950 | #441306 | #ffb86a | Semantic status: warning and caution. |
| `colors.stateAwayLighter50` | state/away/lighter-50 | #fffbeb | #fe9a0029 | Semantic status: pending and away. |
| `colors.stateAwayLight200` | state/away/light-200 | #fee685 | #fe9a003d | Semantic status: pending and away. |
| `colors.stateAwayBase500` | state/away/base-500 | #fe9a00 | #e17100 | Semantic status: pending and away. |
| `colors.stateAwayDark950` | state/away/dark-950 | #461901 | #ffd230 | Semantic status: pending and away. |
| `colors.stateSuccessLighter50` | state/success/lighter-50 | #f0fdf4 | #22c55e29 | Semantic status: success and confirmation. |
| `colors.stateSuccessLight200` | state/success/light-200 | #bbf7d0 | #22c55e3d | Semantic status: success and confirmation. |
| `colors.stateSuccessBase500` | state/success/base-500 | #22c55e | #16a34a | Semantic status: success and confirmation. |
| `colors.stateSuccessDark950` | state/success/dark-950 | #09361b | #86efac | Semantic status: success and confirmation. |
| `colors.stateFeatureLighter50` | state/feature/lighter-50 | #efebff | #7d52f429 | Semantic status: new feature and premium. |
| `colors.stateFeatureLight200` | state/feature/light-200 | #cac0ff | #7d52f43d | Semantic status: new feature and premium. |
| `colors.stateFeatureBase500` | state/feature/base-500 | #7d52f4 | #693ee0 | Semantic status: new feature and premium. |
| `colors.stateFeatureDark950` | state/feature/dark-950 | #351a75 | #a897ff | Semantic status: new feature and premium. |
| `colors.stateVerifiedLighter50` | state/verified/lighter-50 | #ebf8ff | #47c2ff29 | Semantic status: verified and trusted. |
| `colors.stateVerifiedLight200` | state/verified/light-200 | #c0eaff | #47c2ff3d | Semantic status: verified and trusted. |
| `colors.stateVerifiedBase500` | state/verified/base-500 | #47c2ff | #35ade9 | Semantic status: verified and trusted. |
| `colors.stateVerifiedDark950` | state/verified/dark-950 | #124b68 | #97dcff | Semantic status: verified and trusted. |
| `colors.stateHighlightedLighter50` | state/highlighted/lighter-50 | #ffebf4 | #fb4ba329 | Semantic status: highlighted and promotional. |
| `colors.stateHighlightedLight200` | state/highlighted/light-200 | #ffc0df | #fb4ba33d | Semantic status: highlighted and promotional. |
| `colors.stateHighlightedBase500` | state/highlighted/base-500 | #fb4ba3 | #e9358f | Semantic status: highlighted and promotional. |
| `colors.stateHighlightedDark950` | state/highlighted/dark-950 | #68123d | #ff97cb | Semantic status: highlighted and promotional. |
| `colors.stateStableLighter50` | state/stable/lighter-50 | #e4fbf8 | #22d3bb29 | Semantic status: stable and healthy. |
| `colors.stateStableLight200` | state/stable/light-200 | #c2f5ee | #22d3bb3d | Semantic status: stable and healthy. |
| `colors.stateStableBase500` | state/stable/base-500 | #22d3bb | #1daf9c | Semantic status: stable and healthy. |
| `colors.stateStableDark950` | state/stable/dark-950 | #0b463e | #84ebdd | Semantic status: stable and healthy. |
| `colors.statePressedOnStrong` | state/pressed/on-strong | #ffffff1a | #0307121a | Press state layer for a control on an inverted or strong surface, where a normal dark ripple would disappear. |
| `colors.iconOnColor` | icon/on-color | #ffffff | #ffffff | Icon on a brand or colored surface. |
| `colors.glassFill` | glass/fill | #0307121a | #ffffff29 | Fill behind a control sitting on glass. |
| `colors.glassFillStrong` | glass/fill-strong | #0307123d | #ffffff3d | Heavier fill on glass, for grabbers and pressed chrome. |
| `colors.glassSeparator` | glass/separator | #0307121a | #ffffff1a | Hairline between rows on a glass surface. |
| `colors.glassEdge` | glass/edge | #dbdbdb | #a6a6a6 | Hairline edge color of a Liquid Glass surface, #DBDBDB in Light and #A6A6A6 in Dark. |
| `colors.glassShadow` | glass/shadow | #00000040 | #00000073 | Lift shadow color under a Liquid Glass surface, black at 25% in Light and 45% in Dark. |
| `colors.glassRim` | glass/rim | #282828 | #1a1a1a | Liquid Glass rim highlight, the color of a LINEAR_DODGE inner shadow: #282828 in Light, #1A1A1A in Dark. |
| `colors.glassBorder` | glass/border | #ffffff80 | #ffffff1f | Hairline border on a Liquid Glass surface. |
| `colors.glassTintClear` | glass/tint-clear | #ffffff0f | #ffffff14 | Liquid Glass tint, Clear level. |
| `colors.glassTintRegular` | glass/tint-regular | #ffffff52 | #4d4d5273 | Liquid Glass tint, Regular level. |
| `colors.glassTintTinted` | glass/tint-tinted | #f7f7fadb | #38383ddb | Liquid Glass tint, Tinted level. |
| `colors.glassLift` | glass/lift | #0000000a | #0000003d | Soft shadow under Liquid Glass. |
| `colors.glassRimLight` | glass/rim-light | #ffffffbf | #ffffff47 | Top rim highlight on Liquid Glass. |
| `colors.glassEdgeShade` | glass/edge-shade | #00000014 | #00000080 | iOS 27 darkened edge around Liquid Glass. |
| `colors.annotationBase` | annotation/base | #d6006c | #d6006c | Annotation layer only. |
| `colors.annotationSurface` | annotation/surface | #d6006c14 | #d6006c14 | Annotation layer only. |
| `colors.chartSeries1` | chart/series-1 | #155dfc | #2b7fff | First series. |
| `colors.chartSeries2` | chart/series-2 | #7d52f4 | #693ee0 | Second series. |
| `colors.chartSeries3` | chart/series-3 | #22d3bb | #1daf9c | Third series. |
| `colors.chartSeries4` | chart/series-4 | #fe9a00 | #e17100 | Fourth series. |
| `colors.chartMuted` | chart/muted | #d1d1d6 | #6a72823d | Other, previous period or inactive. |
| `colors.chartSoft` | chart/soft | #dedee0 | #6a72823d | De-emphasized data: inactive bars and the series you compare against. |

## Spacing

| Token | Figma | Value | Use |
| --- | --- | --- | --- |
| `spacing.space0` | dimensions/spacing/0 | 0 | Spacing 0 · No spacing · Tailwind spacing-0 |
| `spacing.space1` | dimensions/spacing/1 | 4 | Spacing 1 · 4px / 0.25rem · Tailwind spacing-1 |
| `spacing.space2` | dimensions/spacing/2 | 8 | Spacing 2 · 8px / 0.5rem · Tailwind spacing-2 |
| `spacing.space3` | dimensions/spacing/3 | 12 | Spacing 3 · 12px / 0.75rem · Tailwind spacing-3 |
| `spacing.space4` | dimensions/spacing/4 | 16 | Spacing 4 · 16px / 1rem · Tailwind spacing-4 |
| `spacing.space5` | dimensions/spacing/5 | 20 | Spacing 5 · 20px / 1.25rem · Tailwind spacing-5 |
| `spacing.space6` | dimensions/spacing/6 | 24 | Spacing 6 · 24px / 1.5rem · Tailwind spacing-6 |
| `spacing.space7` | dimensions/spacing/7 | 28 | Spacing 7 · 28px / 1.75rem · Tailwind spacing-7 |
| `spacing.space8` | dimensions/spacing/8 | 32 | Spacing 8 · 32px / 2rem · Tailwind spacing-8 |
| `spacing.space9` | dimensions/spacing/9 | 36 | Spacing 9 · 36px / 2.25rem · Tailwind spacing-9 |
| `spacing.space10` | dimensions/spacing/10 | 40 | Spacing 10 · 40px / 2.5rem · Tailwind spacing-10 |
| `spacing.space11` | dimensions/spacing/11 | 44 | Spacing 11 · 44px / 2.75rem · Tailwind spacing-11 |
| `spacing.space12` | dimensions/spacing/12 | 48 | Spacing 12 · 48px / 3rem · Tailwind spacing-12 |
| `spacing.space14` | dimensions/spacing/14 | 56 | Spacing 14 · 56px / 3.5rem · Tailwind spacing-14 |
| `spacing.space16` | dimensions/spacing/16 | 64 | Spacing 16 · 64px / 4rem · Tailwind spacing-16 |
| `spacing.space20` | dimensions/spacing/20 | 80 | Spacing 20 · 80px / 5rem · Tailwind spacing-20 |
| `spacing.space24` | dimensions/spacing/24 | 96 | Spacing 24 · 96px / 6rem · Tailwind spacing-24 |
| `spacing.space30` | dimensions/spacing/30 | 120 | 120pt. |
| `spacing.space32` | dimensions/spacing/32 | 128 | Spacing 32 · 128px / 8rem · Tailwind spacing-32 |
| `spacing.space40` | dimensions/spacing/40 | 160 | Spacing 40 · 160px / 10rem · Tailwind spacing-40 |
| `spacing.space0_5` | dimensions/spacing/0-5 | 2 | dimensions.spacing.0-5 · Spacing 0.5 · 2px / 0.125rem · Tailwind spacing-0.5 |
| `spacing.space1_5` | dimensions/spacing/1-5 | 6 | dimensions.spacing.1-5 · Spacing 1.5 · 6px / 0.375rem · Tailwind spacing-1.5 |
| `spacing.space2_5` | dimensions/spacing/2-5 | 10 | dimensions.spacing.2-5 · Spacing 2.5 · 10px / 0.625rem · Tailwind spacing-2.5 |
| `spacing.spacePx` | dimensions/spacing/px | 1 | Spacing px · 1px border · Tailwind spacing-px |

## Radius

| Token | Figma | Value | Use |
| --- | --- | --- | --- |
| `shapes.none` | dimensions/radius/none | 0 | Radius none · 0px · Square corners. |
| `shapes.sm` | dimensions/radius/sm | 2 | Radius small · 2px · The finest chart marks: candlestick bodies and the bullet target. |
| `shapes.base` | dimensions/radius/base | 4 | Radius base · 4px · Small chart marks and skeleton rows: grouped and waterfall bars, heatmap cells and the ... |
| `shapes.md` | dimensions/radius/md | 8 | Radius medium · 8px · Small surfaces inside a component: the Checkbox box, chart bars, columns, funnel step... |
| `shapes.lg` | dimensions/radius/lg | 12 | Radius large · 12px · Icon tiles, dropdown options, drawer rows, Time Picker items, the Skeleton block and ... |
| `shapes.xl` | dimensions/radius/xl | 16 | Radius xl · 16px · The inner radius of a 24 card at 8 padding, so card images, plus File Upload, Digit Inpu... |
| `shapes.xl2` | dimensions/radius/2xl | 24 | Radius 2xl · 24px · Cards, alerts, toasts, accordions, lists and menu rows. |
| `shapes.xl3` | dimensions/radius/3xl | 32 | Radius 3xl · 32px · Context menus, the Date Picker and the AI Prompt Composer. |
| `shapes.full` | dimensions/radius/full | 9999 | Radius full · 9999 pill sentinel · Pills, avatars and circles. |
| `shapes.xl4` | dimensions/radius/4xl | 40 | Radius 4xl · 40px · Dialogs, modals, sheets and the Time and Color Picker cards. |
| `shapes.xl5` | dimensions/radius/5xl | 48 | Radius 5xl · 48px · The Action Sheet, and any container that holds 24 radius cards at 24 padding. |

## Border widths

| Token | Figma | Value | Use |
| --- | --- | --- | --- |
| `border.w1` | dimensions/border/1 | 1 | Border 1px · The hairline. |
| `border.w2` | dimensions/border/2 | 2 | Border 2px · Focus ring and selected outline. |
| `border.w4` | dimensions/border/4 | 4 | Border 4px · Decorative rules only, never an interactive boundary. |
| `border.w0_75` | dimensions/border/0-75 | 0.75 | dimensions.border.0-75 · Border 0.75px · hairline. |

## Icon sizes and stroke

| Token | Figma | Value | Use |
| --- | --- | --- | --- |
| `icon.strokeRegular` | dimensions/icon/stroke | 2 | Icon stroke weight, 2. |
| `icon.sizeSm` | dimensions/icon/size/sm | 16 | 16px. |
| `icon.sizeMd` | dimensions/icon/size/md | 20 | 20px. |
| `icon.sizeBase` | dimensions/icon/size/base | 24 | 24px. |
| `icon.sizeLg` | dimensions/icon/size/lg | 32 | 32px. |
| `icon.sizeDisplay` | dimensions/icon/size/display | 96 | 96px. |

## Type scale

| Token | Figma | Value | Use |
| --- | --- | --- | --- |
| `fontFamily.body` | typography/fontFamily/Body | Inter | Body family for the xl, lg, base, sm and xs text styles: Inter. |
| `fontFamily.heading` | typography/fontFamily/Heading | Inter Display | Headline family for the 2xl to 6xl text styles: Inter Display, the display cut of Inter. |
| `fontFamily.system` | typography/fontFamily/System | Inter | Platform face for operating system drawn surfaces. |
| `fontFamily.brand` |  | Inter |  |
| `type.fontSize.xs` | typography/fontSize/xs | 12 | Font size xs · 12px / 0.75rem · Tailwind text-xs |
| `type.fontSize.sm` | typography/fontSize/sm | 14 | Font size sm · 14px / 0.875rem · Tailwind text-sm |
| `type.fontSize.base` | typography/fontSize/base | 16 | Font size base · 16px / 1rem · body default · Tailwind text-base |
| `type.fontSize.lg` | typography/fontSize/lg | 18 | Font size lg · 18px / 1.125rem · Tailwind text-lg |
| `type.fontSize.xl` | typography/fontSize/xl | 20 | Font size xl · 20px / 1.25rem · Tailwind text-xl |
| `type.fontSize.xl2` | typography/fontSize/2xl | 24 | Font size 2xl · 24px / 1.5rem · Tailwind text-2xl |
| `type.fontSize.xl3` | typography/fontSize/3xl | 30 | Font size 3xl · 30px / 1.875rem · Tailwind text-3xl |
| `type.fontSize.xl4` | typography/fontSize/4xl | 36 | Font size 4xl · 36px / 2.25rem · Tailwind text-4xl |
| `type.fontSize.xl5` | typography/fontSize/5xl | 48 | Font size 5xl · 48px / 3rem · Tailwind text-5xl |
| `type.fontSize.xl6` | typography/fontSize/6xl | 60 | Font size 6xl · 60px / 3.75rem · Tailwind text-6xl |
| `type.lineHeight.xs` | typography/lineHeight/xs | 16 | 16px · Paired with fontSize/xs (12px) in the xs text styles |
| `type.lineHeight.sm` | typography/lineHeight/sm | 20 | 20px · Paired with fontSize/sm (14px) in the sm text styles |
| `type.lineHeight.base` | typography/lineHeight/base | 24 | 24px · Paired with fontSize/base (16px) in the base text styles |
| `type.lineHeight.lg` | typography/lineHeight/lg | 28 | 28px · Paired with fontSize/lg (18px) in the lg text styles |
| `type.lineHeight.xl` | typography/lineHeight/xl | 28 | 28px · Paired with fontSize/xl (20px) in the xl text styles |
| `type.lineHeight.xl2` | typography/lineHeight/2xl | 32 | 32px · Paired with fontSize/2xl (24px) in the 2xl text styles |
| `type.lineHeight.xl3` | typography/lineHeight/3xl | 36 | 36px · Paired with fontSize/3xl (30px) in the 3xl text styles |
| `type.lineHeight.xl4` | typography/lineHeight/4xl | 40 | 40px · Paired with fontSize/4xl (36px) in the 4xl text styles |
| `type.lineHeight.xl5` | typography/lineHeight/5xl | 52 | 52px · Paired with fontSize/5xl (48px) in the 5xl text styles |
| `type.lineHeight.xl6` | typography/lineHeight/6xl | 64 | 64px · Paired with fontSize/6xl (60px) in the 6xl text styles |
| `type.fontWeight.default` | typography/fontWeight/default | 400 | Font weight regular · Normal weight · Tailwind font-normal |
| `type.fontWeight.emphasized` | typography/fontWeight/emphasized | 600 | Font weight semibold · Semi bold weight · Tailwind font-semibold |
| `type.fontWeight.heading` | typography/fontWeight/heading | 500 | Emphasized weight for 3xl to 6xl headlines. |
| `type.letterSpacing.xl6` | typography/letterSpacing/6xl | -1.2 | -2% of 60. |
| `type.letterSpacing.normal` | typography/letterSpacing/normal | 0 | Letter spacing normal · 0% · default · Tailwind tracking-normal |
| `type.letterSpacing.wide` | typography/letterSpacing/wide | 0.1 | Letter spacing wide · +0.1px, used by the sm and xs text styles |
| `type.letterSpacing.xl5` | typography/letterSpacing/5xl | -0.96 | -2% of 48. |
| `type.letterSpacing.xl4` | typography/letterSpacing/4xl | -0.54 | -1.5% of 36. |
| `type.letterSpacing.xl3` | typography/letterSpacing/3xl | -0.45 | -1.5% of 30. |
| `type.letterSpacing.xl2` | typography/letterSpacing/2xl | -0.24 | -1% of 24. |
| `type.letterSpacing.tight` |  | -1.2 |  |

## Motion

| Token | Figma | Value | Use |
| --- | --- | --- | --- |
| `motion.durationInstant` | motion/duration/instant | 0 | 0ms · SwiftUI: duration: 0.00 · Compose: tween(0) |
| `motion.durationFast` | motion/duration/fast | 120 | 120ms · SwiftUI: duration: 0.12 · Compose: tween(120) |
| `motion.durationBase` | motion/duration/base | 200 | 200ms · SwiftUI: duration: 0.20 · Compose: tween(200) |
| `motion.durationSlow` | motion/duration/slow | 320 | 320ms · SwiftUI: duration: 0.32 · Compose: tween(320) |
| `motion.durationSlower` | motion/duration/slower | 480 | 480ms · SwiftUI: duration: 0.48 · Compose: tween(480) |
| `motion.easingStandard` | motion/easing/standard | [0.2, 0, 0, 1] | General purpose. |
| `motion.easingDecelerate` | motion/easing/decelerate | [0, 0, 0, 1] | Elements entering the screen. |
| `motion.easingAccelerate` | motion/easing/accelerate | [0.3, 0, 1, 1] | Elements leaving the screen. |
| `motion.easingEmphasized` | motion/easing/emphasized | [0.05, 0.7, 0.1, 1] | Hero transitions. |
| `motion.easingLinear` | motion/easing/linear | [0, 0, 1, 1] | Loops and progress. |
| `motion.springSubtle` | motion/spring/subtle | {"response":0.3,"damping":0.9,"mass":1} | Micro interactions. |
| `motion.springDefault` | motion/spring/default | {"response":0.4,"damping":0.8,"mass":1} | Standard presentation. |
| `motion.springBouncy` | motion/spring/bouncy | {"response":0.5,"damping":0.65,"mass":1} | Hero moments. |
| `motion.durationSheetEnter` | motion/sheet/enter/duration | 200 | Bottom sheet presenting · Paired with motion/sheet/enter/easing and motion/sheet/enter/spring · SwiftUI: wi... |
| `motion.easingSheetEnter` | motion/sheet/enter/easing | [0, 0, 0, 1] | Bottom sheet presenting · Paired with motion/sheet/enter/duration · SwiftUI: withAnimation(.spring(response... |
| `motion.springSheetEnter` | motion/sheet/enter/spring | {"response":0.4,"damping":0.8,"mass":1} | Bottom sheet presenting · Preferred on iOS and Android. |
| `motion.durationSheetExit` | motion/sheet/exit/duration | 120 | Bottom sheet dismissing · Paired with motion/sheet/exit/easing · SwiftUI: withAnimation(.easeIn(duration:0.... |
| `motion.easingSheetExit` | motion/sheet/exit/easing | [0.3, 0, 1, 1] | Bottom sheet dismissing · Paired with motion/sheet/exit/duration · SwiftUI: withAnimation(.easeIn(duration:... |
| `motion.durationDialogEnter` | motion/dialog/enter/duration | 200 | Centered dialog appearing · Paired with motion/dialog/enter/easing and motion/dialog/enter/spring · SwiftUI... |
| `motion.easingDialogEnter` | motion/dialog/enter/easing | [0.05, 0.7, 0.1, 1] | Centered dialog appearing · Paired with motion/dialog/enter/duration · SwiftUI: withAnimation(.spring(respo... |
| `motion.springDialogEnter` | motion/dialog/enter/spring | {"response":0.4,"damping":0.8,"mass":1} | Centered dialog appearing · Preferred on iOS and Android. |
| `motion.durationToastEnter` | motion/toast/enter/duration | 120 | Toast or snackbar arriving · Paired with motion/toast/enter/easing and motion/toast/enter/spring · SwiftUI:... |
| `motion.easingToastEnter` | motion/toast/enter/easing | [0, 0, 0, 1] | Toast or snackbar arriving · Paired with motion/toast/enter/duration · SwiftUI: withAnimation(.spring(respo... |
| `motion.springToastEnter` | motion/toast/enter/spring | {"response":0.3,"damping":0.9,"mass":1} | Toast or snackbar arriving · Preferred on iOS and Android. |
| `motion.durationToggleState` | motion/toggle/state/duration | 120 | Switch, checkbox and radio state change · Paired with motion/toggle/state/easing and motion/toggle/state/sp... |
| `motion.easingToggleState` | motion/toggle/state/easing | [0.2, 0, 0, 1] | Switch, checkbox and radio state change · Paired with motion/toggle/state/duration · SwiftUI: withAnimation... |
| `motion.springToggleState` | motion/toggle/state/spring | {"response":0.3,"damping":0.9,"mass":1} | Switch, checkbox and radio state change · Preferred on iOS and Android. |
| `motion.durationPagePush` | motion/page/push/duration | 200 | Navigation push and pop · Paired with motion/page/push/easing · SwiftUI: navigationTransition(.automatic) ·... |
| `motion.easingPagePush` | motion/page/push/easing | [0.05, 0.7, 0.1, 1] | Navigation push and pop · Paired with motion/page/push/duration · SwiftUI: navigationTransition(.automatic)... |
| `motion.durationSkeletonPulse` | motion/skeleton/pulse/duration | 480 | Skeleton shimmer loop · Paired with motion/skeleton/pulse/easing · SwiftUI: withAnimation(.linear(duration:... |
| `motion.easingSkeletonPulse` | motion/skeleton/pulse/easing | [0, 0, 1, 1] | Skeleton shimmer loop · Paired with motion/skeleton/pulse/duration · SwiftUI: withAnimation(.linear(duratio... |

## Platform (iOS vs Material)

| Token | Figma | iOS | Material |
| --- | --- | --- | --- |
| `platform.iosLabel` | platform/ios/label | #000000 | #000000 |
| `platform.iosSecondaryLabel` | platform/ios/secondary-label | #3c3c4399 | #3c3c4399 |
| `platform.iosTertiaryLabel` | platform/ios/tertiary-label | #3c3c434d | #3c3c434d |
| `platform.iosQuaternaryLabel` | platform/ios/quaternary-label | #3c3c432e | #3c3c432e |
| `platform.iosSystemBackground` | platform/ios/system-background | #ffffff | #ffffff |
| `platform.iosSecondarySystemBackground` | platform/ios/secondary-system-background | #f2f2f7 | #f2f2f7 |
| `platform.iosTertiarySystemBackground` | platform/ios/tertiary-system-background | #ffffff | #ffffff |
| `platform.iosSeparator` | platform/ios/separator | #3c3c432e | #3c3c432e |
| `platform.iosOpaqueSeparator` | platform/ios/opaque-separator | #c6c6c8 | #c6c6c8 |
| `platform.iosSystemFill` | platform/ios/system-fill | #78788029 | #78788029 |
| `platform.iosSystemRed` | platform/ios/system-red | #ff3b30 | #ff3b30 |
| `platform.iosSystemGreen` | platform/ios/system-green | #34c759 | #34c759 |
| `platform.iosSystemGray` | platform/ios/system-gray | #8e8e93 | #8e8e93 |
| `platform.iosSystemBlue` | platform/ios/system-blue | #007aff | #007aff |
| `platform.iosSystemBluePressed` | platform/ios/system-blue-pressed | #0051d5 | #0051d5 |
| `platform.iosGlassThick` | platform/ios/glass-thick | #ffffffbf | #ffffffbf |
| `platform.iosGlassControl` | platform/ios/glass-control | #d0d0d066 | #d0d0d066 |
| `platform.iosKeyboardBackground` | platform/ios/keyboard-background | #dfe2e6eb | #dfe2e6eb |
| `platform.iosToggleOff` | platform/ios/toggle-off | #3c3c434d | #3c3c434d |
| `platform.iosSystemGroupedBackground` | platform/ios/system-grouped-background | #f2f2f7 | #f2f2f7 |
| `platform.iosSecondarySystemGroupedBackground` | platform/ios/secondary-system-grouped-background | #ffffff | #ffffff |
| `platform.iosTertiarySystemFill` | platform/ios/tertiary-system-fill | #7676801f | #7676801f |
| `platform.iosSegmentSelected` | platform/ios/segment-selected | #ffffff | #ffffff |
| `platform.iosGlassClear` | platform/ios/glass-clear | #0000000a | #0000000a |
| `platform.iosKeyboardKey` | platform/ios/keyboard/key | #ffffff | #ffffff |
| `platform.iosKeyboardKeySpecial` | platform/ios/keyboard/key-special | #adb3bc | #adb3bc |
| `platform.iosKeyboardField` | platform/ios/keyboard/field | #ffffffb8 | #ffffffb8 |
| `platform.iosKeyboardBlur` | platform/ios/keyboard/blur | #0000000a | #0000000a |
| `platform.iosKeyboardGlassTint` | platform/ios/keyboard/glass-tint | #00000000 | #00000000 |
| `platform.iosGlassFill` | platform/ios/glass-fill | #0000001a | #0000001a |
| `platform.iosGlassFillStrong` | platform/ios/glass-fill-strong | #0000003d | #0000003d |
| `platform.iosGlassSeparator` | platform/ios/glass-separator | #0000001a | #0000001a |
| `platform.iosSystemRedFill` | platform/ios/system-red-fill | #ff3b3026 | #ff3b3026 |
| `platform.iosSystemRedFillStrong` | platform/ios/system-red-fill-strong | #ff3b3040 | #ff3b3040 |
| `platform.iosScrim` | platform/ios/scrim | #00000066 | #00000066 |
| `platform.iosSystemOrange` | platform/ios/system-orange | #ff9500 | #ff9500 |
| `platform.iosSystemIndigo` | platform/ios/system-indigo | #5856d6 | #5856d6 |
| `platform.iosSystemPink` | platform/ios/system-pink | #ff2d55 | #ff2d55 |
| `platform.m3Primary` | platform/m3/primary | #6750a4 | #6750a4 |
| `platform.m3OnPrimary` | platform/m3/on-primary | #ffffff | #ffffff |
| `platform.m3PrimaryContainer` | platform/m3/primary-container | #eaddff | #eaddff |
| `platform.m3OnPrimaryContainer` | platform/m3/on-primary-container | #21005d | #21005d |
| `platform.m3Secondary` | platform/m3/secondary | #625b71 | #625b71 |
| `platform.m3OnSecondary` | platform/m3/on-secondary | #ffffff | #ffffff |
| `platform.m3SecondaryContainer` | platform/m3/secondary-container | #e8def8 | #e8def8 |
| `platform.m3OnSecondaryContainer` | platform/m3/on-secondary-container | #1d192b | #1d192b |
| `platform.m3Tertiary` | platform/m3/tertiary | #7d5260 | #7d5260 |
| `platform.m3OnTertiary` | platform/m3/on-tertiary | #ffffff | #ffffff |
| `platform.m3TertiaryContainer` | platform/m3/tertiary-container | #ffd8e4 | #ffd8e4 |
| `platform.m3OnTertiaryContainer` | platform/m3/on-tertiary-container | #31111d | #31111d |
| `platform.m3Error` | platform/m3/error | #b3261e | #b3261e |
| `platform.m3OnError` | platform/m3/on-error | #ffffff | #ffffff |
| `platform.m3ErrorContainer` | platform/m3/error-container | #f9dedc | #f9dedc |
| `platform.m3OnErrorContainer` | platform/m3/on-error-container | #410e0b | #410e0b |
| `platform.m3Surface` | platform/m3/surface | #fef7ff | #fef7ff |
| `platform.m3OnSurface` | platform/m3/on-surface | #1d1b20 | #1d1b20 |
| `platform.m3SurfaceVariant` | platform/m3/surface-variant | #e7e0ec | #e7e0ec |
| `platform.m3OnSurfaceVariant` | platform/m3/on-surface-variant | #49454f | #49454f |
| `platform.m3SurfaceContainerLowest` | platform/m3/surface-container-lowest | #ffffff | #ffffff |
| `platform.m3SurfaceContainerLow` | platform/m3/surface-container-low | #f7f2fa | #f7f2fa |
| `platform.m3SurfaceContainer` | platform/m3/surface-container | #f3edf7 | #f3edf7 |
| `platform.m3SurfaceContainerHigh` | platform/m3/surface-container-high | #ece6f0 | #ece6f0 |
| `platform.m3SurfaceContainerHighest` | platform/m3/surface-container-highest | #e6e0e9 | #e6e0e9 |
| `platform.m3Outline` | platform/m3/outline | #79747e | #79747e |
| `platform.m3OutlineVariant` | platform/m3/outline-variant | #cac4d0 | #cac4d0 |
| `platform.m3InverseSurface` | platform/m3/inverse-surface | #322f35 | #322f35 |
| `platform.m3InverseOnSurface` | platform/m3/inverse-on-surface | #f5eff7 | #f5eff7 |
| `platform.m3InversePrimary` | platform/m3/inverse-primary | #d0bcff | #d0bcff |
| `platform.m3Scrim` | platform/m3/scrim | #000000 | #000000 |
| `platform.m3Shadow` | platform/m3/shadow | #000000 | #000000 |
| `platform.m3PrimaryStateLayer` | platform/m3/primary-state-layer | #6750a41a | #6750a41a |
| `platform.minTouchTarget` | platform/min-touch-target | 44 | 48 |
| `platform.barTopHeight` | platform/bar/top-height | 44 | 64 |
| `platform.barBottomHeight` | platform/bar/bottom-height | 49 | 64 |
| `platform.listRowMinHeight` | platform/list-row/min-height | 44 | 56 |
| `platform.controlCorner` | platform/control/corner | 8 | 9999 |
| `platform.cardCorner` | platform/card/corner | 12 | 12 |
| `platform.sheetCorner` | platform/sheet/corner | 12 | 28 |
| `platform.dialogCorner` | platform/dialog/corner | 12 | 28 |
| `platform.switchTrackWidth` | platform/switch/track-width | 64 | 52 |
| `platform.switchTrackHeight` | platform/switch/track-height | 28 | 32 |
| `platform.screenPadding` | platform/screen-padding | 16 | 16 |
| `platform.fontBrand` | platform/font/brand | Inter | Inter |
| `platform.fontSystem` | platform/font/system | Inter | Inter |
| `platform.duoSidebarWidth` | platform/duo/sidebar-width | 0 | 0 |
| `platform.duoDeviceCorner` | platform/duo/device-corner | 48 | 48 |
| `platform.duoPaneCorner` | platform/duo/pane-corner | 26 | 26 |
| `grid.safeAreaBottom` | grid/safe-area/bottom | 34 | 24 |
| `grid.safeAreaTop` | grid/safe-area/top | 59 | 52 |
| `grid.safeAreaTrailing` | grid/safe-area/trailing | 0 | 0 |
| `grid.columns` | grid/columns | 4 | 4 |

## Other scheme tokens (platform palettes, glass, chart)

| Token | Figma | Light | Dark | Use |
| --- | --- | --- | --- | --- |
| `mode.name` | mode/name | Light | Dark | Resolves to the active color mode name. |
| `platform.iosLabel` | platform/ios/label | #000000 | #ffffff | iOS systemLabel. |
| `platform.iosSecondaryLabel` | platform/ios/secondary-label | #3c3c4399 | #ebebf599 | iOS secondaryLabel. |
| `platform.iosTertiaryLabel` | platform/ios/tertiary-label | #3c3c434d | #ebebf54d | iOS tertiaryLabel. |
| `platform.iosQuaternaryLabel` | platform/ios/quaternary-label | #3c3c432e | #ebebf529 | iOS quaternaryLabel. |
| `platform.iosSystemBackground` | platform/ios/system-background | #ffffff | #000000 | iOS systemBackground. |
| `platform.iosSecondarySystemBackground` | platform/ios/secondary-system-background | #f2f2f7 | #1c1c1e | iOS secondarySystemBackground. |
| `platform.iosTertiarySystemBackground` | platform/ios/tertiary-system-background | #ffffff | #2c2c2e | iOS tertiarySystemBackground. |
| `platform.iosSeparator` | platform/ios/separator | #3c3c432e | #545458a6 | iOS separator. |
| `platform.iosOpaqueSeparator` | platform/ios/opaque-separator | #c6c6c8 | #38383a | iOS opaqueSeparator. |
| `platform.iosSystemFill` | platform/ios/system-fill | #78788029 | #7878805c | iOS systemFill. |
| `platform.iosSystemRed` | platform/ios/system-red | #ff3b30 | #ff453a | iOS systemRed. |
| `platform.iosSystemGreen` | platform/ios/system-green | #34c759 | #30d158 | iOS systemGreen. |
| `platform.iosSystemGray` | platform/ios/system-gray | #8e8e93 | #8e8e93 | iOS systemGray. |
| `platform.iosSystemBlue` | platform/ios/system-blue | #007aff | #0a84ff | iOS systemBlue, the default tint. |
| `platform.iosSystemBluePressed` | platform/ios/system-blue-pressed | #0051d5 | #409cff | Pressed step of the iOS default tint. |
| `platform.iosGlassThick` | platform/ios/glass-thick | #ffffffbf | #1a1a1aeb | iOS Regular Liquid Glass surface tint, flattened to one normal-blend fill: white at 75% in Light, #1A1A1A a... |
| `platform.iosGlassControl` | platform/ios/glass-control | #d0d0d066 | #ffffff1f | iOS Liquid Glass control tint for buttons, bars and segmented controls, flattened to one normal-blend fill:... |
| `platform.iosKeyboardBackground` | platform/ios/keyboard-background | #dfe2e6eb | #2b2b2eeb | iOS keyboard background material, flattened to one fill: #DFE2E6 at 92% in Light, #2B2B2E at 92% in Dark. |
| `platform.iosToggleOff` | platform/ios/toggle-off | #3c3c434d | #ebebf54d | iOS 27 switch track, off. |
| `platform.iosSystemGroupedBackground` | platform/ios/system-grouped-background | #f2f2f7 | #000000 | UIKit systemGroupedBackground |
| `platform.iosSecondarySystemGroupedBackground` | platform/ios/secondary-system-grouped-background | #ffffff | #1c1c1e | UIKit secondarySystemGroupedBackground |
| `platform.iosTertiarySystemFill` | platform/ios/tertiary-system-fill | #7676801f | #7676803d | UIKit tertiarySystemFill. |
| `platform.iosSegmentSelected` | platform/ios/segment-selected | #ffffff | #636366 | Selected segment of a segmented control. |
| `platform.iosGlassClear` | platform/ios/glass-clear | #0000000a | #ffffff0f | Liquid Glass clear tint for media backgrounds. |
| `platform.iosKeyboardKey` | platform/ios/keyboard/key | #ffffff | #48484a | Keyboard key face. |
| `platform.iosKeyboardKeySpecial` | platform/ios/keyboard/key-special | #adb3bc | #2f2f31 | Keyboard special key face: shift, delete, 123, ABC. |
| `platform.iosKeyboardField` | platform/ios/keyboard/field | #ffffffb8 | #0e0e0f99 | Keyboard accessory field background. |
| `platform.iosKeyboardBlur` | platform/ios/keyboard/blur | #0000000a | #ffffff0d | Keyboard accessory panel blur tint. |
| `platform.iosKeyboardGlassTint` | platform/ios/keyboard/glass-tint | #00000000 | #00000033 | Keyboard accessory panel glass tint. |
| `platform.iosGlassFill` | platform/ios/glass-fill | #0000001a | #ffffff29 | iOS glass fill baseline for a control sitting on a Liquid Glass surface. |
| `platform.iosGlassFillStrong` | platform/ios/glass-fill-strong | #0000003d | #ffffff3d | iOS heavier glass fill baseline, for grabbers and pressed chrome on a Liquid Glass surface. |
| `platform.iosGlassSeparator` | platform/ios/glass-separator | #0000001a | #ffffff1a | iOS hairline separator baseline between rows on a Liquid Glass surface. |
| `platform.iosSystemRedFill` | platform/ios/system-red-fill | #ff3b3026 | #ff453a2e | iOS destructive tint at fill strength, for the background of a destructive row or badge. |
| `platform.iosSystemRedFillStrong` | platform/ios/system-red-fill-strong | #ff3b3040 | #ff453a4d | iOS destructive tint at border strength, one step above the fill. |
| `platform.iosScrim` | platform/ios/scrim | #00000066 | #0000007a | iOS dimming layer behind a presented sheet or alert. |
| `platform.iosSystemOrange` | platform/ios/system-orange | #ff9500 | #ff9f0a | iOS systemOrange. |
| `platform.iosSystemIndigo` | platform/ios/system-indigo | #5856d6 | #5e5ce6 | iOS systemIndigo. |
| `platform.iosSystemPink` | platform/ios/system-pink | #ff2d55 | #ff375f | iOS systemPink. |
| `platform.m3Primary` | platform/m3/primary | #6750a4 | #d0bcff | Material 3 baseline md.sys.color.primary. |
| `platform.m3OnPrimary` | platform/m3/on-primary | #ffffff | #381e72 | Material 3 baseline md.sys.color.on-primary. |
| `platform.m3PrimaryContainer` | platform/m3/primary-container | #eaddff | #4f378b | Material 3 baseline md.sys.color.primary-container. |
| `platform.m3OnPrimaryContainer` | platform/m3/on-primary-container | #21005d | #eaddff | Material 3 baseline md.sys.color.on-primary-container. |
| `platform.m3Secondary` | platform/m3/secondary | #625b71 | #ccc2dc | Material 3 baseline md.sys.color.secondary. |
| `platform.m3OnSecondary` | platform/m3/on-secondary | #ffffff | #332d41 | Material 3 baseline md.sys.color.on-secondary. |
| `platform.m3SecondaryContainer` | platform/m3/secondary-container | #e8def8 | #4a4458 | Material 3 baseline md.sys.color.secondary-container. |
| `platform.m3OnSecondaryContainer` | platform/m3/on-secondary-container | #1d192b | #e8def8 | Material 3 baseline md.sys.color.on-secondary-container. |
| `platform.m3Tertiary` | platform/m3/tertiary | #7d5260 | #efb8c8 | Material 3 baseline md.sys.color.tertiary. |
| `platform.m3OnTertiary` | platform/m3/on-tertiary | #ffffff | #492532 | Material 3 baseline md.sys.color.on-tertiary. |
| `platform.m3TertiaryContainer` | platform/m3/tertiary-container | #ffd8e4 | #633b48 | Material 3 baseline md.sys.color.tertiary-container. |
| `platform.m3OnTertiaryContainer` | platform/m3/on-tertiary-container | #31111d | #ffd8e4 | Material 3 baseline md.sys.color.on-tertiary-container. |
| `platform.m3Error` | platform/m3/error | #b3261e | #f2b8b5 | Material 3 baseline md.sys.color.error. |
| `platform.m3OnError` | platform/m3/on-error | #ffffff | #601410 | Material 3 baseline md.sys.color.on-error. |
| `platform.m3ErrorContainer` | platform/m3/error-container | #f9dedc | #8c1d18 | Material 3 baseline md.sys.color.error-container. |
| `platform.m3OnErrorContainer` | platform/m3/on-error-container | #410e0b | #f9dedc | Material 3 baseline md.sys.color.on-error-container. |
| `platform.m3Surface` | platform/m3/surface | #fef7ff | #141218 | Material 3 baseline md.sys.color.surface. |
| `platform.m3OnSurface` | platform/m3/on-surface | #1d1b20 | #e6e0e9 | Material 3 baseline md.sys.color.on-surface. |
| `platform.m3SurfaceVariant` | platform/m3/surface-variant | #e7e0ec | #49454f | Material 3 baseline md.sys.color.surface-variant. |
| `platform.m3OnSurfaceVariant` | platform/m3/on-surface-variant | #49454f | #cac4d0 | Material 3 baseline md.sys.color.on-surface-variant. |
| `platform.m3SurfaceContainerLowest` | platform/m3/surface-container-lowest | #ffffff | #0f0d13 | Material 3 baseline md.sys.color.surface-container-lowest. |
| `platform.m3SurfaceContainerLow` | platform/m3/surface-container-low | #f7f2fa | #1d1b20 | Material 3 baseline md.sys.color.surface-container-low. |
| `platform.m3SurfaceContainer` | platform/m3/surface-container | #f3edf7 | #211f26 | Material 3 baseline md.sys.color.surface-container. |
| `platform.m3SurfaceContainerHigh` | platform/m3/surface-container-high | #ece6f0 | #2b2930 | Material 3 baseline md.sys.color.surface-container-high. |
| `platform.m3SurfaceContainerHighest` | platform/m3/surface-container-highest | #e6e0e9 | #36343b | Material 3 baseline md.sys.color.surface-container-highest. |
| `platform.m3Outline` | platform/m3/outline | #79747e | #938f99 | Material 3 baseline md.sys.color.outline. |
| `platform.m3OutlineVariant` | platform/m3/outline-variant | #cac4d0 | #49454f | Material 3 baseline md.sys.color.outline-variant. |
| `platform.m3InverseSurface` | platform/m3/inverse-surface | #322f35 | #e6e0e9 | Material 3 baseline md.sys.color.inverse-surface. |
| `platform.m3InverseOnSurface` | platform/m3/inverse-on-surface | #f5eff7 | #322f35 | Material 3 baseline md.sys.color.inverse-on-surface. |
| `platform.m3InversePrimary` | platform/m3/inverse-primary | #d0bcff | #6750a4 | Material 3 baseline md.sys.color.inverse-primary. |
| `platform.m3Scrim` | platform/m3/scrim | #000000 | #000000 | Material 3 baseline md.sys.color.scrim. |
| `platform.m3Shadow` | platform/m3/shadow | #000000 | #000000 | Material 3 baseline md.sys.color.shadow. |
| `platform.m3PrimaryStateLayer` | platform/m3/primary-state-layer | #6750a41a | #d0bcff1a | Material 3 baseline primary at 10 percent, the pressed and hover state layer on primary content. |

## Primitive colors

Use these only when no semantic token fits: `colors.gray0` #ffffff, `colors.gray50` #f4f5f5, `colors.gray100` #e9e9ea, `colors.gray150` #dedee0, `colors.gray200` #d1d1d6, `colors.gray300` #c7c7cc, `colors.gray400` #aeaeb2, `colors.gray500` #8e8e93, `colors.gray600` #636366, `colors.gray700` #48484a, `colors.gray800` #2f2f31, `colors.gray900` #242427, `colors.gray950` #0e0e0f, `colors.blue50` #eff6ff, `colors.blue100` #dbeafe, `colors.blue200` #bedbff, `colors.blue300` #82bfff, `colors.blue400` #2b7fff, `colors.blue500` #155dfc, `colors.blue600` #1447e6, `colors.blue700` #193cb8, `colors.blue800` #1c398e, `colors.blue900` #0d2673, `colors.blue950` #132150, `colors.red50` #fef2f2, `colors.red100` #ffe2e2, `colors.red200` #ffc9c9, `colors.red300` #ffa2a2, `colors.red400` #ff6467, `colors.red500` #fb2c36, `colors.red600` #e7000b, `colors.red700` #c10007, `colors.red800` #9f0712, `colors.red900` #82181a, `colors.red950` #460809, `colors.orange50` #fff7ed, `colors.orange100` #ffedd4, `colors.orange200` #ffd6a7, `colors.orange300` #ffb86a, `colors.orange400` #ff8904, `colors.orange500` #ff6900, `colors.orange600` #f54900, `colors.orange700` #ca3500, `colors.orange800` #9f2d00, `colors.orange900` #7e2a0c, `colors.orange950` #441306, `colors.yellow50` #fffbeb, `colors.yellow100` #fef3c6, `colors.yellow200` #fee685, `colors.yellow300` #ffd230, `colors.yellow400` #ffb900, `colors.yellow500` #fe9a00, `colors.yellow600` #e17100, `colors.yellow700` #bb4d00, `colors.yellow800` #973c00, `colors.yellow900` #7b3306, `colors.yellow950` #461901, `colors.green50` #f0fdf4, `colors.green100` #dcfce7, `colors.green200` #bbf7d0, `colors.green300` #86efac, `colors.green400` #4ade80, `colors.green500` #22c55e, `colors.green600` #16a34a, `colors.green700` #15803d, `colors.green800` #166534, `colors.green900` #14532d, `colors.green950` #09361b, `colors.purple50` #efebff, `colors.purple100` #dcd5ff, `colors.purple200` #cac0ff, `colors.purple300` #a897ff, `colors.purple400` #8c71f6, `colors.purple500` #7d52f4, `colors.purple600` #693ee0, `colors.purple700` #5b2cc9, `colors.purple800` #4c25a7, `colors.purple900` #3d1d86, `colors.purple950` #351a75, `colors.sky50` #ebf8ff, `colors.sky100` #d5f1ff, `colors.sky200` #c0eaff, `colors.sky300` #97dcff, `colors.sky400` #68cdff, `colors.sky500` #47c2ff, `colors.sky600` #35ade9, `colors.sky700` #2597d0, `colors.sky800` #1f7ead, `colors.sky900` #18658b, `colors.sky950` #124b68, `colors.pink50` #ffebf4, `colors.pink100` #ffd5ea, `colors.pink200` #ffc0df, `colors.pink300` #ff97cb, `colors.pink400` #ff68b3, `colors.pink500` #fb4ba3, `colors.pink600` #e9358f, `colors.pink700` #d0257a, `colors.pink800` #ad1f66, `colors.pink900` #8b1852, `colors.pink950` #68123d, `colors.teal50` #e4fbf8, `colors.teal100` #d0fbf5, `colors.teal200` #c2f5ee, `colors.teal300` #84ebdd, `colors.teal400` #3fdec9, `colors.teal500` #22d3bb, `colors.teal600` #1daf9c, `colors.teal700` #178c7d, `colors.teal800` #1a7569, `colors.teal900` #16645a, `colors.teal950` #0b463e, `colors.alphaWhiteAlpha10` #ffffff1a, `colors.alphaWhiteAlpha16` #ffffff29, `colors.alphaWhiteAlpha24` #ffffff3d, `colors.alphaWhiteAlpha72` #ffffffb8, `colors.alphaWhiteAlpha88` #ffffffe0, `colors.alphaWhiteAlpha92` #ffffffeb, `colors.alphaBlackAlpha10` #0307121a, `colors.alphaBlackAlpha16` #03071229, `colors.alphaBlackAlpha24` #0307123d, `colors.alphaGrayAlpha10` #6a72821a, `colors.alphaGrayAlpha16` #6a728229, `colors.alphaGrayAlpha24` #6a72823d, `colors.alphaBlueAlpha10` #2b7fff1a, `colors.alphaBlueAlpha16` #2b7fff29, `colors.alphaBlueAlpha24` #2b7fff3d, `colors.alphaRedAlpha10` #fb2c361a, `colors.alphaRedAlpha16` #fb2c3629, `colors.alphaRedAlpha24` #fb2c363d, `colors.alphaOrangeAlpha10` #ff69001a, `colors.alphaOrangeAlpha16` #ff690029, `colors.alphaOrangeAlpha24` #ff69003d, `colors.alphaYellowAlpha10` #fe9a001a, `colors.alphaYellowAlpha16` #fe9a0029, `colors.alphaYellowAlpha24` #fe9a003d, `colors.alphaGreenAlpha10` #22c55e1a, `colors.alphaGreenAlpha16` #22c55e29, `colors.alphaGreenAlpha24` #22c55e3d, `colors.alphaPurpleAlpha10` #7d52f41a, `colors.alphaPurpleAlpha16` #7d52f429, `colors.alphaPurpleAlpha24` #7d52f43d, `colors.alphaSkyAlpha10` #47c2ff1a, `colors.alphaSkyAlpha16` #47c2ff29, `colors.alphaSkyAlpha24` #47c2ff3d, `colors.alphaPinkAlpha10` #fb4ba31a, `colors.alphaPinkAlpha16` #fb4ba329, `colors.alphaPinkAlpha24` #fb4ba33d, `colors.alphaTealAlpha10` #22d3bb1a, `colors.alphaTealAlpha16` #22d3bb29, `colors.alphaTealAlpha24` #22d3bb3d, `colors.alphaGray900Alpha72` #242426b8, `colors.alphaGray900Alpha55` #2424268c, `colors.alphaGray900Alpha88` #242426e0.

## Platform Bridge

`tokens.m3.*` (Material 3 roles) and `tokens.ios.*` (iOS system roles) map platform roles to Appetite
values; pick the mode with `<AppetiteProvider bridge="brand" | "native">`. Paths:
`m3.colorScheme.primary`, `m3.colorScheme.onPrimary`, `m3.colorScheme.primaryContainer`, `m3.colorScheme.onPrimaryContainer`, `m3.colorScheme.secondary`, `m3.colorScheme.onSecondary`, `m3.colorScheme.secondaryContainer`, `m3.colorScheme.onSecondaryContainer`, `m3.colorScheme.tertiary`, `m3.colorScheme.onTertiary`, `m3.colorScheme.tertiaryContainer`, `m3.colorScheme.onTertiaryContainer`, `m3.colorScheme.error`, `m3.colorScheme.onError`, `m3.colorScheme.errorContainer`, `m3.colorScheme.onErrorContainer`, `m3.colorScheme.surface`, `m3.colorScheme.onSurface`, `m3.colorScheme.surfaceVariant`, `m3.colorScheme.onSurfaceVariant`, `m3.colorScheme.surfaceContainerLowest`, `m3.colorScheme.surfaceContainerLow`, `m3.colorScheme.surfaceContainer`, `m3.colorScheme.surfaceContainerHigh`, `m3.colorScheme.surfaceContainerHighest`, `m3.colorScheme.outline`, `m3.colorScheme.outlineVariant`, `m3.colorScheme.inverseSurface`, `m3.colorScheme.inverseOnSurface`, `m3.colorScheme.inversePrimary`, `m3.colorScheme.scrim`, `m3.colorScheme.shadow`, `m3.colorScheme.primaryStateLayer`, `m3.colorScheme.stateHoverOpacity`, `m3.colorScheme.stateFocusOpacity`, `m3.colorScheme.statePressedOpacity`, `m3.colorScheme.stateDraggedOpacity`, `m3.colorScheme.stateDisabledContentOpacity`, `m3.colorScheme.stateDisabledContainerOpacity`, `m3.colorScheme.stateScrimOpacity`, `m3.shapes.extraSmall`, `m3.shapes.small`, `m3.shapes.medium`, `m3.shapes.large`, `m3.shapes.extraLarge`, `m3.shapes.cornerFull`, `m3.shapes.cornerLargeIncreased`, `m3.typography.displayLarge`, `m3.typography.displayMedium`, `m3.typography.displaySmall`, `m3.typography.headlineLarge`, `m3.typography.headlineMedium`, `m3.typography.headlineSmall`, `m3.typography.titleLarge`, `m3.typography.titleMedium`, `m3.typography.titleSmall`, `m3.typography.bodyLarge`, `m3.typography.bodyMedium`, `m3.typography.bodySmall`, `m3.typography.labelLarge`, `m3.typography.labelMedium`, `m3.typography.labelSmall`, `m3.opacity.stateHoverOpacity`, `m3.opacity.stateFocusOpacity`, `m3.opacity.statePressedOpacity`, `m3.opacity.stateDraggedOpacity`, `m3.opacity.stateDisabledContentOpacity`, `m3.opacity.stateDisabledContainerOpacity`, `m3.opacity.stateScrimOpacity`, `ios.tintColor`, `ios.tintColorPressed`, `ios.label`, `ios.secondaryLabel`, `ios.tertiaryLabel`, `ios.quaternaryLabel`, `ios.systemBackground`, `ios.secondarySystemBackground`, `ios.tertiarySystemBackground`, `ios.separator`, `ios.opaqueSeparator`, `ios.systemFill`, `ios.systemRed`, `ios.systemGreen`, `ios.systemGray`, `ios.glassFill`, `ios.glassFillStrong`, `ios.glassSeparator`, `ios.glassThick`, `ios.systemRedFill`, `ios.systemRedFillStrong`, `ios.sysShapeCornerExtraSmall`, `ios.sysShapeCornerSmall`, `ios.sysShapeCornerMedium`, `ios.sysShapeCornerLarge`, `ios.sysShapeCornerExtraLarge`, `ios.sysShapeCornerCapsule`, `ios.sysShapeCornerGlass`, `ios.sysTypographyLargeTitle`, `ios.sysTypographyTitle1`, `ios.sysTypographyTitle2`, `ios.sysTypographyTitle3`, `ios.sysTypographyHeadline`, `ios.sysTypographyBody`, `ios.sysTypographyCallout`, `ios.sysTypographySubheadline`, `ios.sysTypographyFootnote`, `ios.sysTypographyCaption1`, `ios.sysTypographyCaption2`, `ios.sysTypographyTabBarLabel`, `ios.scrim`, `ios.glassBorder`, `ios.glassBorderDark`, `ios.glassEdge`, `ios.glassShadow`, `ios.glassControl`, `ios.keyboardBackground`, `ios.toggleOff`, `ios.systemGroupedBackground`, `ios.secondarySystemGroupedBackground`, `ios.tertiarySystemFill`, `ios.segmentSelected`, `ios.glassClear`, `ios.systemOrange`, `ios.systemIndigo`, `ios.systemPink`, `ios.systemBlue`.

## Icons

`IconSlot` props and `<Icon name=... />` take these names (Lucide, as on the Figma Icons page):
`a-arrow-down`, `a-arrow-up`, `a-large-small`, `accessibility`, `activity`, `air-vent`, `airplay`, `alarm-clock`, `alarm-clock-check`, `alarm-clock-minus`, `alarm-clock-off`, `alarm-clock-plus`, `alarm-smoke`, `album`, `align-center-horizontal`, `align-center-vertical`, `align-end-horizontal`, `align-end-vertical`, `align-horizontal-distribute-center`, `align-horizontal-distribute-end`, `align-horizontal-distribute-start`, `align-horizontal-justify-center`, `align-horizontal-justify-end`, `align-horizontal-justify-start`, `align-horizontal-space-around`, `align-horizontal-space-between`, `align-start-horizontal`, `align-start-vertical`, `align-vertical-distribute-center`, `align-vertical-distribute-end`, `align-vertical-distribute-start`, `align-vertical-justify-center`, `align-vertical-justify-end`, `align-vertical-justify-start`, `align-vertical-space-around`, `align-vertical-space-between`, `ambulance`, `ampersand`, `ampersands`, `amphora`, `anchor`, `angry`, `annoyed`, `antenna`, `anvil`, `aperture`, `app-window`, `app-window-mac`, `apple`, `archive`, `archive-restore`, `archive-x`, `armchair`, `arrow-big-down`, `arrow-big-down-dash`, `arrow-big-left`, `arrow-big-left-dash`, `arrow-big-right`, `arrow-big-right-dash`, `arrow-big-up`, `arrow-big-up-dash`, `arrow-down`, `arrow-down-0-1`, `arrow-down-1-0`, `arrow-down-a-z`, `arrow-down-from-line`, `arrow-down-left`, `arrow-down-narrow-wide`, `arrow-down-right`, `arrow-down-to-dot`, `arrow-down-to-line`, `arrow-down-up`, `arrow-down-wide-narrow`, `arrow-down-z-a`, `arrow-left`, `arrow-left-from-line`, `arrow-left-right`, `arrow-left-to-line`, `arrow-right`, `arrow-right-from-line`, `arrow-right-left`, `arrow-right-to-line`, `arrow-up`, `arrow-up-0-1`, `arrow-up-1-0`, `arrow-up-a-z`, `arrow-up-down`, `arrow-up-from-dot`, `arrow-up-from-line`, `arrow-up-left`, `arrow-up-narrow-wide`, `arrow-up-right`, `arrow-up-to-line`, `arrow-up-wide-narrow`, `arrow-up-z-a`, `arrows-up-from-line`, `asterisk`, `at-sign`, `atom`, `audio-lines`, `audio-waveform`, `award`, `axe`, `axis-3d`, `baby`, `backpack`, `badge`, `badge-alert`, `badge-cent`, `badge-check`, `badge-dollar-sign`, `badge-euro`, `badge-indian-rupee`, `badge-info`, `badge-japanese-yen`, `badge-minus`, `badge-percent`, `badge-plus`, `badge-pound-sterling`, `badge-question-mark`, `badge-russian-ruble`, `badge-swiss-franc`, `badge-turkish-lira`, `badge-x`, `baggage-claim`, `balloon`, `ban`, `banana`, `bandage`, `banknote`, `banknote-arrow-down`, `banknote-arrow-up`, `banknote-x`, `barcode`, `barrel`, `baseline`, `bath`, `battery`, `battery-charging`, `battery-full`, `battery-low`, `battery-medium`, `battery-plus`, `battery-warning`, `beaker`, `bean`, `bean-off`, `bed`, `bed-double`, `bed-single`, `beef`, `beer`, `beer-off`, `bell`, `bell-dot`, `bell-electric`, `bell-fill`, `bell-minus`, `bell-off`, `bell-plus`, `bell-ring`, `between-horizontal-end`, `between-horizontal-start`, `between-vertical-end`, `between-vertical-start`, `biceps-flexed`, `bike`, `binary`, `binoculars`, `biohazard`, `bird`, `birdhouse`, `bitcoin`, `blend`, `blinds`, `blocks`, `bluetooth`, `bluetooth-connected`, `bluetooth-off`, `bluetooth-searching`, `bold`, `bolt`, `bomb`, `bone`, `book`, `book-a`, `book-alert`, `book-audio`, `book-check`, `book-copy`, `book-dashed`, `book-down`, `book-headphones`, `book-heart`, `book-image`, `book-key`, `book-lock`, `book-marked`, `book-minus`, `book-open`, `book-open-check`, `book-open-text`, `book-plus`, `book-search`, `book-text`, `book-type`, `book-up`, `book-up-2`, `book-user`, `book-x`, `bookmark`, `bookmark-check`, `bookmark-fill`, `bookmark-minus`, `bookmark-plus`, `bookmark-x`, `boom-box`, `bot`, `bot-message-square`, `bot-off`, `bottle-wine`, `bow-arrow`, `box`, `boxes`, `braces`, `brackets`, `brain`, `brain-circuit`, `brain-cog`, `brick-wall`, `brick-wall-fire`, `brick-wall-shield`, `briefcase`, `briefcase-business`, `briefcase-conveyor-belt`, `briefcase-medical`, `bring-to-front`, `brush`, `brush-cleaning`, `bubbles`, `bug`, `bug-off`, `bug-play`, `building`, `building-2`, `bus`, `bus-front`, `cable`, `cable-car`, `cake`, `cake-slice`, `calculator`, `calendar`, `calendar-1`, `calendar-arrow-down`, `calendar-arrow-up`, `calendar-check`, `calendar-check-2`, `calendar-clock`, `calendar-cog`, `calendar-days`, `calendar-fold`, `calendar-heart`, `calendar-minus`, `calendar-minus-2`, `calendar-off`, `calendar-plus`, `calendar-plus-2`, `calendar-range`, `calendar-search`, `calendar-sync`, `calendar-x`, `calendar-x-2`, `calendars`, `camera`, `camera-off`, `candy`, `candy-cane`, `candy-off`, `cannabis`, `cannabis-off`, `captions`, `captions-off`, `car`, `car-front`, `car-taxi-front`, `caravan`, `card-sim`, `carrot`, `case-lower`, `case-sensitive`, `case-upper`, `cassette-tape`, `cast`, `castle`, `cat`, `cctv`, `chart-area`, `chart-bar`, `chart-bar-big`, `chart-bar-decreasing`, `chart-bar-increasing`, `chart-bar-stacked`, `chart-candlestick`, `chart-column`, `chart-column-big`, `chart-column-decreasing`, `chart-column-increasing`, `chart-column-stacked`, `chart-gantt`, `chart-line`, `chart-network`, `chart-no-axes-column`, `chart-no-axes-column-decreasing`, `chart-no-axes-column-increasing`, `chart-no-axes-combined`, `chart-no-axes-gantt`, `chart-pie`, `chart-scatter`, `chart-spline`, `check`, `check-check`, `check-line`, `chef-hat`, `cherry`, `chess-bishop`, `chess-king`, `chess-knight`, `chess-pawn`, `chess-queen`, `chess-rook`, `chevron-down`, `chevron-first`, `chevron-last`, `chevron-left`, `chevron-right`, `chevron-up`, `chevrons-down`, `chevrons-down-up`, `chevrons-left`, `chevrons-left-right`, `chevrons-left-right-ellipsis`, `chevrons-right`, `chevrons-right-left`, `chevrons-up`, `chevrons-up-down`, `chromium`, `church`, `cigarette`, `cigarette-off`, `circle`, `circle-alert`, `circle-arrow-down`, `circle-arrow-left`, `circle-arrow-out-down-left`, `circle-arrow-out-down-right`, `circle-arrow-out-up-left`, `circle-arrow-out-up-right`, `circle-arrow-right`, `circle-arrow-up`, `circle-check`, `circle-check-big`, `circle-chevron-down`, `circle-chevron-left`, `circle-chevron-right`, `circle-chevron-up`, `circle-dashed`, `circle-divide`, `circle-dollar-sign`, `circle-dot`, `circle-dot-dashed`, `circle-ellipsis`, `circle-equal`, `circle-fading-arrow-up`, `circle-fading-plus`, `circle-gauge`, `circle-minus`, `circle-off`, `circle-parking`, `circle-parking-off`, `circle-pause`, `circle-percent`, `circle-pile`, `circle-play`, `circle-plus`, `circle-pound-sterling`, `circle-power`, `circle-question-mark`, `circle-slash`, `circle-slash-2`, `circle-small`, `circle-star`, `circle-stop`, `circle-user`, `circle-user-round`, `circle-x`, `circuit-board`, `citrus`, `clapperboard`, `clipboard`, `clipboard-check`, `clipboard-clock`, `clipboard-copy`, `clipboard-list`, `clipboard-minus`, `clipboard-paste`, `clipboard-pen`, `clipboard-pen-line`, `clipboard-plus`, `clipboard-type`, `clipboard-x`, `clock`, `clock-1`, `clock-10`, `clock-11`, `clock-12`, `clock-2`, `clock-3`, `clock-4`, `clock-5`, `clock-6`, `clock-7`, `clock-8`, `clock-9`, `clock-alert`, `clock-arrow-down`, `clock-arrow-up`, `clock-check`, `clock-fading`, `clock-plus`, `closed-caption`, `cloud`, `cloud-alert`, `cloud-backup`, `cloud-check`, `cloud-cog`, `cloud-download`, `cloud-drizzle`, `cloud-fog`, `cloud-hail`, `cloud-lightning`, `cloud-moon`, `cloud-moon-rain`, `cloud-off`, `cloud-rain`, `cloud-rain-wind`, `cloud-snow`, `cloud-sun`, `cloud-sun-rain`, `cloud-sync`, `cloud-upload`, `cloudy`, `clover`, `club`, `code`, `code-xml`, `codepen`, `codesandbox`, `coffee`, `cog`, `coins`, `columns-2`, `columns-3`, `columns-3-cog`, `columns-4`, `combine`, `command`, `compass`, `component`, `computer`, `concierge-bell`, `cone`, `construction`, `contact`, `contact-round`, `container`, `contrast`, `cookie`, `cooking-pot`, `copy`, `copy-check`, `copy-minus`, `copy-plus`, `copy-slash`, `copy-x`, `copyleft`, `copyright`, `corner-down-left`, `corner-down-right`, `corner-left-down`, `corner-left-up`, `corner-right-down`, `corner-right-up`, `corner-up-left`, `corner-up-right`, `cpu`, `creative-commons`, `credit-card`, `croissant`, `crop`, `cross`, `crosshair`, `crown`, `cuboid`, `cup-soda`, `currency`, `cylinder`, `dam`, `database`, `database-backup`, `database-zap`, `decimals-arrow-left`, `decimals-arrow-right`, `delete`, `dessert`, `diameter`, `diamond`, `diamond-minus`, `diamond-percent`, `diamond-plus`, `dice-1`, `dice-2`, `dice-3`, `dice-4`, `dice-5`, `dice-6`, `dices`, `diff`, `disc`, `disc-2`, `disc-3`, `disc-album`, `divide`, `dna`, `dna-off`, `dock`, `dog`, `dollar-sign`, `donut`, `door-closed`, `door-closed-locked`, `door-open`, `dot`, `download`, `drafting-compass`, `drama`, `dribbble`, `drill`, `drone`, `droplet`, `droplet-off`, `droplets`, `drum`, `drumstick`, `dumbbell`, `ear`, `ear-off`, `earth`, `earth-lock`, `eclipse`, `egg`, `egg-fried`, `egg-off`, `ellipsis`, `ellipsis-vertical`, `equal`, `equal-approximately`, `equal-not`, `eraser`, `ethernet-port`, `euro`, `ev-charger`, `exclamation`, `exclamation-mark`, `expand`, `external-link`, `eye`, `eye-closed`, `eye-off`, `facebook`, `factory`, `fan`, `fast-forward`, `feather`, `fence`, `ferris-wheel`, `figma`, `file`, `file-archive`, `file-axis-3d`, `file-badge`, `file-box`, `file-braces`, `file-braces-corner`, `file-chart-column`, `file-chart-column-increasing`, `file-chart-line`, `file-chart-pie`, `file-check`, `file-check-corner`, `file-clock`, `file-code`, `file-code-corner`, `file-cog`, `file-diff`, `file-digit`, `file-down`, `file-exclamation-point`, `file-headphone`, `file-heart`, `file-image`, `file-input`, `file-key`, `file-lock`, `file-minus`, `file-minus-corner`, `file-music`, `file-output`, `file-pen`, `file-pen-line`, `file-play`, `file-plus`, `file-plus-corner`, `file-question-mark`, `file-scan`, `file-search`, `file-search-corner`, `file-signal`, `file-sliders`, `file-spreadsheet`, `file-stack`, `file-symlink`, `file-terminal`, `file-text`, `file-type`, `file-type-corner`, `file-up`, `file-user`, `file-video-camera`, `file-volume`, `file-x`, `file-x-corner`, `files`, `film`, `fingerprint-pattern`, `fire-extinguisher`, `fish`, `fish-off`, `fish-symbol`, `fishing-hook`, `flag`, `flag-off`, `flag-triangle-left`, `flag-triangle-right`, `flame`, `flame-kindling`, `flashlight`, `flashlight-off`, `flask-conical`, `flask-conical-off`, `flask-round`, `flip-horizontal`, `flip-horizontal-2`, `flip-vertical`, `flip-vertical-2`, `flower`, `flower-2`, `focus`, `fold-horizontal`, `fold-vertical`, `folder`, `folder-archive`, `folder-check`, `folder-clock`, `folder-closed`, `folder-code`, `folder-cog`, `folder-dot`, `folder-down`, `folder-git`, `folder-git-2`, `folder-heart`, `folder-input`, `folder-kanban`, `folder-key`, `folder-lock`, `folder-minus`, `folder-open`, `folder-open-dot`, `folder-output`, `folder-pen`, `folder-plus`, `folder-root`, `folder-search`, `folder-search-2`, `folder-symlink`, `folder-sync`, `folder-tree`, `folder-up`, `folder-x`, `folders`, `footprints`, `forklift`, `form`, `forward`, `frame`, `framer`, `frown`, `fuel`, `fullscreen`, `funnel`, `funnel-plus`, `funnel-x`, `gallery-horizontal`, `gallery-horizontal-end`, `gallery-thumbnails`, `gallery-vertical`, `gallery-vertical-end`, `gamepad`, `gamepad-2`, `gamepad-directional`, `gauge`, `gavel`, `gem`, `georgian-lari`, `ghost`, `gift`, `git-branch`, `git-branch-minus`, `git-branch-plus`, `git-commit-horizontal`, `git-commit-vertical`, `git-compare`, `git-compare-arrows`, `git-fork`, `git-graph`, `git-merge`, `git-pull-request`, `git-pull-request-arrow`, `git-pull-request-closed`, `git-pull-request-create`, `git-pull-request-create-arrow`, `git-pull-request-draft`, `github`, `gitlab`, `glass-water`, `glasses`, `globe`, `globe-lock`, `goal`, `gpu`, `graduation-cap`, `grape`, `grid-2x2`, `grid-2x2-check`, `grid-2x2-plus`, `grid-2x2-x`, `grid-3x2`, `grid-3x3`, `grip`, `grip-horizontal`, `grip-vertical`, `group`, `guitar`, `ham`, `hamburger`, `hammer`, `hand`, `hand-coins`, `hand-fist`, `hand-grab`, `hand-heart`, `hand-helping`, `hand-metal`, `hand-platter`, `handbag`, `handshake`, `hard-drive`, `hard-drive-download`, `hard-drive-upload`, `hard-hat`, `hash`, `hat-glasses`, `haze`, `hd`, `hdmi-port`, `heading`, `heading-1`, `heading-2`, `heading-3`, `heading-4`, `heading-5`, `heading-6`, `headphone-off`, `headphones`, `headset`, `heart`, `heart-crack`, `heart-fill`, `heart-handshake`, `heart-minus`, `heart-off`, `heart-plus`, `heart-pulse`, `heater`, `helicopter`, `hexagon`, `highlighter`, `history`, `hop`, `hop-off`, `hospital`, `hotel`, `hourglass`, `house`, `house-heart`, `house-plug`, `house-plus`, `house-wifi`, `ice-cream-bowl`, `ice-cream-cone`, `id-card`, `id-card-lanyard`, `image`, `image-down`, `image-minus`, `image-off`, `image-play`, `image-plus`, `image-up`, `image-upscale`, `images`, `import`, `inbox`, `indian-rupee`, `infinity`, `info`, `inspection-panel`, `instagram`, `italic`, `iteration-ccw`, `iteration-cw`, `japanese-yen`, `joystick`, `kanban`, `kayak`, `key`, `key-round`, `key-square`, `keyboard`, `keyboard-music`, `keyboard-off`, `lamp`, `lamp-ceiling`, `lamp-desk`, `lamp-floor`, `lamp-wall-down`, `lamp-wall-up`, `land-plot`, `landmark`, `languages`, `laptop`, `laptop-minimal`, `laptop-minimal-check`, `lasso`, `lasso-select`, `laugh`, `layers`, `layers-2`, `layers-plus`, `layout-dashboard`, `layout-grid`, `layout-list`, `layout-panel-left`, `layout-panel-top`, `layout-template`, `leaf`, `leafy-green`, `lectern`, `library`, `library-big`, `life-buoy`, `ligature`, `lightbulb`, `lightbulb-off`, `line-squiggle`, `link`, `link-2`, `link-2-off`, `linkedin`, `list`, `list-check`, `list-checks`, `list-chevrons-down-up`, `list-chevrons-up-down`, `list-collapse`, `list-end`, `list-filter`, `list-filter-plus`, `list-indent-decrease`, `list-indent-increase`, `list-minus`, `list-music`, `list-ordered`, `list-plus`, `list-restart`, `list-start`, `list-todo`, `list-tree`, `list-video`, `list-x`, `loader`, `loader-circle`, `loader-pinwheel`, `locate`, `locate-fixed`, `locate-off`, `lock`, `lock-keyhole`, `lock-keyhole-open`, `lock-open`, `log-in`, `log-out`, `logs`, `lollipop`, `luggage`, `magnet`, `mail`, `mail-check`, `mail-minus`, `mail-open`, `mail-plus`, `mail-question-mark`, `mail-search`, `mail-warning`, `mail-x`, `mailbox`, `mails`, `map`, `map-minus`, `map-pin`, `map-pin-check`, `map-pin-check-inside`, `map-pin-house`, `map-pin-minus`, `map-pin-minus-inside`, `map-pin-off`, `map-pin-pen`, `map-pin-plus`, `map-pin-plus-inside`, `map-pin-x`, `map-pin-x-inside`, `map-pinned`, `map-plus`, `mars`, `mars-stroke`, `martini`, `maximize`, `maximize-2`, `medal`, `megaphone`, `megaphone-off`, `meh`, `memory-stick`, `menu`, `merge`, `message-circle`, `message-circle-code`, `message-circle-dashed`, `message-circle-heart`, `message-circle-more`, `message-circle-off`, `message-circle-plus`, `message-circle-question-mark`, `message-circle-reply`, `message-circle-warning`, `message-circle-x`, `message-square`, `message-square-code`, `message-square-dashed`, `message-square-diff`, `message-square-dot`, `message-square-heart`, `message-square-lock`, `message-square-more`, `message-square-off`, `message-square-plus`, `message-square-quote`, `message-square-reply`, `message-square-share`, `message-square-text`, `message-square-warning`, `message-square-x`, `messages-square`, `mic`, `mic-off`, `mic-vocal`, `microchip`, `microscope`, `microwave`, `milestone`, `milk`, `milk-off`, `minimize`, `minimize-2`, `minus`, `monitor`, `monitor-check`, `monitor-cloud`, `monitor-cog`, `monitor-dot`, `monitor-down`, `monitor-off`, `monitor-pause`, `monitor-play`, `monitor-smartphone`, `monitor-speaker`, `monitor-stop`, `monitor-up`, `monitor-x`, `moon`, `moon-star`, `motorbike`, `mountain`, `mountain-snow`, `mouse`, `mouse-off`, `mouse-pointer`, `mouse-pointer-2`, `mouse-pointer-2-off`, `mouse-pointer-ban`, `mouse-pointer-click`, `move`, `move-3d`, `move-diagonal`, `move-diagonal-2`, `move-down`, `move-down-left`, `move-down-right`, `move-horizontal`, `move-left`, `move-right`, `move-up`, `move-up-left`, `move-up-right`, `move-vertical`, `music`, `music-2`, `music-3`, `music-4`, `navigation`, `navigation-2`, `navigation-2-off`, `navigation-off`, `network`, `newspaper`, `nfc`, `non-binary`, `notebook`, `notebook-pen`, `notebook-tabs`, `notebook-text`, `notepad-text`, `notepad-text-dashed`, `nut`, `nut-off`, `octagon`, `octagon-alert`, `octagon-minus`, `octagon-pause`, `octagon-x`, `omega`, `option`, `orbit`, `origami`, `package`, `package-2`, `package-check`, `package-minus`, `package-open`, `package-plus`, `package-search`, `package-x`, `paint-bucket`, `paint-roller`, `paintbrush`, `paintbrush-vertical`, `palette`, `panda`, `panel-bottom`, `panel-bottom-close`, `panel-bottom-dashed`, `panel-bottom-open`, `panel-left`, `panel-left-close`, `panel-left-dashed`, `panel-left-open`, `panel-left-right-dashed`, `panel-right`, `panel-right-close`, `panel-right-dashed`, `panel-right-open`, `panel-top`, `panel-top-bottom-dashed`, `panel-top-close`, `panel-top-dashed`, `panel-top-open`, `panels-left-bottom`, `panels-right-bottom`, `panels-top-left`, `paperclip`, `parentheses`, `parking-meter`, `party-popper`, `pause`, `paw-print`, `pc-case`, `pen`, `pen-line`, `pen-off`, `pen-tool`, `pencil`, `pencil-line`, `pencil-off`, `pencil-ruler`, `pentagon`, `percent`, `person-standing`, `philippine-peso`, `phone`, `phone-call`, `phone-forwarded`, `phone-incoming`, `phone-missed`, `phone-off`, `phone-outgoing`, `pi`, `piano`, `pickaxe`, `picture-in-picture`, `picture-in-picture-2`, `piggy-bank`, `pilcrow`, `pilcrow-left`, `pilcrow-right`, `pill`, `pill-bottle`, `pin`, `pin-off`, `pipette`, `pizza`, `plane`, `plane-landing`, `plane-takeoff`, `play`, `plug`, `plug-2`, `plug-zap`, `plus`, `pocket`, `pocket-knife`, `podcast`, `pointer`, `pointer-off`, `popcorn`, `popsicle`, `pound-sterling`, `power`, `power-off`, `presentation`, `printer`, `printer-check`, `projector`, `proportions`, `puzzle`, `pyramid`, `qr-code`, `quote`, `rabbit`, `radar`, `radiation`, `radical`, `radio`, `radio-receiver`, `radio-tower`, `radius`, `rail-symbol`, `rainbow`, `rat`, `ratio`, `receipt`, `receipt-cent`, `receipt-euro`, `receipt-indian-rupee`, `receipt-japanese-yen`, `receipt-pound-sterling`, `receipt-russian-ruble`, `receipt-swiss-franc`, `receipt-text`, `receipt-turkish-lira`, `rectangle-circle`, `rectangle-ellipsis`, `rectangle-goggles`, `rectangle-horizontal`, `rectangle-vertical`, `recycle`, `redo`, `redo-2`, `redo-dot`, `refresh-ccw`, `refresh-ccw-dot`, `refresh-cw`, `refresh-cw-off`, `refrigerator`, `regex`, `remove-formatting`, `repeat`, `repeat-1`, `repeat-2`, `replace`, `replace-all`, `reply`, `reply-all`, `rewind`, `ribbon`, `rocket`, `rocking-chair`, `roller-coaster`, `rose`, `rotate-3d`, `rotate-ccw`, `rotate-ccw-key`, `rotate-ccw-square`, `rotate-cw`, `rotate-cw-square`, `route`, `route-off`, `router`, `rows-2`, `rows-3`, `rows-4`, `rss`, `ruler`, `ruler-dimension-line`, `russian-ruble`, `sailboat`, `salad`, `sandwich`, `satellite`, `satellite-dish`, `saudi-riyal`, `save`, `save-all`, `save-off`, `scale`, `scale-3d`, `scaling`, `scan`, `scan-barcode`, `scan-eye`, `scan-face`, `scan-heart`, `scan-line`, `scan-qr-code`, `scan-search`, `scan-text`, `school`, `scissors`, `scissors-line-dashed`, `scooter`, `screen-share`, `screen-share-off`, `scroll`, `scroll-text`, `search`, `search-alert`, `search-check`, `search-code`, `search-slash`, `search-x`, `section`, `send`, `send-horizontal`, `send-to-back`, `separator-horizontal`, `separator-vertical`, `server`, `server-cog`, `server-crash`, `server-off`, `settings`, `settings-2`, `shapes`, `share`, `share-2`, `sheet`, `shell`, `shield`, `shield-alert`, `shield-ban`, `shield-check`, `shield-ellipsis`, `shield-half`, `shield-minus`, `shield-off`, `shield-plus`, `shield-question-mark`, `shield-user`, `shield-x`, `ship`, `ship-wheel`, `shirt`, `shopping-bag`, `shopping-basket`, `shopping-cart`, `shovel`, `shower-head`, `shredder`, `shrimp`, `shrink`, `shrub`, `shuffle`, `sigma`, `signal`, `signal-high`, `signal-low`, `signal-medium`, `signal-zero`, `signature`, `signpost`, `signpost-big`, `siren`, `skip-back`, `skip-forward`, `skull`, `slack`, `slash`, `slice`, `sliders-horizontal`, `sliders-vertical`, `smartphone`, `smartphone-charging`, `smartphone-nfc`, `smile`, `smile-plus`, `snail`, `snowflake`, `soap-dispenser-droplet`, `sofa`, `solar-panel`, `soup`, `space`, `spade`, `sparkle`, `sparkles`, `speaker`, `speech`, `spell-check`, `spell-check-2`, `spline`, `spline-pointer`, `split`, `spool`, `spotlight`, `spray-can`, `sprout`, `square`, `square-activity`, `square-arrow-down`, `square-arrow-down-left`, `square-arrow-down-right`, `square-arrow-left`, `square-arrow-out-down-left`, `square-arrow-out-down-right`, `square-arrow-out-up-left`, `square-arrow-out-up-right`, `square-arrow-right`, `square-arrow-up`, `square-arrow-up-left`, `square-arrow-up-right`, `square-asterisk`, `square-bottom-dashed-scissors`, `square-chart-gantt`, `square-check`, `square-check-big`, `square-chevron-down`, `square-chevron-left`, `square-chevron-right`, `square-chevron-up`, `square-code`, `square-dashed`, `square-dashed-bottom`, `square-dashed-bottom-code`, `square-dashed-kanban`, `square-dashed-mouse-pointer`, `square-dashed-top-solid`, `square-divide`, `square-dot`, `square-equal`, `square-function`, `square-kanban`, `square-library`, `square-m`, `square-menu`, `square-minus`, `square-mouse-pointer`, `square-parking`, `square-parking-off`, `square-pause`, `square-pen`, `square-percent`, `square-pi`, `square-pilcrow`, `square-play`, `square-plus`, `square-power`, `square-radical`, `square-round-corner`, `square-scissors`, `square-sigma`, `square-slash`, `square-split-horizontal`, `square-split-vertical`, `square-square`, `square-stack`, `square-star`, `square-stop`, `square-terminal`, `square-user`, `square-user-round`, `square-x`, `squares-exclude`, `squares-intersect`, `squares-subtract`, `squares-unite`, `squircle`, `squircle-dashed`, `squirrel`, `stamp`, `star`, `star-fill`, `star-half`, `star-off`, `step-back`, `step-forward`, `stethoscope`, `sticker`, `sticky-note`, `stone`, `store`, `stretch-horizontal`, `stretch-vertical`, `strikethrough`, `subscript`, `sun`, `sun-dim`, `sun-medium`, `sun-moon`, `sun-snow`, `sunrise`, `sunset`, `superscript`, `swatch-book`, `swiss-franc`, `switch-camera`, `sword`, `swords`, `syringe`, `table`, `table-2`, `table-cells-merge`, `table-cells-split`, `table-columns-split`, `table-of-contents`, `table-properties`, `table-rows-split`, `tablet`, `tablet-smartphone`, `tablets`, `tag`, `tags`, `tally-1`, `tally-2`, `tally-3`, `tally-4`, `tally-5`, `tangent`, `target`, `telescope`, `tent`, `tent-tree`, `terminal`, `test-tube`, `test-tube-diagonal`, `test-tubes`, `text-align-center`, `text-align-end`, `text-align-justify`, `text-align-start`, `text-cursor`, `text-cursor-input`, `text-initial`, `text-quote`, `text-search`, `text-select`, `text-wrap`, `theater`, `thermometer`, `thermometer-snowflake`, `thermometer-sun`, `thumbs-down`, `thumbs-up`, `ticket`, `ticket-check`, `ticket-minus`, `ticket-percent`, `ticket-plus`, `ticket-slash`, `ticket-x`, `tickets`, `tickets-plane`, `timer`, `timer-off`, `timer-reset`, `toggle-left`, `toggle-right`, `toilet`, `tool-case`, `toolbox`, `tornado`, `torus`, `touchpad`, `touchpad-off`, `tower-control`, `toy-brick`, `tractor`, `traffic-cone`, `train-front`, `train-front-tunnel`, `train-track`, `tram-front`, `transgender`, `trash`, `trash-2`, `tree-deciduous`, `tree-palm`, `tree-pine`, `trees`, `trello`, `trending-down`, `trending-up`, `trending-up-down`, `triangle`, `triangle-alert`, `triangle-dashed`, `triangle-right`, `trophy`, `truck`, `truck-electric`, `turkish-lira`, `turntable`, `turtle`, `tv`, `tv-minimal`, `tv-minimal-play`, `twitch`, `twitter`, `type`, `type-outline`, `umbrella`, `umbrella-off`, `underline`, `undo`, `undo-2`, `undo-dot`, `unfold-horizontal`, `unfold-vertical`, `ungroup`, `university`, `unlink`, `unlink-2`, `unplug`, `upload`, `usb`, `user`, `user-check`, `user-cog`, `user-lock`, `user-minus`, `user-pen`, `user-plus`, `user-round`, `user-round-check`, `user-round-cog`, `user-round-minus`, `user-round-pen`, `user-round-plus`, `user-round-search`, `user-round-x`, `user-search`, `user-star`, `user-x`, `users`, `users-round`, `utensils`, `utensils-crossed`, `utility-pole`, `van`, `variable`, `vault`, `vector-square`, `vegan`, `venetian-mask`, `venus`, `venus-and-mars`, `vibrate`, `vibrate-off`, `video`, `video-off`, `videotape`, `view`, `voicemail`, `volleyball`, `volume`, `volume-1`, `volume-2`, `volume-off`, `volume-x`, `vote`, `wallet`, `wallet-cards`, `wallet-minimal`, `wallpaper`, `wand`, `wand-sparkles`, `warehouse`, `washing-machine`, `watch`, `waves`, `waves-arrow-down`, `waves-arrow-up`, `waves-ladder`, `waypoints`, `webcam`, `webhook`, `webhook-off`, `weight`, `weight-tilde`, `wheat`, `wheat-off`, `whole-word`, `wifi`, `wifi-cog`, `wifi-high`, `wifi-low`, `wifi-off`, `wifi-pen`, `wifi-sync`, `wifi-zero`, `wind`, `wind-arrow-down`, `wine`, `wine-off`, `workflow`, `worm`, `wrench`, `x`, `youtube`, `zap`, `zap-off`, `zoom-in`, `zoom-out`.
