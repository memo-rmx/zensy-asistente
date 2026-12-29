# Screen recipes

Four screens most apps start with, built only from library components and theme values. Each recipe says which
components to use and how to stack them; the exact call of each component in your stack is on its page in
`docs/components/<id>.md` (one example per stack, compiled in the library's tests). React Native versions of all four run
in the starter (`starter/src/templates/`).

Every recipe follows the same frame:

1. The screen background is the theme's `bgWhite0` (`bg-white-0` in Figma), read from the theme.
2. Top Bar first, below the top safe area. Content scrolls under it. Navigation or Toolbar last, above the bottom safe area.
3. Horizontal padding and gaps are spacing tokens (`space4` for the screen edge, `space2` to `space6` between groups).
4. Text that is not part of a component uses a Figma text style (`base/default`, `lg/emphasized`, ...), never a font size.
5. Group rows with Section Header plus List rows. Rows draw their own height, padding and separators.

## Settings screen

| Part | Component |
| --- | --- |
| Header with back | Top Bar (`title`, `onBack`) |
| Profile row | List with `leadingAvatar`, `label` = name, `description` = email, chevron trailing; or Avatar + text styles |
| Group title | Section Header (or the List group's own label) |
| On / off settings | List with Toggle trailing (`trailing` toggle + `checked` + `onCheckedChange`) |
| One choice of a few (Theme: System, Light, Dark) | Segmented Control, or List rows with radio trailing in a Modal Sheet |
| Links (Privacy, Terms, Help) | List with chevron trailing and `onPress` |
| Version | Key Value Row, or List with `trailingText` |
| Log out | Button `type="error"` `variant="weak"` (or `outline`), full width; confirm with Modal |

Names per stack: React Native `TopBar`, `List`, `Avatar`, `SectionHeader`, `Toggle`, `SegmentedControl`, `KeyValueRow`, `Button`, `Modal`; SwiftUI `AppetiteTopBar`, `AppetiteList`, `AppetiteAvatar`, `AppetiteSectionHeader`, `AppetiteToggle`, `AppetiteSegmentedControl`, `AppetiteKeyValueRow`, `AppetiteButton`, `AppetiteModal`; Compose `AppetiteTopBar`, `AppetiteList`, `AppetiteAvatar`, `AppetiteSectionHeader`, `AppetiteToggle`, `AppetiteSegmentedControl`, `AppetiteKeyValueRow`, `AppetiteButton`, `AppetiteModal`; Flutter `TopBar`, `AppetiteList`, `AppetiteAvatar`, `SectionHeader`, `Toggle`, `SegmentedControl`, `KeyValueRow`, `Button`, `Modal`.

## List and detail

| Part | Component |
| --- | --- |
| List screen header | Top Bar (size for a top-level screen, `onBack` only when pushed) |
| Search | Search (Field) under the Top Bar |
| Filters | a wrapping row of Chip (`selected`) or Segmented Control (2 to 5 views) |
| Rows | List (`label`, `description`, leading icon or avatar, chevron) or Horizontal Card for rich items |
| Loading / nothing found | Skeleton while loading; Empty State when there is nothing |
| Detail header | Top Bar with `onBack` and the item's title |
| Facts | Key Value Row stack; Badge for a status |
| Sections of the detail | Tabs (sibling views of the same item) |
| Main action | Button `size="lg"` at the bottom, or Floating Action Button for a create action on the list |

Names per stack: React Native `TopBar`, `Search`, `Chip`, `SegmentedControl`, `List`, `HorizontalCard`, `Skeleton`, `EmptyState`, `KeyValueRow`, `Badge`, `Tabs`, `Button`, `FloatingActionButton`; SwiftUI `AppetiteTopBar`, `AppetiteSearch`, `AppetiteChip`, `AppetiteSegmentedControl`, `AppetiteList`, `AppetiteHorizontalCard`, `AppetiteSkeleton`, `AppetiteEmptyState`, `AppetiteKeyValueRow`, `AppetiteBadge`, `AppetiteTabs`, `AppetiteButton`, `AppetiteFloatingActionButton`; Compose `AppetiteTopBar`, `AppetiteSearch`, `AppetiteChip`, `AppetiteSegmentedControl`, `AppetiteList`, `AppetiteHorizontalCard`, `AppetiteSkeleton`, `AppetiteEmptyState`, `AppetiteKeyValueRow`, `AppetiteBadge`, `AppetiteTabs`, `AppetiteButton`, `AppetiteFloatingActionButton`; Flutter `TopBar`, `Search`, `AppetiteChip`, `SegmentedControl`, `AppetiteList`, `HorizontalCard`, `Skeleton`, `EmptyState`, `KeyValueRow`, `AppetiteBadge`, `Tabs`, `Button`, `AppetiteFloatingActionButton`.

## Form

| Part | Component |
| --- | --- |
| Header | Top Bar with `onBack` (or a Modal Sheet title when the form is a sheet) |
| Fields | Text Input (one line, `label` always, `help` for hints, `error` + `help` for a validation message), Text Area (several lines) |
| Choices | Radio group (one of many), Checkbox (agree, several of many), Toggle (applies at once), Stepper (small numbers), Slider (a range) |
| Submit | Button `size="lg"`, brand filled, `loading` while saving, `disabled` until valid |
| Result | Toast through the toast provider (success), error on the field itself |

Keyboard: chain fields with the return key (next, done on the last); scroll views that hold inputs keep taps and dismiss
the keyboard on drag (React Native rule 11, details in the `appetite-ui` skill, `agent/skills/appetite-ui/SKILL.md`).

Names per stack: React Native `TopBar`, `TextInput`, `TextArea`, `Radio`, `Checkbox`, `Toggle`, `Stepper`, `Slider`, `Button`, `ToastProvider`; SwiftUI `AppetiteTopBar`, `AppetiteTextField`, `AppetiteTextArea`, `AppetiteRadio`, `AppetiteCheckbox`, `AppetiteToggle`, `AppetiteStepper`, `AppetiteSlider`, `AppetiteButton`, `.appetiteToastProvider`; Compose `AppetiteTopBar`, `AppetiteTextInput`, `AppetiteTextArea`, `AppetiteRadio`, `AppetiteCheckbox`, `AppetiteToggle`, `AppetiteStepper`, `AppetiteSlider`, `AppetiteButton`, `AppetiteToastProvider`; Flutter `TopBar`, `TextInput`, `TextArea`, `AppetiteRadio`, `AppetiteCheckbox`, `Toggle`, `AppetiteStepper`, `AppetiteSlider`, `Button`, `AppetiteToastProvider`.

## Sheet flow

| Part | Component |
| --- | --- |
| Trigger | Button, List row or Toolbar action |
| A few actions on the current item | Action Sheet |
| A small form or a picker (filters, select one) | Modal Sheet (`title`, `primaryAction`, `secondaryAction`, content in its slot: List rows with radio trailing for a select) |
| A decision that interrupts | Modal (one primary, one secondary action) |
| Confirmation afterwards | Toast |

Sheets are controlled: keep the open state in the screen and close it in `onClose`, which Back (Android), swipe down
and the screen reader's escape gesture all call.

Names per stack: React Native `Button`, `ActionSheet`, `ModalSheet`, `List`, `Modal`, `ToastProvider`; SwiftUI `AppetiteButton`, `AppetiteActionSheet`, `AppetiteModalSheet`, `AppetiteList`, `AppetiteModal`, `.appetiteToastProvider`; Compose `AppetiteButton`, `AppetiteActionSheet`, `AppetiteModalSheet`, `AppetiteList`, `AppetiteModal`, `AppetiteToastProvider`; Flutter `Button`, `ActionSheet`, `ModalSheet`, `AppetiteList`, `Modal`, `AppetiteToastProvider`.

## Check before you finish

- No hex, rgb or named color, no font size, family or weight, no padding, margin, gap, width, height or radius number in
  your screen: every value comes from the theme or from a component prop.
- Branch on the theme's platform convention, never on the operating system.
- Every icon-only control has an accessibility label.
- Light and dark, both conventions (iOS and Material), the largest text size.
