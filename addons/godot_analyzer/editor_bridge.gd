@tool
extends EditorPlugin

const OPEN_ARGUMENT := "--godot-analyzer-open"
const BRIDGE_VERSION := 4
const MAX_MESSAGE_BYTES := 65536
const WINDOWS_EXTENSION := "res://addons/godot_analyzer/.windows-focus.gdextension"
const WINDOWS_FOCUS := """
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;

public static class GodotAnalyzerFocus {
    [DllImport("user32.dll")]
    private static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")]
    private static extern uint GetWindowThreadProcessId(IntPtr window, out uint pid);
    [DllImport("user32.dll")]
    private static extern bool IsIconic(IntPtr window);
    [DllImport("user32.dll")]
    private static extern bool ShowWindowAsync(IntPtr window, int command);
    [DllImport("user32.dll")]
    private static extern bool SetForegroundWindow(IntPtr window);

    public static void Activate(long handle, uint idePid, uint godotPid) {
        var window = new IntPtr(handle);
        uint owner;
        uint foreground;
        GetWindowThreadProcessId(window, out owner);
        GetWindowThreadProcessId(GetForegroundWindow(), out foreground);
        if (owner != idePid || foreground != godotPid) return;
        if (IsIconic(window)) ShowWindowAsync(window, 9);
        SetForegroundWindow(window);
    }
}
'@
[GodotAnalyzerFocus]::Activate(%s, %s, %d)
"""
var _windows_focus: Object
var _script_button: Button
var _ide_name := "IDE"
var _ready_path := ""
var _pending_scene := ""
var _server := TCPServer.new()
var _peer: StreamPeerTCP
var _incoming := PackedByteArray()

func _enter_tree() -> void:
	var args := OS.get_cmdline_user_args()
	var index := args.find(OPEN_ARGUMENT)
	if index >= 0 and index + 1 < args.size():
		var path := args[index + 1]
		var filesystem := get_editor_interface().get_resource_filesystem()
		if filesystem.is_scanning():
			filesystem.sources_changed.connect(
				func(_changed: bool) -> void: _open_scene(path),
				CONNECT_DEFERRED | CONNECT_ONE_SHOT
			)
		else:
			_open_scene.call_deferred(path)

	var directory := ProjectSettings.globalize_path("res://.godot/godot-analyzer")
	if DirAccess.make_dir_recursive_absolute(directory) != OK or _server.listen(0, "127.0.0.1") != OK:
		push_warning("Godot Analyzer could not start its editor bridge.")
		return
	var ready_path := directory.path_join(str(OS.get_process_id()) + ".ready")
	var marker := FileAccess.open(ready_path, FileAccess.WRITE)
	if marker == null:
		_server.stop()
		push_warning("Godot Analyzer could not publish its editor bridge port.")
		return
	marker.store_string("%d %d" % [BRIDGE_VERSION, _server.get_local_port()])
	marker.close()
	_ready_path = ready_path
	_install_script_button.call_deferred()
	if OS.get_name() == "Windows" and _supports_native_windows_focus():
		_load_windows_focus.call_deferred()

func _exit_tree() -> void:
	if is_instance_valid(_windows_focus):
		_windows_focus.free()
		_windows_focus = null
	if is_instance_valid(_script_button):
		_script_button.free()
		_script_button = null
	if not _ready_path.is_empty():
		DirAccess.remove_absolute(_ready_path)
	_disconnect_peer()
	_server.stop()

func _process(_delta: float) -> void:
	if _peer != null:
		_peer.poll()
		if _peer.get_status() != StreamPeerTCP.STATUS_CONNECTED:
			_disconnect_peer()
	if _peer == null and _server.is_listening() and _server.is_connection_available():
		_peer = _server.take_connection()
		if _peer != null:
			_peer.set_no_delay(true)
	if _peer != null:
		_receive()
	if is_instance_valid(_script_button) and _script_button.get_parent().is_visible_in_tree():
		_script_button.visible = not _current_script_path().is_empty()
		_script_button.disabled = _peer == null
	if not _pending_scene.is_empty() and not get_editor_interface().get_resource_filesystem().is_scanning():
		var path := _pending_scene
		_pending_scene = ""
		_open_scene(path)

func _receive() -> void:
	var available := _peer.get_available_bytes()
	if available == 0:
		return
	var result := _peer.get_data(mini(available, MAX_MESSAGE_BYTES))
	if result[0] != OK:
		_disconnect_peer()
		return
	_incoming.append_array(result[1])
	var end := _incoming.find(10)
	while end >= 0:
		var message = JSON.parse_string(_incoming.slice(0, end).get_string_from_utf8())
		if message is Dictionary:
			if message.get("ideName") is String:
				_set_ide_name(message["ideName"])
			if message.get("scene") is String:
				_pending_scene = message["scene"]
			if OS.get_name() == "Windows" and message.get("focusWindow") is String and message.get("idePid") is String:
				_focus_ide_on_windows(message["focusWindow"], message["idePid"])
		_incoming = _incoming.slice(end + 1)
		end = _incoming.find(10)
	if _incoming.size() >= MAX_MESSAGE_BYTES:
		_disconnect_peer()

