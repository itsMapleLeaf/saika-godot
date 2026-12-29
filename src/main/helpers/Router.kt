package main.helpers

import godot.api.CanvasItem
import godot.api.Node

class Router(
	private val dynamicRoutes: () -> List<Route> = { listOf() },
) {
	private val staticRoutes = mutableListOf<Route>()
	private var currentRoute: Route? = null

	fun staticRoute(route: Route): Route {
		staticRoutes.add(route)
		return route
	}

	fun show(shownRoute: Route) {
		if (shownRoute == currentRoute) return

		currentRoute = shownRoute

		val allRoutes = staticRoutes + dynamicRoutes()
		for (route in allRoutes) {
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

fun Node.nodeRouteAt(nodePath: String) =
	Router.Route { isCurrent ->
		ensureNode<CanvasItem>(nodePath).visible = isCurrent
	}

context(node: Node)
fun Router.staticNodeRouteAt(nodePath: String) =
	staticRoute(node.nodeRouteAt(nodePath))
