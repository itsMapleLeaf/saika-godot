package main.slots

import godot.annotation.Script
import godot.api.Control
import main.helpers.PackedSceneCompanion
import main.helpers.Router
import main.helpers.lazyEnsureNode
import main.helpers.staticNodeRouteAt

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
