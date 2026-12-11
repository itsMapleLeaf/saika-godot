package app.session

import app.archipelago.Client
import app.archipelago.ConnectionStatus
import app.archipelago.IncomingCommand
import app.components.Table
import app.helpers.NodeListRenderer
import app.helpers.PackedSceneCompanion
import app.helpers.Router
import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Label
import godot.core.signal0
import godot.core.signal1
import godot.extension.connectLambda

@Script
class SessionPanel : Control() {
    companion object : PackedSceneCompanion<SessionPanel>("uid://dxtj8fr33ld78")

    val messageSubmitted by signal1<String>()
    val locationSent by signal1<Int>()
    val connectButtonPressed by signal0()

    private val router = Router()

    private val offlineState = router.route { isCurrent ->
        ensureNode<Control>("%OfflineState").visible = isCurrent
    }

    private val connectingState = router.route { isCurrent ->
        ensureNode<Control>("%ConnectingState").visible = isCurrent
    }

    private val onlineState = router.route { isCurrent ->
        ensureNode<Control>("%OnlineState").visible = isCurrent
    }

    private val chatMessageInput by lazy { ensureNode<ChatMessageInput>("%ChatMessageInput") }
    private val chatScrollContainer by lazy {
        ensureNode<BottomScrollContainer>("%ChatScrollContainer")
    }
    private val connectButton by lazy { ensureNode<Button>("%ConnectButton") }

    private val hintsTable by lazy { ensureNode<Table>("%Hints") }

    private data class ItemData(
        val id: Int,
        val name: String,
        val count: Int,
    )

    private val items by lazy {
        NodeListRenderer(
            ensureNode("%Items"),
            keyOf = ItemData::id,
            createNode = { Label() },
            updateNode = { item, node ->
                node.text = item.name
                if (item.count > 1) {
                    node.text += " (x${item.count})"
                }
            },
        )
    }

    private data class LocationData(
        val id: Int,
        val name: String,
        val checked: Boolean,
    )

    private val locations by lazy {
        NodeListRenderer(
            ensureNode("%Locations"),
            keyOf = LocationData::id,
            createNode = { location ->
                LocationButton.create().apply {
                    sent.connectLambda {
                        locationSent.emit(location.id)
                    }
                }
            },
            updateNode = { location, node ->
                node.label = location.name
                node.disabled = location.checked
            },
        )
    }

    private data class MessageData(
        val id: Int,
        val sender: String,
        val body: String,
        val richText: Boolean,
    )

    private val messages by lazy {
        NodeListRenderer(
            ensureNode("%Messages"),
            keyOf = MessageData::id,
            createNode = { ChatMessage.create() },
            updateNode = { message, node ->
                node.senderText = message.sender
                node.bodyText = message.body
                node.bbcodeEnabled = message.richText
            },
        )
    }

    override fun _ready() {
        chatMessageInput.submit.connectLambda { text ->
            messageSubmitted.emit(text)
        }

        connectButton.pressed.connectLambda {
            connectButtonPressed.emit()
        }
    }

    fun render(client: Client) {
        when (client.connectionStatus) {
            ConnectionStatus.Disconnected -> {
                router.show(offlineState)
            }

            ConnectionStatus.Connecting -> {
                router.show(connectingState)
            }

            ConnectionStatus.Connected -> {
                router.show(onlineState)

                renderItems(client)
                renderLocations(client)
                renderMessages(client)
                renderHints(client)
            }
        }
    }

    private fun renderItems(client: Client) {
        val itemCounts = mutableMapOf<IncomingCommand.NetworkItem, Int>()
        for (item in client.receivedItems) {
            itemCounts.compute(item) { _, count -> (count ?: 0) + 1 }
        }

        val itemDataList = itemCounts.map { (item, count) ->
            ItemData(
                id = item.itemId,
                name = client.getItemName(item.itemId),
                count = count,
            )
        }

        items.render(itemDataList.sortedBy { it.name.lowercase() })
    }

    private fun renderLocations(client: Client) {
        fun Set<Int>.mapToLocationData(checked: Boolean) = map { id ->
            LocationData(
                id = id,
                name = client.getLocationName(id),
                checked = checked,
            )
        }

        val missingLocationDataList = client.missingLocations.mapToLocationData(checked = false)

        val checkedLocationDataList = client.checkedLocations.mapToLocationData(checked = true)

        locations.render(
            (missingLocationDataList + checkedLocationDataList)
                .sortedBy { it.name.lowercase() }
                .sortedBy { it.checked },
        )
    }

    private fun renderMessages(client: Client) {
        val messageDataList =
            client.messages.mapIndexed { index, item ->
                val sender =
                    if (item.slot != null) {
                        listOfNotNull(
                                client.getSlotPlayerName(item.slot),
                                client.getSlotGameName(item.slot),
                            )
                            .joinToString(" · ")
                    } else {
                        "System"
                    }

                MessageData(
                    id = index,
                    sender = sender,
                    body = client.formatMessage(item),
                    richText = item.type != IncomingCommand.PrintJSONType.Chat,
                )
            }

        chatScrollContainer.followScroll {
            messages.render(messageDataList)
        }
    }

    private fun renderHints(client: Client) {
        val columns =
            listOf(
                Table.Column("Receiving Player"),
                Table.Column("Item"),
                Table.Column("Finding Player"),
                Table.Column("Location"),
                Table.Column("Status"),
            )

        val rows =
            client.hints.mapIndexed { index, hint ->
                val cellLabelTexts =
                    listOf(
                        client.getSlotPlayerName(hint.receivingPlayer),
                        client.getItemName(hint.item, hint.receivingPlayer),
                        client.getSlotPlayerName(hint.findingPlayer),
                        client.getLocationName(hint.location, hint.findingPlayer),
                        hint.status.displayName,
                    )

                Table.Row(
                    key = index.toString(),
                    cells = cellLabelTexts.map { Label().apply { text = it } },
                )
            }

        hintsTable.render(columns, rows)
    }
}
