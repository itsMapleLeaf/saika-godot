package app.helpers

import godot.api.CanvasItem

class Router(
	private val getRoutes: () -> List<Route>,
) {
	private var currentRoute: Route? = null

	fun show(shownRoute: Route) {
		if (shownRoute == currentRoute) return
		currentRoute = shownRoute
		for (route in getRoutes()) {
			route.render(shownRoute == route)
		}
	}

	fun isCurrent(route: Route) = route == currentRoute

	fun interface Route {
		fun render(isCurrent: Boolean)
	}
}

fun CanvasItem.asRoute() =
	Router.Route { isCurrent ->
		visible = isCurrent
	}
