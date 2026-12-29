package main.session

import godot.api.Control
import godot.core.ConnectFlags
import godot.coroutines.godotCoroutine
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import main.archipelago.v1.Client
import main.helpers.JsonFileAccessStore
import main.helpers.Router
import main.ui.Tab
import main.ui.tabbedRoute

@Serializable
data class SessionInput(
	val serverUrl: String,
	val gameName: String,
	val slotName: String,
)

data class Session(
	val input: SessionInput,
	val tab: Tab,
	val panel: SessionPanel,
	val route: Router.Route,
	val client: Client,
) {
	fun connect() {
		godotCoroutine().launch {
			client.connect()
		}
	}
}

private val sessionFileStore =
	JsonFileAccessStore(
		path = "user://sessions.json",
		serializer = serializer<List<SessionInput>>(),
		json =
			Json {
				prettyPrint = true
				prettyPrintIndent = "\t"
			},
	)

class SessionManager(
	private val router: Router,
	private val sessionPanelsContainer: Control,
	private val sessionTabsContainer: Control,
	private val fallbackRoute: Router.Route,
) {
	private val sessions = mutableListOf<Session>()

	val routes
		get() = sessions.map { it.route }

	fun createSession(
		input: SessionInput,
		shouldConnectOnFirstActivation: Boolean = false,
	): Session {
		val client =
			Client(
				serverUrl = input.serverUrl,
				gameNameInput = input.gameName,
				slotName = input.slotName,
			)

		val tab = Tab.create()
		tab.title = input.slotName
		sessionTabsContainer.addChild(tab.node)

		val panel = SessionPanel.create()
		sessionPanelsContainer.addChild(panel)

		val route = router.tabbedRoute(tab, panel)

		val session = Session(input, tab, panel, route, client)
		sessions.add(session)

		if (shouldConnectOnFirstActivation) {
			tab.activated.connectLambda(ConnectFlags.ONE_SHOT) {
				session.connect()
			}
		}

		tab.closed.connectLambda {
			removeSession(session)
			saveSessions()
		}

		panel.connectButtonPressed.connectLambda {
			session.connect()
		}

		panel.messageSubmitted.connectLambda {
			client.say(it)
		}

		panel.onLocationSent = { locationId ->
			client.checkLocation(locationId)
		}

		panel.render(client)

		// ghetto signals
		client.onConnectionStatusChanged = { panel.render(client) }
		client.onCommand = { panel.render(client) }
		client.onReachableLocationsUpdated = { panel.render(client) }

		return session
	}

	fun removeSession(session: Session) {
		val index = sessions.indexOf(session)
		if (index == -1) {
			GD
				.pushWarning(
					"Attempt to remove instance that was not found in instances array",
				)
			return
		}

		session.tab.node.queueFree()
		session.panel.queueFree()
		sessions.remove(session)

		godotCoroutine().launch {
			withContext(NonCancellable) { session.client.disconnect() }
		}

		if (router.isCurrent(session.route)) {
			router.show(
				sessions.getOrNull(index)?.route ?: fallbackRoute,
			)
		}
	}

	fun saveSessions() {
		sessionFileStore.save(
			sessions.map { it.input },
		)
	}

	fun restoreSessions() {
		for (input in sessionFileStore.load().orEmpty()) {
			createSession(input, shouldConnectOnFirstActivation = true)
		}
	}
}
