package app

import app.archipelago.Client
import app.components.Tab
import app.helpers.FileStore
import app.helpers.Router
import app.helpers.ensureNode
import app.session.NewSessionForm
import app.session.SessionPanel
import godot.annotation.Script
import godot.api.CanvasItem
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

@Script
class App : Node() {
	private val sessions = mutableListOf<Session>()

	private val sessionRoutes
		get() = sessions.map { it.route }

	private val routePanelsContainer by lazy { ensureNode<Control>("%RoutePanels") }
	private val sessionTabsContainer by lazy { ensureNode<Control>("%SessionTabs") }
	private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }

	private val newSessionRoute by lazy {
		tabbedRoute(
			Tab(ensureNode<Control>("%NewSessionTab")),
			ensureNode<Control>("%NewSessionPanel"),
		)
	}

	private val router =
		Router {
			listOf(newSessionRoute) + sessionRoutes
		}

	private val sessionFileStore =
		FileStore(
			path = "user://sessions.json",
			serializer = serializer<List<SessionInput>>(),
			json =
				Json {
					prettyPrint = true
					prettyPrintIndent = "\t"
				},
		)

	override fun _ready() {
		restoreSessions()

		newSessionForm.submit.connectLambda {
			handleSessionSubmit(it)
		}

		router.show(newSessionRoute)

		// note for logic feature later:
		// 'Universal Tracker' -- --connect localhost  --nogui --name Luna --list
	}

	private fun tabbedRoute(
		tab: Tab,
		panel: CanvasItem,
	): Router.Route {
		val route =
			Router.Route { isCurrent ->
				tab.active = isCurrent
				panel.visible = isCurrent
			}

		tab.activated.connectLambda {
			router.show(route)
		}

		return route
	}

	private fun handleSessionSubmit(submission: NewSessionForm.Submission) {
		val input =
			SessionInput(
				serverUrl = resolveServerUrl(submission.address),
				gameName = submission.gameName,
				slotName = submission.slotName,
			)

		addSession(input).let {
			it.connect()
			router.show(it.route)
		}

		saveSessions()
	}

	private fun resolveServerUrl(address: String): String {
		val simpleFormat =
			Regex("""(?:(?<protocol>wss)?://)?(?<host>[A-Za-z.]+)(?::(?<port>\d+))?""")

		val groups = simpleFormat.matchEntire(address)?.groups ?: return address

		val host = requireNotNull(groups["host"]?.value)
		val port = groups["port"]?.value ?: "38281"

		val protocol =
			groups["protocol"]
				?: (
					when (host) {
						"localhost",
						"127.0.0.1",
						"::1",
						-> "ws"

						else -> "wss"
					}
				)

		return "$protocol://$host:$port"
	}

	private fun addSession(input: SessionInput): Session {
		val session = Session(input)
		sessions.add(session)
		return session
	}

	private fun saveSessions() {
		sessionFileStore.save(
			sessions.map { it.input },
		)
	}

	private fun restoreSessions() {
		val inputs = sessionFileStore.load()
		for (input in inputs) {
			addSession(input)
		}
	}

	inner class Session(
		val input: SessionInput,
	) {
		val client =
			Client(
				serverUrl = input.serverUrl,
				gameName = input.gameName,
				slotName = input.slotName,
			)

		val tab =
			Tab.create().also { tab ->
				tab.title = input.slotName

				tab.closed.connectLambda {
					remove()
					saveSessions()
				}

				sessionTabsContainer.addChild(tab.node)
			}

		val panel =
			SessionPanel.create().also { panel ->
				panel.connectButtonPressed.connectLambda {
					launch { client.connect() }
				}

				panel.messageSubmitted.connectLambda {
					launch { client.say(it) }
				}

				panel.locationSent.connectLambda { locationId ->
					launch { client.checkLocation(locationId) }
				}

				panel.render(client)

				routePanelsContainer.addChild(panel)
			}

		val route = tabbedRoute(tab, panel)

		init {
			// ghetto signals
			client.onConnectionStatusChanged = { panel.render(client) }
			client.onCommand = { panel.render(client) }
		}

		fun connect() {
			launch { client.connect() }
		}

		fun remove() {
			val index = sessions.indexOf(this)
			if (index == -1) {
				GD.pushWarning("Attempt to remove instance that was not found in instances array")
				return
			}

			tab.node.queueFree()
			panel.queueFree()
			sessions.remove(this)

			launch {
				withContext(NonCancellable) { client.disconnect() }
			}

			if (router.isCurrent(route)) {
				router.show(
					sessions.getOrNull(index)?.route ?: newSessionRoute,
				)
			}
		}
	}
}

@Serializable
data class SessionInput(
	val serverUrl: String,
	val gameName: String,
	val slotName: String,
)
