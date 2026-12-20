package app

import app.archipelago.IncomingCommand
import app.archipelago.ItemsHandling
import app.archipelago.OutgoingCommand
import app.archipelago.connectToArchipelagoServer
import app.helpers.asGroupOf
import app.helpers.ensureNode
import app.servers.ServerConfig
import app.servers.ServerForm
import app.slots.SlotConfig
import app.slots.SlotTabGroup
import godot.annotation.Script
import godot.api.Control
import godot.coroutines.launch
import godot.global.GD
import kotlinx.coroutines.CompletableDeferred

@Script
class App : Control() {
	override fun _ready() {
		val context =
			AppContext(
				serverNavItemGroup = ensureNode<Control>("%Servers").asGroupOf<SlotTabGroup>(),
				routePanelGroup = ensureNode<Control>("%RouteContent").asGroupOf<Control>(),
			)

		ensureNode<ServerForm>("%ServerForm").onSubmit = { data ->
			val config =
				ServerConfig(
					address = data.address,
					password = data.password,
					alias = data.alias,
					slots = listOf(),
				)

			val deferred = CompletableDeferred<String>()

			launch {
				connectToArchipelagoServer(config.address) { connection ->
					connection.onCommand = { command ->
						when (command) {
							is IncomingCommand.RoomInfo -> {
								val server = context.addServer(config)
								val slot = server.addSlot(SlotConfig())

								slot.panel.form.gameOptions = command.games

								slot.onSubmitSlotInfo = {
									connection.send(
										OutgoingCommand.Connect(
											name = slot.config.name,
											game = slot.config.game,
											itemsHandling = ItemsHandling.All,
										),
									)
								}

								context.router.show(slot.route)
								context.saveSession()

								deferred.complete("")
							}

							else -> {
								GD.print(command)
							}
						}
					}
				}
			}.invokeOnCompletion { ex ->
				GD.pushWarning("Connection closed; error: $ex")
				deferred.complete("Couldn't connect. Make sure the server address is right, then try again.")
			}

			deferred.await()
		}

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
}
