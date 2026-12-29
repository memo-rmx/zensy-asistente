<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Components

105 components plus `ToastProvider`, named as in the Figma file. One file each: `components/<id>.md`.

| Component | Figma | Use it for |
| --- | --- | --- |
| `AIMessage` | AIMessage (12850:84) | AIMessage is one turn of an AI chat. |
| `AIPromptComposer` | AIPromptComposer (12852:118) | AIPromptComposer is where the user writes to the assistant. |
| `Accordion` | Accordion (123:1471) | Accordion keeps secondary details one tap away, such as FAQ answers or order notes. |
| `ActionSheet` | Action Sheet (124:4488) | Action Sheet offers a few actions tied to the current task: a floating card with the action rows Figma draws in its Content Slot. |
| `Alert` | Alert (125:613) | Alert asks for a decision that blocks the flow. |
| `Avatar` | Avatar (61:1218) | Avatar shows who did what: a profile, a chat, an activity. |
| `AvatarGroup` | Avatar group (62:10241) | Avatar group shows who shares a context, such as the members of a chat or the people editing a file, in one compact row. |
| `Badge` | Badge (125:1750) | Badge labels or flags something: a count, a status, an unread mark. |
| `BadgeOverlay` | Badge / Overlay (13301:44) | Badge / Overlay is a glass tag with a white label that holds on any image, in both modes. |
| `BrandBackdrop` | BrandBackdrop (18478:951) | BrandBackdrop is the brand field behind a balance, a hero number or quick actions at the top of a screen. |
| `Breadcrumb` | Breadcrumb (169:1123) | Breadcrumb shows where a screen sits in a deep hierarchy and lets people jump back to any level above it. |
| `Button` | Button (53:4429) | Button performs an action. |
| `ButtonOverlay` | Button / Overlay (13300:51) | Button / Overlay is a round glass icon button that stays legible on any image, in both modes. |
| `CalendarEvent` | Calendar Event (18162:1201) | Calendar Event shows one event as a block on a day grid, a compact block on a week grid or a row in an agenda. |
| `ChartArea` | Chart / Area (15202:32) | ChartArea shows channels that share one total: each band is a series, the top line is the total. |
| `ChartBar` | Chart / Bar (15086:72) | ChartBar compares a few values side by side, one column each, with an optional average line. |
| `ChartBarGrouped` | Chart / Bar - Grouped (15222:45) | ChartBarGrouped compares this period with the last, two bars per category. |
| `ChartBarHorizontal` | Chart / Bar - Horizontal (15203:43) | ChartBarHorizontal ranks categories whose names are words, one row each. |
| `ChartBarStacked` | Chart / Bar - Stacked (15202:55) | ChartBarStacked splits each column total into up to three parts. |
| `ChartBullet` | Chart / Bullet (15222:91) | ChartBullet compares several measures with their targets. |
| `ChartCandlestick` | Chart / Candlestick (15223:96) | ChartCandlestick shows daily open, high, low and close, with a 7-day average and the last price. |
| `ChartDonut` | Chart / Donut (15090:117) | ChartDonut shows how a whole splits into a few parts. |
| `ChartFunnel` | Chart / Funnel (15226:32) | ChartFunnel shows how many people make it through each step of a flow. |
| `ChartGauge` | Chart / Gauge (15222:32) | ChartGauge shows one reading against a scale, such as storage used. |
| `ChartHeatmap` | Chart / Heatmap (15205:32) | ChartHeatmap shows activity over weeks as a grid of cells, darker where there was more. |
| `ChartLegend` | Chart / Legend (15205:192) | ChartLegend names the series of a chart next to it. |
| `ChartLine` | Chart / Line (15088:105) | ChartLine compares this period with the last on one axis: a solid line, a dashed comparison, and a tooltip on one day. |
| `ChartRadar` | Chart / Radar (15225:32) | ChartRadar compares one profile across several axes that share a scale. |
| `ChartRing` | Chart / Ring (15204:38) | ChartRing shows progress toward a few daily goals as concentric rings. |
| `ChartScatter` | Chart / Scatter (15224:49) | ChartScatter shows how two measures relate across many points. |
| `ChartWaterfall` | Chart / Waterfall (15225:49) | ChartWaterfall bridges a start total to an end total through its gains and losses. |
| `Checkbox` | Checkbox (169:6573) | Checkbox turns one option on or off, or shows that a group is partly selected. |
| `Chip` | Chip (171:2513) | Chip is a compact, selectable and removable token: a filter, a tag, a recipient. |
| `ChipInput` | Chip Input (183:5055) | Chip Input collects several short values in one field, such as tags, recipients or filters. |
| `ColorPicker` | Color Picker (15757:1016) | Color Picker chooses a color from the spectrum or from the product palette. |
| `CompactButton` | Compact Button (173:7265) | Compact Button is a small round icon button for toolbars, sheet headers and image overlays. |
| `Composer` | Composer (16110:738) | Composer is the bar where people write a message or a comment. |
| `ContextMenu` | Context Menu (10098:261) | ContextMenu wraps an object; a long press opens a card of its actions, the destructive one last under a separator. |
| `CounterInput` | Counter Input (183:6004) | Counter Input sets a small whole number, such as guests or portions, with minus and plus or by typing. |
| `DatePicker` | Date Picker (172:6275) | Date Picker chooses one date from a month grid, when the shape of the month matters. |
| `DigitInput` | Digit Input (179:5380) | Digit Input takes a short one-time code or PIN, one digit per cell. |
| `Divider` | Divider (4120:203) | Divider is a hairline that separates content: across a screen, with a short label such as "or", or between items in a row. |
| `DropdownMenu` | DropdownMenu (196:3009) | DropdownMenu is an anchored menu tied to a trigger: a short list of options, one of which can carry the check. |
| `EmptyState` | Empty State (13265:307) | Empty State is the placeholder for a list or screen with nothing to show: no transactions yet, a failed load, a finished setup. |
| `FileUpload` | File Upload (4107:175) | File Upload lets people pick a file, follow its upload and remove or retry it. |
| `FloatingActionButton` | Floating Action Button (171:4485) | Floating Action Button is the screen's one primary action. |
| `HorizontalCard` | Horizontal Card (8225:8874) | Horizontal Card is one tappable item of a list or feed: a booking, a restaurant, an exercise. |
| `IconCard` | Icon Card (8225:10873) | Icon Card leads with an icon instead of a picture. |
| `IconTile` | IconTile (18283:57521) | IconTile puts a Lucide icon on a rounded tile, the visual anchor of a paywall, a feature gate, an empty state or a Live Card. |
| `IconToggle` | IconToggle (18405:2023) | IconToggle switches an outline icon to its filled glyph in the meaning color. |
| `KeyValueRow` | Key Value Row (15093:76) | Key Value Row shows one pair: the label on the left, the value on the right. |
| `List` | List (4121:315) | List is one row of a list or a settings group. |
| `LiveCardBars` | LiveCardBars (18381:1944) | LiveCardBars shows a live value with a 7 day bar chart under it and one highlighted day. |
| `LiveCardProgress` | LiveCardProgress (18380:904) | LiveCardProgress shows one value that changes within minutes, with a progress bar under it. |
| `LiveCardRing` | LiveCardRing (18381:1518) | LiveCardRing shows a live value with a ring that shows the share of a goal. |
| `LiveCardRoute` | LiveCardRoute (18380:1364) | LiveCardRoute shows a live value with a route arc between two places and a marker at the current position. |
| `LiveCardSteps` | LiveCardSteps (18380:1138) | LiveCardSteps shows a live value with three stages: done, current and next. |
| `Modal` | Modal (209:1676) | Modal is the centered dialog that interrupts the flow and asks for a decision: one primary and one secondary action. |
| `ModalSheet` | Modal Sheet (244:4922) | Modal Sheet is the generic bottom sheet container. |
| `MotionConfetti` | MotionConfetti (18389:1936) | MotionConfetti bursts 28 pieces outward once, then lets them drift down and fade. |
| `Navigation` | Navigation (8015:2800) | Navigation switches between the top-level sections of an app. |
| `NavigationDrawer` | Navigation Drawer (15411:1094) | Navigation Drawer holds the destinations that do not fit a bottom Navigation. |
| `NowIndicator` | Now Indicator (18200:1094) | Now Indicator marks the current minute across a Time Grid, with the time in the gutter. |
| `Pagination` | Pagination (4115:210) | Pagination shows the position within a paged sequence and moves to another page. |
| `PaymentCard` | PaymentCard (18477:1002) | PaymentCard shows a bank or wallet card with its name, masked number, holder and expiry. |
| `PlanCard` | Plan Card (18162:1626) | Plan Card shows one plan with its price and billing rule; stack two to four and select exactly one. |
| `PriceRow` | Price Row (13325:119) | Price Row lists the lines of an order summary, with the total in the strong style under a divider. |
| `ProgressBar` | Progress Bar (10056:167) | Progress Bar shows how far a task has got, such as an upload, a download or a step of onboarding. |
| `ProgressRing` | Progress Ring (13265:392) | Progress Ring shows how far something has got, such as an upload, a goal or a profile that is 75 percent complete. |
| `ProgressSteps` | Progress Steps (10058:246) | Progress Steps shows where the user is in a short, fixed sequence, such as checkout or onboarding. |
| `QuickActionButton` | Quick Action Button (4442:209) | Quick Action Button is a compact shortcut: a 56 pt tile with an icon and a one-word label under it. |
| `Radio` | Radio (211:4275) | Radio picks one option of a group. |
| `RangeSlider` | Range Slider (212:691) | Range Slider picks a lower and an upper bound across a known range, with two thumbs on one track. |
| `Rating` | Rating (4118:247) | Rating shows a score as stars, or takes one from 0 to 5. |
| `RatingScore` | Rating / Score (13325:130) | Rating / Score is a compact score, one star plus the number, where five stars would be too heavy. |
| `RichTooltip` | Rich Tooltip (27:12274) | Rich Tooltip explains a control in more than its label can carry: a subhead, a sentence and up to two actions. |
| `ScrollEdge` | ScrollEdge (18469:1087) | ScrollEdge blurs and fades the content that scrolls under a bar or past the edge of a scrolling row. |
| `Search` | Search (8271:6883) | Search takes a query. |
| `SectionHeader` | Section Header (4441:148) | Section Header sits above a carousel or a list. |
| `SegmentedControl` | Segmented Control (211:3084) | Segmented Control switches between two to five views of the same content, such as Day, Week and Month. |
| `SideSheet` | Side Sheet (16:66580) | Side Sheet holds details or settings beside the main content. |
| `Skeleton` | Skeleton (10057:83) | Skeleton holds the shape of content that is still loading, so the page does not jump when data arrives. |
| `SlideButton` | Slide Button (18147:1422) | Slide Button asks for a deliberate slide before an action that is hard to undo, such as ending a workout, paying or deleting. |
| `Slider` | Slider (212:625) | Slider picks one value on a known range, such as volume, brightness or a price limit. |
| `SocialButton` | Social Button (60:2154) | Social Button starts a third-party sign-in: a pill with the provider mark and a title, or the mark alone. |
| `Sparkline` | Sparkline (15091:126) | Sparkline shows the shape of a metric over time, next to the number it belongs to. |
| `Spinner` | Spinner (10056:156) | Spinner shows that work is in progress when the wait has no measurable end: a network call, sign in, a sync. |
| `SplitButton` | Split Button (18248:535) | Split Button joins a primary action to a menu of related actions. |
| `Stepper` | Stepper (13325:110) | Stepper changes a whole number by one: the quantity of a cart line, a guest count. |
| `Table` | Table (16152:1156) | Table shows rows of records in columns. |
| `Tabs` | Tabs (215:1212) | Tabs switch between sibling views of the same screen, such as Overview, Details and Reviews. |
| `TextArea` | Text Area (12892:639) | Text Area takes several lines of text. |
| `TextInput` | Text Input (179:3415) | Text Input takes one line of text. |
| `TimeGrid` | Time Grid (18200:1093) | Time Grid draws the hours behind a day or week view; Calendar Event blocks and the Now Indicator sit on top of it. |
| `TimePicker` | Time Picker (15756:979) | Time Picker chooses a time slot and a duration from the slots a service offers. |
| `TimelineStep` | Timeline Step (18175:394) | Timeline Step shows one step of a trial, an order or an onboarding as done, current or upcoming. |
| `Toast` | Toast (215:1562) | Toast is a transient message that confirms or reports something without taking over the screen. |
| `ToastProvider` | ToastProvider (215:1562) | ToastProvider is the part Figma does not draw: where a Toast appears, how long it stays, what happens when a second one arrives, and how it is announced. |
| `Toggle` | Toggle (216:449) | Toggle turns one setting on or off and takes effect at once. |
| `Toolbar` | Toolbar (10100:155) | Toolbar is the bar of icon actions under a screen or a piece of content: share, save, move, delete, and one primary action when the screen has one. |
| `Tooltip` | Tooltip (179:8736) | Tooltip is a short hint next to an element. |
| `TopBar` | Top Bar (4484:20197) | Top Bar sits at the top of a screen: a back button, a title with an optional caption, and either one main button or a pill of secondary actions. |
| `TrendChip` | Trend Chip (15092:103) | Trend Chip shows how a number moved, with an arrow for the direction and a color for whether that is good news. |
| `TypingIndicator` | Typing Indicator (15563:147) | Typing Indicator shows that someone is typing. |
| `VerticalCard` | Vertical Card (4498:9109) | Vertical Card shows one item of a list, grid or carousel: a stay, a product, a class, a restaurant. |
| `WeekStrip` | Week Strip (18177:912) | Week Strip moves between the days of a week in a day or week view, with today and days that have events marked. |
