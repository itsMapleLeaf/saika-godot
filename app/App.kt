package app

import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.LineEdit
import godot.extension.connectLambda
import kotlin.random.Random

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				navItemGroup = ensureNode<Control>("%Servers"),
				routePanelGroup = ensureNode<Control>("%RouteContent"),
			)

		ensureNode<Control>("%ServerForm")
			.ensureNode<Button>("SubmitButton")
			.pressed
			.connectLambda { submitServer(context) }

		with(context) {
			val newServerRoute =
				mainRoute(
					button = ensureNode("%NewServerButton"),
					content = ensureNode("%NewServer"),
				)

			mainRoute(
				button = ensureNode("%SettingsButton"),
				content = ensureNode("%Settings"),
			)

			restoreSession()
			router.show(newServerRoute)
		}
	}

	private fun submitServer(context: AppContext) {
		fun getFieldText(name: String) =
			ensureNode<Control>("%ServerForm")
				.ensureNode<LineEdit>("$name/LineEdit")
				.text
				.trim()

		val address = getFieldText("AddressField").ifEmpty { "localhost" }
		val password = getFieldText("PasswordField")
		val alias = getFieldText("AliasField").ifEmpty { "Server ${Random.nextInt(100, 999)}" }

		val config =
			AppServerConfig(
				address = address,
				password = password,
				alias = alias,
			)

		with(context) {
			val server = AppServer.create(config)
			val slot = AppSlot.create(server)
			router.show(slot.route)
			saveSession()
		}
	}
}
