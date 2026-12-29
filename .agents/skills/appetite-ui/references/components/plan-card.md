<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Plan Card (`PlanCard`)

Figma: Plan Card `18162:1626`. Source: `src/components/PlanCard.tsx`.
`import { PlanCard } from '@appetite-ui/react-native';`

Plan Card shows one plan with its price and billing rule; stack two to four and select exactly one.

## Figma property → prop

Selected → `selected` (false default) + `onSelect`; Name → `name`; Detail → `detail`; Show Price + Price → `price`; Period → `period`; Badge + badge Label → `badge`; **not in Figma:** `accessibilityLabel`, `style`, `testID`; the whole card is one radio, fills the parent (Figma 345 pt); badge is Badge State Brand, Pill, Color (since 19 Nov 2026, as in Figma)

## Usage

```tsx
import { PlanCard } from '@appetite-ui/react-native';

const [plan, setPlan] = useState('yearly');

<PlanCard name="Yearly" detail="$59.99 billed once a year" price="$4.99" period="per month" badge="Best value"
selected={plan === 'yearly'} onSelect={() => setPlan('yearly')} />
<PlanCard name="Monthly" detail="Billed every month" price="$7.99" period="per month"
selected={plan === 'monthly'} onSelect={() => setPlan('monthly')} />
```

Stack the cards with a 16 pt gap (spacing/4). Put the saving or the trial in `badge` and the billing rule in `detail`. On iOS, SubscriptionStoreView draws its own plan list; use Plan Card when you build the paywall yourself.

**Do:** Stack two to four cards and keep exactly one selected; put the saving in the badge.

**Don't:** Use it for a single plan or let more than one card be selected.

SwiftUI (`AppetitePlanCard`):

```swift
VStack(spacing: 16) {
    AppetitePlanCard(name: "Yearly", detail: "$59.99 billed once a year", price: "$4.99", period: "per month", badge: "Best value",
                     selected: plan == "yearly") { plan = "yearly" }
    AppetitePlanCard(name: "Monthly", detail: "Billed every month", price: "$7.99", period: "per month",
                     selected: plan == "monthly") { plan = "monthly" }
}
```

Jetpack Compose (`AppetitePlanCard`):

```kotlin
var plan by remember { mutableStateOf("yearly") }
Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    AppetitePlanCard("Yearly", detail = "\$59.99 billed once a year", price = "\$4.99", period = "per month", badge = "Best value",
        selected = plan == "yearly", onSelect = { plan = "yearly" })
    AppetitePlanCard("Monthly", detail = "Billed every month", price = "\$7.99", period = "per month",
        selected = plan == "monthly", onSelect = { plan = "monthly" })
}
```

Flutter (`PlanCard`):

```dart
String plan = 'yearly';
return StatefulBuilder(
builder: (BuildContext context, StateSetter setState) => Column(
    spacing: apSpace4,
    children: <Widget>[
      PlanCard(name: 'Yearly', detail: r'$59.99 billed once a year', price: r'$4.99', period: 'per month', badge: 'Best value',
          selected: plan == 'yearly', onSelect: () => setState(() => plan = 'yearly')),
      PlanCard(name: 'Monthly', detail: 'Billed every month', price: r'$7.99', period: 'per month',
          selected: plan == 'monthly', onSelect: () => setState(() => plan = 'monthly')),
    ],
),
)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `name` (required) | string |  | Figma Name, for example "Yearly". |
| `detail` | string |  | Figma Detail, the billing rule ("$59.99 billed once a year"). Omit to hide. |
| `price` | string |  | Figma Price ("$4.99"). Show Price + Price: omit to hide the price column. |
| `period` | string |  | Figma Period ("per month"), under the price. |
| `badge` | string |  | Figma Badge + the badge's Label ("Best value"). Omit to hide. |
| `selected` | boolean | false | Figma Selected. Default false. |
| `onSelect` | () => void |  | Called when the user selects this card. Selecting the selected card does nothing. |
| `accessibilityLabel` | string |  | Defaults to name, price, period, detail and badge. |
| `style` | StyleProp<ViewStyle> |  | Layout only (margins). |
| `testID` | string |  |  |

## Figma mapping

Every property of Plan Card 18162:1626 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Selected` False, True | `selected` (false default, as in Figma) + `onSelect` |
| `Name` | `name` |
| `Detail` | `detail` (omit to hide) |
| `Show Price` + `Price` | `price` (omit to hide the price column) |
| `Period` | `period` |
| `Badge` + the badge's Label | `badge` (omit to hide; Figma shows "Best value" by default) |
| none in Figma | `accessibilityLabel`, `style`, `testID` |

## Platform

The same card on iOS and Material: radius xl, padding spacing/4, a 1 pt border/sub-200 stroke on bg/white-0, selected a 2 pt brand/base stroke on brand/lighter at the same height. The radio inside is display only; the whole card selects. Selecting plays toggle feedback. Code fills the parent width (Figma 345 pt).

## Accessibility

One radio element: name, price and period, detail and badge in the label, checked when selected. The whole card is the touch target (78 pt tall at the default text size). Selecting the selected card does nothing.
