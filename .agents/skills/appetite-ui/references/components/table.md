<!-- Appetite UI Code 1.1.2 agent kit, generated from the library's code. Edit it freely for your project; a new Appetite UI release brings a new kit to merge. -->

# Table (`Table`)

Figma: Table `16152:1156`. Source: `src/components/Table.tsx`.
`import { Table } from '@appetite-ui/react-native';`

Table shows rows of records in columns. The first column stays pinned while the others scroll sideways, as in the Figma component.

## Figma property → prop

Layout → `layout` ('inset' default, 'fullBleed'); Show pinned column → `pinnedColumn` (a column key; default the first column, `null` none); Show actions column → `renderActions` (+ `actionsLabel`); Row 3, Row 4 → `rows` length (not props); header Label → `columns[].label`; Type Icon + Swap → `columns[].icon`; Align → `columns[].align` ('leading' default, 'trailing'); Sort → `sort` { key, direction 'asc' \| 'desc' } + `onSortChange`, `columns[].sortable`; cell Content → `columns[].render`; Density → `density` ('default' default: the Table's own instances use Default; 'compact', 'comfortable'); also `columns[].width`, `rows`, `rowKey`, `accessibilityLabel`, `style`, `testID`

## Usage

Layout defaults to inset and the first column is pinned, like the Figma component. The app sorts the rows; the Table reports the next sort.

```tsx
import { Table, Badge, Button, type TableSort } from '@appetite-ui/react-native';

const [sort, setSort] = useState<TableSort>({ key: 'name', direction: 'asc' });
<Table
columns={[
    { key: 'name', label: 'Task', icon: 'type', sortable: true },
    { key: 'due', label: 'Due', align: 'trailing', width: 104 },
    { key: 'status', label: 'Status', width: 132, render: (r) => <Badge label={r.status} state="information" dot /> },
]}
rows={sortedRows}
sort={sort}
onSortChange={setSort}
renderActions={(r) => <Button iconOnly icon="circle" type="neutral" variant="weak" accessibilityLabel={`More for ${r.name}`} />}
/>
```

**Do:** Show records in columns, with the first column as the row's name.

**Don't:** Use it on a phone for two columns; a List or Key Value Row reads better.

SwiftUI (`AppetiteTableView`):

```swift
AppetiteTableView(columns: [
    AppetiteTableColumn<UsageOrder>(key: "number", label: "Order", text: { $0.number }),
    AppetiteTableColumn<UsageOrder>(key: "total", label: "Total", align: .trailing, text: { $0.total }),
], rows: orders)
```

Jetpack Compose (`AppetiteTable`):

```kotlin
AppetiteTable(columns = listOf(
    TableColumn<UsageOrder>(key = "number", label = "Order", text = { it.number }),
    TableColumn(key = "total", label = "Total", align = TableAlign.Trailing, text = { it.total }),
), rows = orders)
```

Flutter (`AppetiteTable`):

```dart
AppetiteTable<UsageOrder>(columns: <TableColumn<UsageOrder>>[
TableColumn<UsageOrder>(key: 'number', label: 'Order', text: (UsageOrder o) => o.number),
TableColumn<UsageOrder>(key: 'total', label: 'Total', align: TableAlign.trailing, text: (UsageOrder o) => o.total),
], rows: orders)
```

## Props

Generated from the TypeScript types.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `layout` | 'inset' \| 'fullBleed' | "inset" | Figma Layout. Default "inset". |
| `columns` (required) | readonly TableColumn<Row>[] |  |  |
| `rows` (required) | readonly Row[] |  |  |
| `rowKey` | (row: Row, index: number) => string |  | Stable key per row. Default: the row's index. |
| `pinnedColumn` | string \| null |  | Figma Show pinned column: the key of the column fixed at the left. Default: the first column's key. `null` pins nothing. |
| `renderActions` | (row: Row, index: number) => ReactNode |  | Figma Show actions column: the content of the last column (trailing, table/column-action wide, empty header). |
| `actionsLabel` | string | "Actions" | Accessibility label of the actions column. Default "Actions". |
| `density` | 'compact' \| 'default' \| 'comfortable' | "default" | Figma _Table Cell Density. Default "default" (the Table's own instances use Default). |
| `sort` | TableSort |  | Figma Sort: the sorted column and direction; none when omitted. |
| `onSortChange` | (sort: TableSort) => void |  | A sortable header was pressed: the next sort (none, asc, desc, asc, ...). |
| `style` | StyleProp<ViewStyle> |  | Outer layout (margins). |
| `accessibilityLabel` | string |  | The table's name for screen readers. |
| `testID` | string |  |  |

## Figma mapping

Every property of Table 16152:1156 and the prop it maps to.

| Figma property | Code |
| --- | --- |
| `Layout` Inset \| Full bleed | `layout` 'inset' \| 'fullBleed' (default 'inset') |
| `Show pinned column` (Boolean, default true) | `pinnedColumn` (a column key; default the first column, `null` for none) |
| `Show actions column` (Boolean) | `renderActions` (the actions column shows when it is set) and `actionsLabel` |
| `Row 3`, `Row 4` (Booleans) | not props: the number of `rows` |
| _Table Header Cell `Label`, `Align`, `Type Icon` + `Type Icon Swap` | `columns[].label`, `columns[].align`, `columns[].icon` |
| _Table Header Cell `Sort` None \| Asc \| Desc | `sort` + `onSortChange`; `columns[].sortable` makes a header pressable |
| _Table Cell `Content` (swap), `Align` | `columns[].render`, `columns[].align` |
| _Table Cell `Density` Compact \| Default \| Comfortable | `density` 'compact' \| 'default' \| 'comfortable' (default 'default') |

Density defaults to default (56 pt rows) because the Table component itself uses Density Default; the _Table Cell set alone defaults to Compact. A 40 pt fade at the right edge hints that more columns scroll; it hides at the end of the scroll. Column widths default to the table/column tokens (lead 160, default 120, action 80).

## Platform

Table looks the same on both conventions.

| | ios | material |
| --- | --- | --- |
| Look | Figma Table | Same: the Figma component has no Platform mode difference |

## Accessibility

The table is a list with your `accessibilityLabel`. A sortable header is a button that says its label and its sort ("Due, sorted ascending"), with a hit area of at least 44 pt on iOS and 48 dp on Android. Cells keep their own roles, so buttons in the actions column stay reachable.
