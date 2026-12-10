package app.session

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
    val locationSent by signal1<Session.Location>()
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

    private val items by lazy {
        NodeListRenderer(
            ensureNode("%Items"),
            keyOf = Session.Item::id,
            createNode = { Label() },
            updateNode = { item, node ->
                node.text = item.displayName
                if (item.count > 1) {
                    node.text += " (x${item.count})"
                }
            },
        )
    }

    private val locations by lazy {
        NodeListRenderer(
            ensureNode("%Locations"),
            keyOf = Session.Location::id,
            createNode = { location ->
                val button = LocationButton.create()
                button.sent.connectLambda {
                    locationSent.emit(location)
                }
                button
            },
            updateNode = { location, node ->
                node.label = location.displayName
                node.disabled = location.checked
            },
        )
    }

    private val messages by lazy {
        NodeListRenderer(
            ensureNode("%Messages"),
            keyOf = Session.Message::id,
            createNode = { ChatMessage.create() },
            updateNode = { message, node -> node.render(message) },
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

    fun connectSessionSignals(session: Session) {
        session.connectionStatusChanged.connectLambda {
            render(session)
        }

        session.stateChanged.connectLambda {
            render(session)
        }
    }

    fun render(session: Session) {
        when (session.connectionStatus) {
            SessionConnectionStatus.Offline -> {
                router.show(offlineState)
            }

            SessionConnectionStatus.Connecting -> {
                router.show(connectingState)
            }

            SessionConnectionStatus.Online -> {
                router.show(onlineState)
                items.render(
                    session.items.values.sortedBy {
                        it.displayName.lowercase()
                    },
                )

                locations.render(
                    session.locations.values
                        .sortedBy { it.displayName.lowercase() }
                        .sortedBy { it.checked },
                )

                chatScrollContainer.followScroll {
                    messages.render(session.messages)
                }
            }
        }
    }
}
