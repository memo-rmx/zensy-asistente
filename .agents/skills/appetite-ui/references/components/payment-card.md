<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# PaymentCard (`PaymentCard`)

Figma: PaymentCard `18477:1002`. Source: `src/components/PaymentCard.tsx`.
`import { PaymentCard } from '@appetite-ui/react-native';`

PaymentCard shows a bank or wallet card with its name, masked number, holder and expiry.

## Figma property → prop

Style → `variant` ('brand' default); Name → `name`; Number → `number`; Holder → `holder`; Expiry → `expiry`; **not in Figma:** `accessibilityLabel` (default: the four texts), `style` (width, default 345), `testID`; one element, not interactive

## Usage

```tsx
import { PaymentCard } from '@appetite-ui/react-native';

<PaymentCard name="Appetite Debit" number="••••  ••••  ••••  4242" holder="Matteo Ribeiro" expiry="09/29" />
<PaymentCard variant="black" name="Virtual" number="••••  ••••  ••••  1881" holder="Matteo Ribeiro" expiry="03/28" />
```

Use Brand for the main card and Black for a second or virtual card, in carousels, card settings and checkout. It is
345 x 216 pt at radius 2xl with padding 24; set `width` in `style` for another card width (the ring pattern stays anchored
to the top-right corner).

**Do:** Use Brand for the main card and Black for a second or virtual card, with the number masked to the last four digits.

**Don't:** Show a full card number or the security code on it.

SwiftUI (`AppetitePaymentCard`):

```swift
AppetitePaymentCard(name: "Appetite Debit", number: "••••  ••••  ••••  4242", holder: "Matteo Ribeiro", expiry: "09/29")
```

Jetpack Compose (`AppetitePaymentCard`):

```kotlin
AppetitePaymentCard(name = "Appetite Debit", number = "••••  ••••  ••••  4242", holder = "Matteo Ribeiro", expiry = "09/29")
```

Flutter (`PaymentCard`):

```dart
const PaymentCard(name: 'Appetite Debit', number: '••••  ••••  ••••  4242', holder: 'Matteo Ribeiro', expiry: '09/29')
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `variant` | 'brand' \| 'black' | "brand" | Figma Style. Default "brand" (Figma's default). Black is for a second or virtual card. |
| `name` (required) | string |  | Figma Name, for example "Appetite Debit". |
| `number` (required) | string |  | Figma Number: the masked number as shown, for example "•••• •••• •••• 4242". |
| `holder` (required) | string |  | Figma Holder, for example "Matteo Ribeiro". |
| `expiry` (required) | string |  | Figma Expiry, for example "09/29". |
| `accessibilityLabel` | string |  | Overrides the spoken label. Default: name, number, holder and expiry in reading order. |
| `style` | StyleProp<ViewStyle> |  | Layout (margins, width). 345 x 216 pt as in Figma. |
| `testID` | string |  |  |

## Figma mapping

Every property of Payment Card 18477:1002 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| Style (Brand, Black) | `variant` ('brand' default) |
| Name | `name` |
| Number | `number` |
| Holder | `holder` |
| Expiry | `expiry` |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same on iOS and Material (iOS: Wallet card art; Android: Google Wallet card). Brand is brand/base with a Depth
layer, static/static-black-alpha-40 under a diagonal fade, so it deepens to the bottom right and follows a rebrand. Black
is static/static-black-950 with a 1 pt glass/separator rim. Not interactive: put it in a carousel for swipe.

## Accessibility

One element whose label is the name, number, holder and expiry in reading order. Pass accessibilityLabel to say it
differently, for example "Appetite Debit, card ending 4242, expires September 2029".
