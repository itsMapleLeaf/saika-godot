@tool
class_name Tab
extends PanelContainer

signal activate
signal close

@export var title := "":
	set(value):
		title = value
		_render()

@export var active := false:
	set(value):
		active = value
		_render()

@export var closeable := true:
	set(value):
		closeable = value
		_render()

var _is_hovered := false

@onready var _activate_button: Button = %ActivateButton
@onready var _close_button: Button = %CloseButton
@onready var _title_label: Label = %TitleLabel


func _ready() -> void:
	_activate_button.pressed.connect(func(): activate.emit())
	_activate_button.mouse_entered.connect(func():
		_is_hovered = true
		_render()
	)
	_activate_button.mouse_exited.connect(func():
		_is_hovered = false
		_render()
	)
	_close_button.pressed.connect(func(): close.emit())

	_render()


func _render() -> void:
	if not is_node_ready():
		return

	_title_label.text = title
	_close_button.visible = active and closeable

	if active:
		modulate = Color.WHITE
	elif _is_hovered:
		modulate = Color.WHITE.darkened(0.3)
	else:
		modulate = Color.WHITE.darkened(0.5)
