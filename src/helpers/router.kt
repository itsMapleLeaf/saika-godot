package app.helpers

import godot.api.CanvasItem

class Router {
    private val routes = mutableSetOf<Route>()

    fun route(lazyNode: () -> CanvasItem): Route {
        val route = Route(lazyNode)
        routes.add(route)
        return route
    }

    fun route(node: CanvasItem): Route =
        route { node }

    inner class Route(private val lazyNode: () -> CanvasItem) {
        fun show() {
            routes.forEach { it.lazyNode().hide() }
            lazyNode().show()
        }
    }
}
