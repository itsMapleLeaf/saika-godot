@tool
class_name FormField
extends Control

signal input_text_changed(new_text: String)
signal submitted(submitted_text: String)

@export_group("Label", "label_")
@export var label_text := "":
	set(value):
		label_text = value
		_update()

@export_group("Input", "input_")
@export var input_text := "":
	set(value):
		input_text = value
		if not _internal_input_text_update:
			_update()

# Set to true when the text is being updated internally to prevent recursive updates
var _internal_input_text_update = false

@export var input_placeholder := "":
	set(value):
		input_placeholder = value
		_update()

@export var input_alignment := HorizontalAlignment.HORIZONTAL_ALIGNMENT_LEFT:
	set(value):
		input_alignment = value
		_update()


@onready var _label: Label = %Label
@onready var _input: LineEdit = %Input


func _ready() -> void:
	input_text = _input.text

	_input.text_changed.connect(func(new_text: String):
		_internal_input_text_update = true
		input_text = new_text
		_internal_input_text_update = false
		input_text_changed.emit(new_text)
	)

	_input.text_submitted.connect(func(submitted_text: String):
		submitted.emit(submitted_text)
	)

	_update()


func _update() -> void:
	if not is_node_ready(): return
	_label.text = label_text
	_input.placeholder_text = input_placeholder
	_input.text = input_text
	_input.alignment = input_alignment
