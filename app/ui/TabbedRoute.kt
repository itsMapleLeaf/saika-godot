package app.ui

import app.components.Tab
import app.helpers.Router
import godot.api.CanvasItem
import godot.extension.connectLambda

fun Router.tabbedRoute(
	tab: Tab,
	panel: CanvasItem,
): Router.Route {
	val route =
		Router.Route { isCurrent ->
			tab.active = isCurrent
			panel.visible = isCurrent
		}

	tab.activated.connectLambda {
		show(route)
	}

	return route
}
