package app

import app.components.Tab
import app.helpers.Router
import app.helpers.ensureNode
import app.session.NewSessionForm
import app.session.SessionInput
import app.session.SessionManager
import app.ui.tabbedRoute
import godot.annotation.Script
import godot.api.Control
import godot.api.Node
import godot.coroutines.launch
import godot.extension.connectLambda

@Script
class App : Node() {
	private val sessionManager by lazy {
		SessionManager(
			router = router,
			fallbackRoute = newSessionRoute,
			sessionPanelsContainer = ensureNode<Control>("%RoutePanels"),
			sessionTabsContainer = ensureNode<Control>("%SessionTabs"),
		)
	}

	private val newSessionForm by lazy { ensureNode<NewSessionForm>("%NewSessionForm") }

	private val newSessionRoute by lazy {
		router.tabbedRoute(
			Tab(ensureNode<Control>("%NewSessionTab")),
			ensureNode<Control>("%NewSessionPanel"),
		)
	}

	private val router: Router =
		Router {
			listOf(newSessionRoute) + sessionManager.routes
		}

	override fun _ready() {
		sessionManager.restoreSessions()

		newSessionForm.submit.connectLambda {
			handleSessionSubmit(it)
		}

		router.show(newSessionRoute)

		// note for logic feature later:
		// 'Universal Tracker' -- --connect localhost  --nogui --name Luna --list
	}

	private fun handleSessionSubmit(submission: NewSessionForm.Submission) {
		val input =
			SessionInput(
				serverUrl = resolveServerUrl(submission.address),
				gameName = submission.gameName,
				slotName = submission.slotName,
			)

		sessionManager.createSession(input).let {
			launch { it.connect() }
			router.show(it.route)
		}

		sessionManager.saveSessions()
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
}
