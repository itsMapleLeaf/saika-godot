package app

import app.helpers.ensureNode
import app.helpers.loadTextFromFile
import app.helpers.saveTextToFile
import app.session.NewSessionForm
import app.session.Session
import app.session.SessionInput
import app.session.SessionPanel
import godot.annotation.Script
import godot.api.Button
import godot.api.CanvasItem
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlinx.serialization.json.Json


private val sessionPanelScene = SessionPanel.loadScene()

private const val SESSIONS_FILE_PATH = "user://sessions.json"

@Script
class Main : Node() {
    private val router = Router()
    private val routeContent by lazy { ensureNode<Control>("%RouteContent") }

    private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }
    private val newSessionPanel by lazy { ensureNode<Control>("%NewSessionPanel") }
    private val newSessionButton by lazy { ensureNode<Button>("%NewSessionButton") }
    private val newSessionRoute by lazy { addSimpleRoute(newSessionButton, newSessionPanel) }

    private val sessions = mutableListOf<SessionInput>()
    private val sessionButtonsContainer by lazy { ensureNode<Control>("%SessionButtons") }
    private val sessionButtonPlaceholder by lazy { ensureNode<Button>("%SessionButton") }


    override fun _ready() {
        sessionButtonPlaceholder.hide()

        newSessionForm.submit.connectLambda { submission ->
            handleSessionSubmit(submission)
        }

        loadSessions()

        router.show(newSessionRoute)
    }

    private fun loadSessions() {
        val loadedSessions = Json.decodeFromString<List<SessionInput>>(
            loadTextFromFile(SESSIONS_FILE_PATH)
        )
        addSessions(*loadedSessions.toTypedArray())
    }

    private fun saveSessions() {
        saveTextToFile(
            SESSIONS_FILE_PATH,
            Json.encodeToString(sessions),
        )
    }

    fun handleSessionSubmit(submission: NewSessionForm.Submission) {
        val protocol = when (submission.host) {
            "localhost", "127.0.0.1", "::1" -> "ws"
            else -> "wss"
        }

        val input = SessionInput(
            serverUrl = "$protocol://${submission.host}:${submission.port}",
            gameName = submission.gameName,
            slotName = submission.slotName,
        )

        addSessions(input)
    }

    private fun addSessions(vararg sessionInputs: SessionInput) {
        for (input in sessionInputs) {
            val session = Session(
                input = input,
                panel = sessionPanelScene.instantiate().also { routeContent.addChild(it) }
            )

            val button = (sessionButtonPlaceholder.duplicate() as Button)
            button.text = input.slotName
            button.show()
            sessionButtonsContainer.addChild(button)

            val route = addSimpleRoute(button, session.panel)
            router.show(route)

            sessions.add(input)

            launch {
                session.startServerConnection()
            }
        }

        saveSessions()
    }

    fun render() {
        // TODO
    }

    fun update(block: () -> Unit) {
        block()
        render()
    }

    private fun addSimpleRoute(button: Button, content: CanvasItem): Router.Route {
        val route = router.addRoute { visible ->
            button.setPressedNoSignal(visible)
            content.visible = visible
        }

        button.pressed.connectLambda {
            router.show(route)
        }

        return route
    }

}