func _supports_native_windows_focus() -> bool:
	return Engine.get_version_info()["hex"] >= 0x040300 and (OS.has_feature("x86_64") or OS.has_feature("arm64"))

func _load_windows_focus() -> void:
	if not is_inside_tree():
		return
	var status := GDExtensionManager.load_extension(WINDOWS_EXTENSION)
	if status == GDExtensionManager.LOAD_STATUS_OK or status == GDExtensionManager.LOAD_STATUS_ALREADY_LOADED:
		_windows_focus = ClassDB.instantiate("GodotAnalyzerWindowsFocus")
	if not is_instance_valid(_windows_focus):
		push_warning("Godot Analyzer could not load its native Windows focus extension. Falling back to PowerShell.")

func _focus_ide_on_windows(window: String, ide_pid: String) -> void:
	if not window.is_valid_int() or not ide_pid.is_valid_int() or window.to_int() <= 0 or ide_pid.to_int() <= 0:
		return
	if is_instance_valid(_windows_focus):
		_windows_focus.call("activate", window.to_int(), ide_pid.to_int())
		return
	var command := WINDOWS_FOCUS % [str(window.to_int()), str(ide_pid.to_int()), OS.get_process_id()]
	var encoded := Marshalls.raw_to_base64(command.to_utf16_buffer())
	var powershell := OS.get_environment("SystemRoot").path_join("System32/WindowsPowerShell/v1.0/powershell.exe")
	OS.create_process(powershell, ["-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-EncodedCommand", encoded])

func _install_script_button() -> void:
	if not is_inside_tree() or _ready_path.is_empty():
		return
	var editor := get_editor_interface().get_script_editor()
	var theme := get_editor_interface().get_base_control()
	var online_docs := theme.get_theme_icon("ExternalLink", "EditorIcons")
	var search_help := theme.get_theme_icon("HelpSearch", "EditorIcons")
	for node in editor.find_children("*", "Button", true, false):
		var button := node as Button
		if button.icon != online_docs or not button.get_parent() is HBoxContainer:
			continue
		var toolbar := button.get_parent()
		var index := button.get_index()
		var next := toolbar.get_child(index + 1) as Button if index + 1 < toolbar.get_child_count() else null
		if next == null or next.icon != search_help:
			continue
		_script_button = Button.new()
		_script_button.text = "Open in %s" % _ide_name
		_script_button.flat = button.flat
		_script_button.theme_type_variation = button.theme_type_variation
		_script_button.hide()
		_script_button.pressed.connect(_open_current_script_in_ide)
		toolbar.add_child(_script_button)
		toolbar.move_child(_script_button, index)
		return

func _current_script_path() -> String:
	var script := get_editor_interface().get_script_editor().get_current_script()
	if script is GDScript:
		var path := script.resource_path
		if path.begins_with("res://") and path.get_extension() == "gd" and not "::" in path:
			return path
	return ""

func _open_current_script_in_ide() -> void:
	var path := _current_script_path()
	if not path.is_empty():
		_send({"script": path})

func _send(payload: Dictionary) -> void:
	if _peer == null:
		push_warning("Godot Analyzer is not connected to an IDE.")
		return
	var message := JSON.stringify(payload) + "\n"
	if _peer.put_data(message.to_utf8_buffer()) != OK:
		_disconnect_peer()

func _disconnect_peer() -> void:
	if _peer != null:
		_peer.disconnect_from_host()
		_peer = null
	_incoming.clear()
	_set_ide_name("IDE")

func _set_ide_name(ide_name: String) -> void:
	_ide_name = ide_name
	if is_instance_valid(_script_button):
		_script_button.text = "Open in %s" % _ide_name

func _open_scene(path: String) -> void:
	if not path.begins_with("res://") or path.substr(6).split("/").has(".."):
		return
	if path.get_extension() != "tscn" or not ResourceLoader.exists(path, "PackedScene"):
		return
	var editor := get_editor_interface()
	var newly_opened := not editor.get_open_scenes().has(path)
	editor.open_scene_from_path(path)
	_show_scene_screen.call_deferred(path, newly_opened)

func _show_scene_screen(path: String, newly_opened: bool) -> void:
	var editor := get_editor_interface()
	var scene := editor.get_edited_scene_root()
	if scene != null and scene.scene_file_path == path:
		editor.set_main_screen_editor(_scene_screen(scene))
		if newly_opened:
			await get_tree().process_frame
			if is_instance_valid(scene) and editor.get_edited_scene_root() == scene:
				RenderingServer.force_draw()

func _scene_screen(scene: Node) -> String:
	if scene is Node3D or not scene.find_children("*", "Node3D", true, false).is_empty():
		return "3D"
	return "2D"
