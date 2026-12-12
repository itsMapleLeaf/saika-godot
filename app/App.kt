package app

import app.components.Tab
import app.helpers.FileStore
import app.helpers.Router
import app.helpers.ensureNode
import app.helpers.nodeGroupOf
import app.session.NewSessionForm
import app.session.Session
import app.session.SessionInput
import godot.annotation.Script
import godot.api.CanvasItem
import godot.api.Control
import godot.api.Node
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

private val fileStore =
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
class App : Node() {
	private val router = Router()

	private val sessions = nodeGroupOf<Session>()
	private val sessionRoutes = mutableMapOf<Session, Router.Route>()

	private val routePanelsContainer by lazy { ensureNode<Control>("%RoutePanels") }
	private val sessionTabsContainer by lazy { ensureNode<Control>("%SessionTabs") }
	private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }

	private val newSessionRoute by lazy {
		router.tabbedRoute(
			Tab(ensureNode<Control>("%NewSessionTab")),
			ensureNode<Control>("%NewSessionPanel"),
		)
	}

	override fun _ready() {
		restoreSessions()

		newSessionForm.submit.connectLambda {
			handleSessionSubmit(it)
		}

		router.show(newSessionRoute)
	}

	private fun handleSessionSubmit(submission: NewSessionForm.Submission) {
		val input =
			SessionInput(
				serverUrl = resolveServerUrl(submission.address),
				gameName = submission.gameName,
				slotName = submission.slotName,
			)

		createSession(input).connect()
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

	private fun createSession(input: SessionInput): Session {
		val session = Session(input)
		sessions.add(session)

		routePanelsContainer.addChild(session.panel)
		sessionTabsContainer.addChild(session.tab.node)

		session.tab.closed.connectLambda {
			removeSession(session)
			saveSessions()
		}

		val route = router.tabbedRoute(session.tab, session.panel)
		sessionRoutes[session] = route

		return session
	}

	private fun removeSession(session: Session) {
		val index = session.getIndex()
		if (index == -1) {
			GD.pushWarning("Attempt to remove instance that was not found in instances array")
			return
		}

		val route = requireNotNull(sessionRoutes[session])

		if (router.isCurrent(route)) {
			router.show(
				if (sessions.isEmpty()) {
					newSessionRoute
				} else {
					val nextRouteIndex =
						if (index == sessions.childCount - 1) {
							index - 1
						} else {
							index + 1
						}
					requireNotNull(sessionRoutes[sessions[nextRouteIndex]])
				},
			)
		}

		router.remove(route)
		sessionRoutes.remove(session)
		session.destroy()
	}

	private fun saveSessions() {
		fileStore.save(
			sessions.children.map { node -> (node as Session).input },
		)
	}

	private fun restoreSessions() {
		val inputs = fileStore.load()
		for (input in inputs) {
			createSession(input)
		}
	}

	private fun Session.show() {
		router.show(requireNotNull(sessionRoutes[this]))
	}
}

fun Router.tabbedRoute(
	tab: Tab,
	panel: CanvasItem,
): Router.Route {
	val route =
		route { isCurrent ->
			tab.active = isCurrent
			panel.visible = isCurrent
		}

	tab.activated.connectLambda {
		show(route)
	}

	return route
}
