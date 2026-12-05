package app.helpers

class Router {
    private var currentRoute: Route? = null

    fun show(newRoute: Route) {
        currentRoute?.render(false)
        currentRoute = newRoute
        newRoute.render(true)
    }

    fun isCurrent(route: Route) =
        route == currentRoute

    class Route(val render: RenderFn) {
        typealias RenderFn = (isCurrent: Boolean) -> Unit
    }
}

fun route(render: Router.Route.RenderFn) =
    Router.Route(render)
