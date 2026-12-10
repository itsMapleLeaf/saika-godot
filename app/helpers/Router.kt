package app.helpers

class Router {
    private val routes = mutableListOf<Route>()
    private var currentRoute: Route? = null

    fun route(route: Route): Route {
        routes.add(route)

        // if there's a route showing, hide this route to ensure it
        // doesn't overshadow the current one
        if (currentRoute != null) {
            route.renderHidden()
        }

        return route
    }

    fun show(newRoute: Route) {
        val currentRoute = this.currentRoute

        if (currentRoute == null) {
            // if we don't have a route yet, this is the first show() call,
            // so we should ensure all other routes are initially hidden
            for (route in routes) {
                route.renderHidden()
            }
        } else {
            currentRoute.renderHidden()
        }

        this.currentRoute = newRoute
        newRoute.renderVisible()
    }

    fun isCurrent(route: Route) = route == currentRoute

    fun interface Route {
        fun render(isCurrent: Boolean)

        fun renderHidden() = render(isCurrent = false)

        fun renderVisible() = render(isCurrent = true)
    }
}
