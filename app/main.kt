package app

import app.Router.Route.RenderFn
import app.helpers.ensureNode
import app.session.NewSessionForm
import app.session.Session
import app.session.SessionPanel
import godot.annotation.Script
import godot.api.Button
import godot.api.CanvasItem
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda


private const val SAVE_FILE_PATH = "user://servers.json"

private val sessionPanelScene = SessionPanel.loadScene()

@Script
class Main : Node() {
    private val router = Router()
    private val routeContent by lazy { ensureNode<Control>("%RouteContent") }

    private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }
    private val newSessionPanel by lazy { ensureNode<Control>("%NewSessionPanel") }
    private val newSessionButton by lazy { ensureNode<Button>("%NewSessionButton") }
    private val newSessionRoute by lazy { addSimpleRoute(newSessionButton, newSessionPanel) }

    private val sessions = mutableListOf<Session>()
    private val sessionButtonsContainer by lazy { ensureNode<Control>("%SessionButtons") }
    private val sessionButtonPlaceholder by lazy { ensureNode<Button>("%SessionButton") }


    override fun _ready() {
        // prefill for debugging
        newSessionForm.hostField.inputText = "localhost"
        newSessionForm.portField.inputText = "38281"
        newSessionForm.gameField.inputText = "Minecraft Fabric"
        newSessionForm.slotField.inputText = "MapleCraft"

        sessionButtonPlaceholder.hide()

        newSessionForm.submit.connectLambda { submission ->
            handleSessionSubmit(submission)
        }

        router.show(newSessionRoute)
    }

    fun handleSessionSubmit(submission: NewSessionForm.Submission) {
        val protocol = when (submission.host) {
            "localhost", "127.0.0.1", "::1" -> "ws"
            else -> "wss"
        }

        val session = Session(
            serverUrl = "$protocol://${submission.host}:${submission.port}",
            gameName = submission.gameName,
            slotName = submission.slotName,
            panel = sessionPanelScene.instantiate().also { routeContent.addChild(it) }
        )

        val button = (sessionButtonPlaceholder.duplicate() as Button).also { button ->
            button.text = session.slotName
            button.show()
            sessionButtonsContainer.addChild(button)
        }

        val route = addSimpleRoute(button, session.panel)

        router.show(route)

        launch {
            session.startServerConnection()
        }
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


class Router {
    private val routes = mutableListOf<Route>()
    private var current: Route? = null

    fun addRoute(render: RenderFn): Route {
        return Route(render).also { routes.add(it) }
    }

    fun removeRoute(route: Route) {
        routes.remove(route)
    }

    fun show(route: Route) {
        current = route
        routes.forEach { it.render(it == route) }
    }

    data class Route(val render: RenderFn) {
        typealias RenderFn = (isCurrent: Boolean) -> Unit
    }
}
