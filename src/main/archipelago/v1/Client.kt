package main.archipelago.v1

import godot.annotation.Script
import godot.coroutines.GodotDispatchers
import godot.coroutines.godotCoroutine
import godot.coroutines.threadSafe
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.future.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.decodeFromJsonElement
import main.archipelago.GameName
import main.archipelago.HintStatus
import main.archipelago.ItemId
import main.archipelago.ItemsHandling
import main.archipelago.JSONMessagePart
import main.archipelago.LocationId
import main.archipelago.SlotNumber
import main.archipelago.TeamNumber
import main.archipelago.asSlotNumber
import main.archipelago.parseItemId
import main.archipelago.parseLocationId
import main.helpers.invert
import main.helpers.withDeferSuspending
import java.nio.file.Files
import kotlin.collections.iterator

@Script
class Client(
	val serverUrl: String,
	val slotName: String,
	gameNameInput: String,
) {
	var onConnectionStatusChanged: (status: ConnectionStatus) -> Unit = {}
	var onCommand: (command: IncomingCommand) -> Unit = {}
	var onReachableLocationsUpdated: () -> Unit = {}

	val gameName = GameName(gameNameInput)

	var games = emptyList<GameName>()
	var dataPackageChecksums = emptyMap<GameName, String>()
	var locationCheckPoints = -1
	var hintCost = -1
	var seedName: String? = null
	var permissions = emptyMap<String, Int>()

	var team: TeamNumber? = null
	var slot: SlotNumber? = null
	val missingLocations = mutableSetOf<LocationId>()
	val checkedLocations = mutableSetOf<LocationId>()
	var hintPoints = 0
	var players = emptyList<IncomingCommand.NetworkPlayer>()
	var slotInfo = emptyMap<SlotNumber, IncomingCommand.NetworkSlot>()

	val receivedItems = mutableListOf<IncomingCommand.NetworkItem>()
	val messages = mutableListOf<IncomingCommand.PrintJSON>()
	val hints = mutableListOf<Hint>()

	val dataPackages = mutableMapOf<GameName, GameDataPackage>()

	var reachableLocationNames = emptySet<String>()
		set(value) {
			field = value
			onReachableLocationsUpdated()
		}

	private var logicTask: Job? = null
	private val trackerProcessMutex = Mutex()

	var connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected
		set(value) {
			field = value
			onConnectionStatusChanged(value)
		}

	private var socket: DefaultClientWebSocketSession? = null

	private val socketJson =
		Json {
			namingStrategy = JsonNamingStrategy.SnakeCase
			ignoreUnknownKeys = true
			classDiscriminator = "cmd"
			encodeDefaults = true

			@OptIn(ExperimentalSerializationApi::class)
			classDiscriminatorMode =
				ClassDiscriminatorMode.POLYMORPHIC
		}

	suspend fun connect() {
		val client =
			HttpClient(CIO) {
				install(WebSockets.Plugin) {
					pingIntervalMillis = 10_000
					contentConverter =
						KotlinxWebsocketSerializationConverter(socketJson)

					extensions {
						install(WebSocketDeflateExtension.Companion)
					}
				}

				install(HttpTimeout) {
					connectTimeoutMillis = 1_000
					requestTimeoutMillis = 1_000
				}
			}

		client.use {
			connectionStatus = ConnectionStatus.Connecting

			try {
				client.webSocket(serverUrl) {
					try {
						this@Client.socket = this
						receiveCommands(this)
					} finally {
						this@Client.socket = null
					}
				}
			} catch (_: CancellationException) {
				GD.print("Cancelled")
				return
			} catch (ex: Exception) {
				GD.printErr("Failed to connect: $ex")
				return
			} finally {
				connectionStatus = ConnectionStatus.Disconnected
			}
		}
	}

	fun disconnect() {
		runBlocking {
			withContext(NonCancellable) {
				socket?.close()
			}
		}
	}

	fun send(vararg commands: OutgoingCommand) {
		val socket = requireNotNull(this.socket) { "Not connected" }
		runBlocking {
			socket.sendSerialized(commands.toList())
		}
	}

	fun getLocationNameOrNull(
		locationId: LocationId,
		gameName: GameName = this.gameName,
	) = dataPackages[gameName]?.locationNamesById?.get(locationId)

	fun getLocationName(
		locationId: LocationId,
		gameName: GameName = this.gameName,
	) = getLocationNameOrNull(locationId, gameName)
		?: "Location $locationId"

	fun getLocationName(
		locationId: LocationId,
		playerSlot: SlotNumber,
	): String {
		val defaultName = "Location $locationId"
		val playerSlotInfo = slotInfo[playerSlot] ?: return defaultName
		return dataPackages[playerSlotInfo.game]?.locationNamesById[locationId]
			?: defaultName
	}

	fun isLocationReachable(locationId: LocationId): Boolean {
		val locationName = getLocationName(locationId)
		return locationName in reachableLocationNames
	}

	fun getItemName(
		itemId: ItemId,
		gameName: GameName = this.gameName,
	) = dataPackages[gameName]?.itemNamesById?.get(itemId) ?: "Item $itemId"

	fun getItemName(
		itemId: ItemId,
		playerSlot: SlotNumber,
	): String {
		val defaultName = "Item $itemId"
		val playerSlotInfo = slotInfo[playerSlot] ?: return defaultName
		return dataPackages[playerSlotInfo.game]?.itemNamesById[itemId]
			?: defaultName
	}

	fun getSlotPlayerName(slot: SlotNumber): String =
		slotInfo[slot]?.name
			?: "Player $slot"

	fun getSlotGameName(slot: SlotNumber): String =
		slotInfo[slot]?.game?.string
			?: "Game for Player $slot"

	fun say(messageText: String) {
		send(OutgoingCommand.Say(messageText))
	}

	fun checkLocations(locationIds: List<LocationId>) {
		send(OutgoingCommand.LocationChecks(locationIds))
	}

	fun checkLocation(locationId: LocationId) {
		checkLocations(listOf(locationId))
	}

	fun formatMessage(message: IncomingCommand.PrintJSON): String =
		message.data.joinToString("") { part ->
			when (part.type) {
				JSONMessagePart.Type.Color -> {
					formatColorPartAsBBCode(part)
				}

				JSONMessagePart.Type.PlayerId -> {
					val slot =
						part.player?.asSlotNumber()
							?: return@joinToString "Player ${part.text}"

					getSlotPlayerName(slot)
				}

				JSONMessagePart.Type.ItemId -> {
					val defaultName = "Item ${part.text}"

					val itemId =
						part.text.parseItemId()
							?: return@joinToString defaultName

					val slot =
						part.player?.asSlotNumber()
							?: return@joinToString defaultName

					getItemName(itemId, slot)
				}

				JSONMessagePart.Type.LocationId -> {
					val defaultName = "Location ${part.text}"

					val locationId =
						part.text.parseLocationId()
							?: return@joinToString defaultName

					val slot =
						part.player?.asSlotNumber()
							?: return@joinToString defaultName

					getLocationName(locationId, slot)
				}

				JSONMessagePart.Type.HintStatus -> {
					part.text // TODO: assign a color for hint status
				}

				else -> {
					part.text
				}
			}
		}

	fun formatColorPartAsBBCode(part: JSONMessagePart) =
		when (part.color) {
			null -> part.text
			JSONMessagePart.Color.Bold -> "[b]${part.text}[/b]"
			JSONMessagePart.Color.Underline -> "[u]${part.text}[/u]"
			else -> formatActualColorPartAsBBCode(part, part.color)
		}

	fun formatActualColorPartAsBBCode(
		part: JSONMessagePart,
		color: JSONMessagePart.Color,
	) = when (val bg = color.fromBackgroundColor) {
		null -> "[color=$color]${part.text}[/color]"
		else -> "[bgcolor=$bg]${part.text}[/bgcolor]"
	}

	private suspend fun receiveCommands(socket: DefaultClientWebSocketSession) {
		while (true) {
			val commands =
				try {
					socket.receiveDeserialized<List<IncomingCommand>>()
				} catch (ex: SerializationException) {
					GD.printErr("Failed to deserialize commands: $ex")
					continue
				} catch (ex: WebsocketDeserializeException) {
					GD.printErr("Failed to deserialize commands: $ex")
					continue
				} catch (_: ClosedReceiveChannelException) {
					GD.printErr("Connection lost")
					break
				} catch (_: CancellationException) {
					GD.print("Cancelled")
					break
				}

			for (command in commands) {
				if (command !is IncomingCommand.DataPackage) {
					GD.print("[$slotName] $command\n")
				}

				try {
					handleCommand(command)
					onCommand(command)
				} catch (_: CancellationException) {
					GD.print("Cancelled")
					break
				} catch (ex: Exception) {
					GD.printErr("Error while handling command: $ex")
					GD.printErr("Command: $command")
				}
			}
		}
	}

	private fun handleCommand(command: IncomingCommand) {
		when (command) {
			is IncomingCommand.RoomInfo -> {
				games = command.games
				dataPackageChecksums = command.datapackageChecksums
				locationCheckPoints = command.locationCheckPoints
				hintCost = command.hintCost
				seedName = command.seedName
				permissions = command.permissions

				send(
					OutgoingCommand.Connect(
						game = gameName,
						name = slotName,
						itemsHandling = ItemsHandling.All,
						uuid = getArchipelagoCachedPlayerId(),
					),
				)
			}

			is IncomingCommand.Connected -> {
				connectionStatus = ConnectionStatus.Connected

				team = command.team
				slot = command.slot
				missingLocations.addAll(command.missingLocations)
				checkedLocations.addAll(command.checkedLocations)
				hintPoints = command.hintPoints
				players = command.players
				slotInfo = command.slotInfo

				refreshReachableLocations()

				val readHintsKey = "_read_hints_${command.team}_${command.slot}"

				val keys =
					listOf(
						readHintsKey,
						"_read_item_name_groups_$gameName",
						"_read_location_name_groups_$gameName",
					)

				send(
					OutgoingCommand.Get(keys),
					OutgoingCommand.SetNotify(listOf(readHintsKey)),
					OutgoingCommand.GetDataPackage(games),
				)
			}

			is IncomingCommand.ConnectionRefused -> {
				// TODO: we need some sort of disconnected state,
				// but that doesn't make sense at the moment
			}

			is IncomingCommand.DataPackage -> {
				for ([gameName, incomingGameData] in command.games) {
					with(dataPackages.getOrPut(gameName) { GameDataPackage() }) {
						itemNamesById.putAll(
							incomingGameData.itemNameToId.invert(),
						)
						locationNamesById.putAll(
							incomingGameData.locationNameToId.invert(),
						)
					}
				}
			}

			is IncomingCommand.ReceivedItems -> {
				receivedItems.addAll(command.items)
			}

			is IncomingCommand.PrintJSON -> {
				messages.add(command)
			}

			is IncomingCommand.RoomUpdate -> {
				val checkedLocationSet = command.checkedLocations.toSet()
				missingLocations.removeAll(checkedLocationSet)
				checkedLocations.addAll(checkedLocationSet)
				refreshReachableLocations()
			}

			is IncomingCommand.Retrieved -> {
				val hintsKey = "_read_hints_${team}_$slot"

				val hintArrayElement =
					command.keys[hintsKey] ?: return GD.pushWarning(
						"hints not found at key $hintsKey; all keys: ${command.keys.keys}",
					)

				val receivedHints =
					socketJson.decodeFromJsonElement<List<Hint>>(hintArrayElement)
				hints.addAll(receivedHints)
			}

			is IncomingCommand.InvalidPacket -> {
				GD.printErr("Invalid packet: ${command.text}")
			}

			else -> {}
		}
	}

	private fun refreshReachableLocations() {
		logicTask?.cancel()

		logicTask =
			godotCoroutine(GodotDispatchers.ThreadPool).launch {
				trackerProcessMutex.withLock {
					ensureActive()
					runUniversalTracker()
				}
			}

		logicTask?.invokeOnCompletion { ex ->
			if (ex != null && ex !is CancellationException) {
				GD.printErr("Reachable locations task completed with exception: $ex")
			}
		}
	}

	private suspend fun runUniversalTracker() {
		val command =
			listOf(
				"C:/ProgramData/Archipelago/ArchipelagoLauncherDebug.exe",
				"Universal Tracker",
				"--",
				"--connect",
				serverUrl,
				"--nogui",
				"--name",
				slotName,
				"--list",
			)

		val output =
			withDeferSuspending {
				val outputFile =
					withContext(Dispatchers.IO) {
						Files.createTempFile("universal-tracker-", ".log").toFile()
					}

				defer {
					withContext(Dispatchers.IO) {
						Files.deleteIfExists(outputFile.toPath())
					}
				}

				val process =
					withContext(Dispatchers.IO) {
						ProcessBuilder(command)
							.redirectOutput(outputFile)
							.redirectError(ProcessBuilder.Redirect.INHERIT)
							.start()
					}

				defer {
					if (process.isAlive) {
						process.destroyForcibly()
						withContext(NonCancellable) {
							process.onExit().await()
						}
					}
				}

				process.onExit().await()
				outputFile.readText(Charsets.UTF_8)
			}

		val trackerContext = currentCoroutineContext()
		threadSafe {
			// check whether the tracker job was canceled,
			// then re-throw the `CancellationException`
			trackerContext.ensureActive()

			val allLocationNames =
				dataPackages[gameName]?.locationNamesById?.values?.toSet()
					?: emptySet()

			reachableLocationNames =
				output
					.split("\n")
					.map { it.trim() }
					.toSet()
					.intersect(allLocationNames)
		}
	}
}

enum class ConnectionStatus {
	Disconnected,
	Connecting,
	Connected,
}

@Serializable
data class Hint(
	val receivingPlayer: SlotNumber,
	val item: ItemId,
	val itemFlags: Int,
	val findingPlayer: SlotNumber,
	val location: LocationId,
	val entrance: String,
	val status: HintStatus,
	val found: Boolean,
)

data class GameDataPackage(
	val itemNamesById: MutableMap<ItemId, String> = mutableMapOf(),
	val locationNamesById: MutableMap<LocationId, String> = mutableMapOf(),
)
