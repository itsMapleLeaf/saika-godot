package app.components

import app.helpers.NodeListRenderer
import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.Control
import godot.api.HBoxContainer
import godot.api.Label
import godot.api.Node
import godot.common.extensions.convertToTitleCase
import kotlin.reflect.full.declaredMemberProperties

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
                rowNode.clear()

                for (cellNode in row.cells) {
                    rowNode.addChild(cellNode)
                    cellNode.sizeFlagsHorizontal = SizeFlags.EXPAND_FILL
                }
            },
        )
    }

    override fun _ready() {
        headerLabelList.container.clear()
        rowList.container.clear()
    }

    fun render(columns: List<Column>, rows: List<Row>) {
        headerLabelList.render(columns)
        rowList.render(rows)
    }

    inline fun <reified T : Any> render(items: Iterable<T>) {
        val props = T::class.declaredMemberProperties

        val columns = props.map {
            Column(
                key = it.name,
                label = it.name.convertToTitleCase(),
            )
        }

        val rows = items.mapIndexed { index, item ->
            Row(
                key = index.toString(),
                cells =
                    props.map { prop ->
                        Label().apply {
                            text = prop.get(item).toString()
                        }
                    },
            )
        }

        render(columns, rows)
    }
}

private fun Node.clear() {
    for (child in getChildren()) child.queueFree()
}
