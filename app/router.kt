package app

class Router {
    private val routes = mutableListOf<Route>()
    private var current: Route? = null

    fun addRoute(route: Route): Route {
        routes.add(route)
        return route
    }

    fun addRoute(render: Route.RenderFn): Route =
        addRoute(Route(render))

    fun removeRoute(route: Route) {
        routes.remove(route)
    }

    fun show(route: Route) {
        current = route
        routes.forEach { it.render(it == route) }
    }

    class Route(val render: RenderFn) {
        typealias RenderFn = (isCurrent: Boolean) -> Unit
    }
}
