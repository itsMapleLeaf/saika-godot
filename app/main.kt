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
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlinx.serialization.json.Json


private val sessionStore = FileStore<List<SessionInput>>(
    path = "user://sessions.json",
    json = Json {
        prettyPrint = true
        prettyPrintIndent = "\t"
    },
)

@Script
class Main : Node() {
    private val router = Router()
    private val routeContent by lazy { ensureNode<Control>("%RouteContent") }

    private val sessionInstances = mutableListOf<SessionInstance>()
    private val sessionButtonsContainer by lazy { ensureNode<Control>("%SessionButtons") }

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

        createSessions(sessionStore.load())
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
        createSessions(listOf(input))
    }

    private fun createSessions(sessionInputs: List<SessionInput>) {
        for (sessionInput in sessionInputs) {
            val sessionInstance = SessionInstance(sessionInput)
            sessionInstances.add(sessionInstance)
            router.show(sessionInstance.sessionRoute)
        }
    }

    private fun removeSession(sessionInstance: SessionInstance) {
        val index = sessionInstances.indexOf(sessionInstance)

        sessionInstance.sessionConnectionJob.cancel()
        sessionInstance.sessionTab.node.queueFree()
        sessionInstance.sessionPanel.queueFree()
        sessionInstances.remove(sessionInstance)

        router.show(
            if (sessionInstances.isEmpty()) {
                newSessionRoute
            } else {
                sessionInstances.getClamped(index).sessionRoute
            }
        )
    }

    private fun saveSessions() {
        sessionStore.save(sessionInstances.map { it.session.input })
    }

    private inner class SessionInstance(sessionInput: SessionInput) {
        val sessionTab = Tab.create().also { sessionTab ->
            sessionTab.title = sessionInput.slotName
            sessionTab.active = false
            sessionButtonsContainer.addChild(sessionTab.node)
        }

        val sessionPanel = SessionPanel.create().also { sessionPanel ->
            routeContent.addChild(sessionPanel)
        }

        val sessionRoute = route { isCurrent ->
            sessionTab.active = isCurrent
            sessionPanel.visible = isCurrent
        }

        val session = Session(sessionInput) { session ->
            sessionPanel.render(session)
        }

        val sessionConnectionJob = launch {
            session.startServerConnection()
        }

        init {
            sessionTab.activate.connectLambda {
                router.show(sessionRoute)
            }

            sessionTab.close.connectLambda {
                removeSession(this)
            }
        }
    }

}


private class FileStore<Data>(val path: String, val json: Json) {
    inline fun <reified D : Data> load(): D =
        json.decodeFromString(loadTextFromFile(path))

    inline fun <reified D : Data> save(data: D) {
        saveTextToFile(path, json.encodeToString(data))
    }
}
