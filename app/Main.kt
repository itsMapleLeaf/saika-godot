package app

import app.archipelago.OutgoingCommand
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
import godot.core.Error
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

private val sessionStore =
    FileStore(
        path = "user://sessions.json",
        serializer = serializer<List<SessionInput>>(),
        json =
            Json {
                prettyPrint = true
                prettyPrintIndent = "\t"
            },
    )

@Script
class Main : Node() {
    private val router = Router()
    private val routePanelsContainer by lazy { ensureNode<Control>("%RoutePanels") }

    private val sessionInstances = mutableListOf<SessionInstance>()
    private val sessionTabsContainer by lazy { ensureNode<Control>("%SessionTabs") }

    private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }

    private val newSessionRoute by lazy {
        tabbedRoute(
            Tab(ensureNode<Control>("%NewSessionTab")),
            ensureNode<Control>("%NewSessionPanel"),
        )
    }

    override fun _ready() {
        loadSessions()

        newSessionForm.submit.connectLambda {
            handleSessionSubmit(it)
        }

        router.show(newSessionRoute)
    }

    private fun tabbedRoute(tab: Tab, panel: CanvasItem): Router.Route {
        val route = router.route { isCurrent ->
            tab.active = isCurrent
            panel.visible = isCurrent
        }

        tab.activate.connectLambda {
            router.show(route)
        }

        return route
    }

    private fun handleSessionSubmit(submission: NewSessionForm.Submission) {
        val protocol =
            when (submission.host) {
                "localhost",
                "127.0.0.1",
                "::1" -> "ws"
                else -> "wss"
            }

        val input =
            SessionInput(
                serverUrl = "$protocol://${submission.host}:${submission.port}",
                gameName = submission.gameName,
                slotName = submission.slotName,
            )

        createSession(input).connect()
        saveSessions()
    }

    private fun createSession(input: SessionInput): SessionInstance {
        val instance = SessionInstance(input)

        instance.tab.close.connectLambda {
            removeSession(instance)
            saveSessions()
        }

        sessionInstances.add(instance)
        router.show(instance.route)

        return instance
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
                },
            )
        }

        instance.dispose()
    }

    private fun loadSessions() {
        try {
            for (input in sessionStore.load()) {
                createSession(input)
            }
        } catch (ex: Exception) {
            if (!ex.isFileAccessExceptionOf(Error.FILE_NOT_FOUND)) {
                GD.printErr("Failed to load sessions: ", ex)
            }
        }
    }

    private fun saveSessions() {
        sessionStore.save(sessionInstances.map { it.input })
    }

    private inner class SessionInstance(val input: SessionInput) {
        private val session =
            Session(input).also { session ->
                addChild(session)
            }

        val tab: Tab =
            Tab.create().also { tab ->
                tab.title = input.slotName
                tab.active = false

                sessionTabsContainer.addChild(tab.node)
            }

        val panel =
            SessionPanel.create().also { panel ->
                panel.connectSessionSignals(session)

                panel.messageSubmitted.connectLambda {
                    session.sendMessage(it)
                }

                panel.locationSent.connectLambda { location ->
                    session.client.send(
                        OutgoingCommand.LocationChecks(location.id),
                    )
                }

                panel.connectButtonPressed.connectLambda {
                    session.connect()
                }

                routePanelsContainer.addChild(panel)

                panel.render(session)
            }

        val route = tabbedRoute(tab, panel)

        fun connect() {
            session.client.connect()
        }

        fun dispose() {
            tab.node.queueFree()
            panel.queueFree()
            session.queueFree()
        }
    }
}
