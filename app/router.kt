package app

class Router {
    private val routes = mutableListOf<Route>()
    private var current: Route? = null

    fun addRoute(render: Route.RenderFn): Route {
        return Route(render).also { routes.add(it) }
    }

    fun removeRoute(route: Route) {
        routes.remove(route)
    }

    fun show(route: Route) {
        current = route
        routes.forEach { it.render(it == route) }
    }

    data class Route(val render: RenderFn) {
        typealias RenderFn = (isCurrent: Boolean) -> Unit
    }
}
