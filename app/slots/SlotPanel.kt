package app.slots

import app.helpers.PackedSceneCompanion
import app.helpers.Router
import app.helpers.lazyEnsureNode
import app.helpers.staticNodeRouteAt
import godot.annotation.Script
import godot.api.Control

@Script
class SlotPanel : Control() {
	companion object : PackedSceneCompanion<SlotPanel>("uid://cl5ajmydp0uyp")

	val router = Router()

	val configRoute = router.staticNodeRouteAt("%Config")
	val connectingRoute = configRoute // router.staticNodeRouteAt("%Connecting")
	val dashboardRoute = router.staticNodeRouteAt("%Dashboard")

	val form by lazyEnsureNode<SlotForm>("%SlotForm")

	override fun _ready() {
		router.show(configRoute)
	}
}
