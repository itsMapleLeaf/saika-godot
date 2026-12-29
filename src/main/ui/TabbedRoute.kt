package main.ui

import godot.api.CanvasItem
import godot.extension.connectLambda
import main.helpers.Router

data class TabbedRoute(
	val tab: Tab,
	val panel: CanvasItem,
) : Router.Route {
	override fun render(isCurrent: Boolean) {
		tab.active = isCurrent
		panel.visible = isCurrent
	}
}

fun Router.tabbedRoute(
	tab: Tab,
	panel: CanvasItem,
): TabbedRoute {
	val route = TabbedRoute(tab, panel)

	tab.activated.connectLambda {
		show(route)
	}

	return route
}
