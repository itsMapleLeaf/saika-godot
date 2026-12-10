package app.components

import app.helpers.NodeListRenderer
import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.Control
import godot.api.HBoxContainer
import godot.api.Label

@Script
class Table : Control() {
    data class Column(val label: String, val key: String = label)

    data class Row(val key: String, val cells: List<Control>)

    private val headerLabelList by lazy {
        NodeListRenderer(
            container = ensureNode<Control>("%Header"),
            keyOf = Column::key,
            createNode = { Label().apply { sizeFlagsHorizontal = SizeFlags.EXPAND_FILL } },
            updateNode = { column, node -> node.text = column.label },
        )
    }

    private val rowList by lazy {
        NodeListRenderer(
            container = ensureNode<Control>("%Rows"),
            keyOf = Row::key,
            createNode = {
                HBoxContainer().apply { sizeFlagsHorizontal = SizeFlags.EXPAND_FILL }
            },
            updateNode = { row, rowNode ->
                for (childNode in rowNode.getChildren()) childNode.queueFree()

                for (cellNode in row.cells) {
                    rowNode.addChild(cellNode)
                    cellNode.sizeFlagsHorizontal = SizeFlags.EXPAND_FILL
                }
            },
        )
    }

    fun render(columns: List<Column>, rows: List<Row>) {
        headerLabelList.render(columns)
        rowList.render(rows)
    }
}
