package app

import app.components.Tab
import app.helpers.*
import app.session.NewSessionForm
import app.session.Session
import app.session.SessionInput
import app.session.SessionPanel
import godot.annotation.Script
import godot.api.CanvasItem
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

    private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }

    private val newSessionRoute by lazy {
        router.tabbedRoute(
            Tab(ensureNode<Control>("%NewSessionTab")),
            ensureNode<Control>("%NewSessionPanel"),
        )
    }


    override fun _ready() {
        newSessionForm.submit.connectLambda {
            handleSessionSubmit(it)
        }

        sessionStore.load().forEach(::createSession)
        router.show(newSessionRoute)
    }

    private fun Router.tabbedRoute(tab: Tab, panel: CanvasItem): Router.Route {
        val route = route { isCurrent ->
            tab.active = isCurrent
            panel.visible = isCurrent
        }

        tab.activate.connectLambda {
            show(route)
        }

        return route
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
        val instance = SessionInstance(input)

        instance.tab.close.connectLambda {
            removeSession(instance)
            saveSessions()
        }

        sessionInstances.add(instance)
        router.show(instance.route)
    }

    private fun removeSession(instance: SessionInstance) {
        val index = sessionInstances.indexOf(instance)
        if (index == -1) {
            GD.pushWarning("Attempt to remove instance that was not found in instances array")
            return
        }

        sessionInstances.removeAt(index)

        if (router.isCurrent(instance.route)) {
            router.show(
                if (sessionInstances.isEmpty()) {
                    newSessionRoute
                } else {
                    sessionInstances.getClamped(index).route
                }
            )
        }

        instance.dispose()
    }

    private fun saveSessions() {
        sessionStore.save(sessionInstances.map { it.session.input })
    }

    private inner class SessionInstance(
        input: SessionInput,
    ) {
        val tab: Tab = Tab.create().apply {
            title = input.slotName
            active = false

            sessionTabsContainer.addChild(node)
        }

        val panel = SessionPanel.create().also {
            sessionPanelsContainer.addChild(it)
        }

        val route = router.tabbedRoute(tab, panel)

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
