package main.session

import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Label
import godot.core.Color
import godot.core.signal0
import godot.core.signal1
import godot.extension.connectLambda
import main.archipelago.ItemId
import main.archipelago.LocationId
import main.archipelago.v1.Client
import main.archipelago.v1.ConnectionStatus
import main.archipelago.v1.IncomingCommand
import main.helpers.NodeListRenderer
import main.helpers.PackedSceneCompanion
import main.helpers.Router
import main.helpers.ensureNode
import main.ui.Table

private val reachableHighlightColor = Color("#8ce09f")

private data class ItemData(
	val id: ItemId,
	val name: String,
	val count: Int,
)

private data class LocationData(
	val id: LocationId,
	val name: String,
	val status: LocationStatus,
)

private enum class LocationStatus {
	MissingAndReachable,
	MissingAndUnreachable,
	Checked,
}

private data class MessageData(
	val id: Int,
	val sender: String,
	val body: String,
	val richText: Boolean,
)

@Script
class SessionPanel : Control() {
	companion object : PackedSceneCompanion<SessionPanel>("uid://dxtj8fr33ld78")

	var onLocationSent: (LocationId) -> Unit = {}

	val messageSubmitted by signal1<String>()
	val connectButtonPressed by signal0()

	private val offlineState =
		Router.Route { isCurrent ->
			ensureNode<Control>("%OfflineState").visible = isCurrent
		}

	private val connectingState =
		Router.Route { isCurrent ->
			ensureNode<Control>("%ConnectingState").visible = isCurrent
		}

	private val onlineState =
		Router.Route { isCurrent ->
			ensureNode<Control>("%OnlineState").visible = isCurrent
		}

	private val router =
		Router {
			listOf(offlineState, connectingState, onlineState)
		}

	private val chatMessageInput by lazy {
		ensureNode<ChatMessageInput>("%ChatMessageInput")
	}
	private val chatScrollContainer by lazy {
		ensureNode<BottomScrollContainer>("%ChatScrollContainer")
	}
	private val connectButton by lazy { ensureNode<Button>("%ConnectButton") }

	private val hintsTable by lazy { ensureNode<Table>("%Hints") }

	private val items by lazy {
		NodeListRenderer(
			ensureNode("%Items"),
			keyOf = ItemData::id,
			createNode = { Label() },
			updateNode = { (val name, val count), node ->
				node.text = name
				if (count > 1) {
					node.text += " (x$count)"
				}
			},
		)
	}

	private val locations by lazy {
		NodeListRenderer(
			ensureNode("%Locations"),
			keyOf = LocationData::id,
			createNode = { location ->
				LocationButton.create().apply {
					sent.connectLambda {
						onLocationSent(location.id)
					}
				}
			},
			updateNode = { (val name, val status), node ->
				node.label = name

				node.disabled =
					status == LocationStatus.Checked

				node.buttonColor =
					if (status == LocationStatus.MissingAndReachable) {
						reachableHighlightColor
					} else {
						Color.white
					}
			},
		)
	}

	private val messages by lazy {
		NodeListRenderer(
			ensureNode("%Messages"),
			keyOf = MessageData::id,
			createNode = { ChatMessage.create() },
			updateNode = { (val sender, val body, val richText), node ->
				node.senderText = sender
				node.bodyText = body
				node.bbcodeEnabled = richText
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

		val itemDataList =
			itemCounts.map { [item, count] ->
				ItemData(
					id = item.itemId,
					name = client.getItemName(item.itemId),
					count = count,
				)
			}

		items.render(itemDataList.sortedBy { it.name.lowercase() })
	}

	private fun renderLocations(client: Client) {
		fun Set<LocationId>.mapToLocationData(
			getStatus: (locationId: LocationId) -> LocationStatus,
		) = map { id ->
			LocationData(
				id = id,
				name = client.getLocationName(id),
				status = getStatus(id),
			)
		}

		val missingLocationDataList =
			client.missingLocations.mapToLocationData { locationId ->
				if (client.isLocationReachable(locationId)) {
					LocationStatus.MissingAndReachable
				} else {
					LocationStatus.MissingAndUnreachable
				}
			}

		val checkedLocationDataList =
			client.checkedLocations.mapToLocationData { LocationStatus.Checked }

		locations.render(
			(missingLocationDataList + checkedLocationDataList)
				.sortedBy { it.name.lowercase() }
				.sortedBy { it.status.ordinal },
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
						).joinToString(" · ")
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

		@Suppress("DestructuringDeclaration")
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
