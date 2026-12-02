package app

import app.components.NewServerButton
import app.components.ServerForm
import app.components.ServerTab
import app.helpers.*
import app.shared.loadSceneAs
import godot.annotation.Script
import godot.api.*
import godot.core.Key
import godot.extension.connectLambda
import kotlinx.serialization.json.Json


private const val SAVE_FILE_PATH = "user://servers.json"

@Script
class Main : Node() {
    val servers = mutableListOf<Server>()

    val serverListNode by lazy { ensureNode<Control>("%ServerList") }
    val firstServerForm by lazy { ensureNode<ServerForm>("%FirstServerForm") }
    val newServerButton by lazyNode<NewServerButton>("%NewServerButton")
    val sessionPanel by lazy { ensureNode<Control>("%SessionPanel") }

    val router = Router()
    val onboardingRoute = router.route { ensureNode("%OnboardingContent") }
    val mainRoute = router.route { sessionPanel }

    val serverListFoldableGroup = FoldableGroup()


    override fun _ready() {
        newServerButton.submit.connectLambda { submission ->
            handleServerFormSubmit(submission)
        }

        firstServerForm.submit.connectLambda { submission ->
            handleServerFormSubmit(submission)
        }

        load()
        render()
    }

    override fun _unhandledKeyInput(event: InputEvent) {
        if (event is InputEventKey && event.pressed && event.keycode == Key.F2) {
            render()
        }
    }


    fun render() {
        if (servers.isEmpty()) {
            onboardingRoute.show()
            return
        }

        mainRoute.show()

        val serverTabScene = loadSceneAs<ServerTab>("res://src/components/server_tab.tscn")
        serverListNode.mapToChildren(servers) { server ->
            serverTabScene.instantiate().also {
                it.render(server)
            }
        }
    }

    fun load() {
        withFileContent(SAVE_FILE_PATH) { content ->
            servers.clear()
            servers.addAll(
                Json.decodeFromString<List<Server>>(content)
            )
        }
    }

    fun save() {
        saveTextToFile(SAVE_FILE_PATH, Json.encodeToString(servers))
    }

    private fun handleServerFormSubmit(submission: ServerForm.Submission) {
        servers.add(
            Server(
                name = submission.alias,
                host = submission.host,
                port = submission.port,
                password = submission.password,
            )
        )
        save()
        render()
    }
}

class SessionPanel : Control()
