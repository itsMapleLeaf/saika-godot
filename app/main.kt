package app

import app.components.Tab
import app.helpers.*
import app.session.NewSessionForm
import app.session.Session
import app.session.SessionInput
import app.session.SessionPanel
import godot.annotation.Script
import godot.api.Control
import godot.api.Node
import godot.coroutines.godotCoroutine
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer


private val sessionStore = FileStore(
    path = "user://sessions.json",
    serializer = serializer<List<SessionInput>>(),
    json = Json {
        prettyPrint = true
        prettyPrintIndent = "\t"
    },
)

@Script
class Main : Node() {
    private val router = Router()
    private val sessionPanelsContainer by lazy { ensureNode<Control>("%RouteContent") }

    private val sessionInstances = mutableListOf<SessionInstance>()
    private val sessionTabsContainer by lazy { ensureNode<Control>("%SessionButtons") }

    private val newSessionTab by lazy { Tab(ensureNode<Control>("%NewSessionTab")) }
    private val newSessionPanel by lazy { ensureNode<Control>("%NewSessionPanel") }
    private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }

    private val newSessionRoute = route { isCurrent ->
        newSessionTab.active = isCurrent
        newSessionPanel.visible = isCurrent
    }


    override fun _ready() {
        newSessionTab.activate.connectLambda {
            router.show(newSessionRoute)
        }

        newSessionForm.submit.connectLambda {
            handleSessionSubmit(it)
        }

        sessionStore.load().forEach(::createSession)
        router.show(newSessionRoute)
    }

    private fun handleSessionSubmit(submission: NewSessionForm.Submission) {
        val protocol = when (submission.host) {
            "localhost", "127.0.0.1", "::1" -> "ws"
            else -> "wss"
        }

        val input = SessionInput(
            serverUrl = "$protocol://${submission.host}:${submission.port}",
            gameName = submission.gameName,
            slotName = submission.slotName,
        )

        createSession(input)
        saveSessions()
    }

    private fun createSession(input: SessionInput) {
        val instance = SessionInstance(
            input = input,
            tabContainer = sessionTabsContainer,
            panelContainer = sessionPanelsContainer,
            onShow = {
                router.show(it.route)
            },
            onClose = {
                removeSession(it)
                saveSessions()
            },
        )

        sessionInstances.add(instance)
        router.show(instance.route)
    }

    private fun removeSession(instance: SessionInstance) {
        val index = sessionInstances.indexOf(instance)
        if (index == -1) {
            GD.pushWarning("Attempt to remove instance that was not found in instances array")
            return
        }

        router.show(
            if (sessionInstances.isEmpty()) {
                newSessionRoute
            } else {
                sessionInstances.getClamped(index).route
            }
        )

        instance.dispose()
        sessionInstances.removeAt(index)
    }

    private fun saveSessions() {
        sessionStore.save(sessionInstances.map { it.session.input })
    }

    private class SessionInstance(
        input: SessionInput,
        tabContainer: Node,
        panelContainer: Node,
        onShow: (SessionInstance) -> Unit,
        onClose: (SessionInstance) -> Unit,
    ) {
        val tab: Tab = Tab.create().apply {
            title = input.slotName
            active = false

            activate.connectLambda {
                onShow(this@SessionInstance)
            }

            close.connectLambda {
                onClose(this@SessionInstance)
            }

            tabContainer.addChild(node)
        }

        val panel = SessionPanel.create().also {
            panelContainer.addChild(it)
        }

        val route = route { isCurrent ->
            tab.active = isCurrent
            panel.visible = isCurrent
        }

        val session = Session(input) { session ->
            panel.render(session)
        }

        val connectionJob = godotCoroutine().launch {
            session.startServerConnection()
        }

        fun dispose() {
            tab.node.queueFree()
            panel.queueFree()
            connectionJob.cancel()
        }
    }
}
