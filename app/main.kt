package app

import app.helpers.*
import app.session.*
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlinx.serialization.json.Json


private val sessionPanelScene = SessionPanel.loadScene()

private const val SESSIONS_FILE_PATH = "user://sessions.json"

@Script
class Main : Node() {
    private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }
    private val newSessionPanel by lazy { ensureNode<Control>("%NewSessionPanel") }
    private val newSessionButton by lazy { ensureNode<Button>("%NewSessionButton") }

    private val sessions = mutableListOf<Session>()
    private val sessionPanel by lazy { ensureNode<SessionPanel>("%SessionPanel") }
    private val sessionButtonsContainer by lazy { ensureNode<Control>("%SessionButtons") }

    private val sessionJson = Json {
        prettyPrint = true
        prettyPrintIndent = "\t"
    }

    private var currentRoute: Route = Route.NewSession
    private val routeContent by lazy { ensureNode<Control>("%RouteContent") }

    private sealed class Route {
        object NewSession : Route()
        class Session(val session: app.session.Session) : Route()
    }

    override fun _ready() {
        newSessionButton.pressed.connectLambda {
            update { currentRoute = Route.NewSession }
        }

        newSessionForm.submit.connectLambda { submission ->
            handleSessionSubmit(submission)
        }

        update { createSessions(loadSessions()) }
        render()
    }

    private fun render() {
        val route = currentRoute

        newSessionButton.setPressedNoSignal(false)
        routeContent.getChildren().forEach { (it as? Control)?.hide() }

        when (route) {
            Route.NewSession -> {
                newSessionButton.setPressedNoSignal(true)
                newSessionPanel.show()
            }

            is Route.Session -> {
                sessionPanel.show()
                sessionPanel.render(route.session)
            }
        }

        sessionButtonsContainer.mapToChildren(sessions) { session ->
            val button = SessionButton.create()
            button.nameText = session.input.slotName
            button.active = (route as? Route.Session)?.session == session

            button.activate.connectLambda {
                update { currentRoute = Route.Session(session) }
            }

            button.close.connectLambda {
                update {
                    val sessionIndex = sessions.indexOf(session)
                    removeSession(session)
                    currentRoute = if (sessions.isEmpty()) {
                        Route.NewSession
                    } else {
                        Route.Session(sessions.getClamped(sessionIndex))
                    }
                }
            }

            button
        }
    }

    private fun update(block: () -> Unit) {
        block()
        render()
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

        update { createSession(input) }
    }

    private fun loadSessions() =
        sessionJson.decodeFromString<List<SessionInput>>(
            loadTextFromFile(SESSIONS_FILE_PATH)
        )

    private fun saveSessions() {
        saveTextToFile(
            SESSIONS_FILE_PATH,
            sessionJson.encodeToString(sessions.map { it.input }),
        )
    }

    private fun createSession(input: SessionInput) {
        createSessions(listOf(input))
    }

    private fun createSessions(sessionInputs: List<SessionInput>) {
        for (input in sessionInputs) {
            val panel = sessionPanelScene.instantiate()
            routeContent.addChild(panel)

            val session = Session(
                input = input,
                onUpdate = { render() }
            )

            sessions.add(session)

            launch {
                session.startServerConnection()
            }
        }

        saveSessions()
    }

    private fun removeSession(session: Session) {
        sessions.remove(session)
        saveSessions()
    }
}
