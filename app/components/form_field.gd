@tool
class_name FormField
extends Control

signal input_text_changed(new_text: String)

@export_group("Label", "label_")
@export var label_text := "":
	set(value):
		label_text = value
		_update()

@export_group("Input", "input_")
@export var input_text := "":
	set(value):
		input_text = value
		if not _internal_update:
			_update()

@export var input_placeholder := "":
	set(value):
		input_placeholder = value
		_update()

@export var input_alignment := HorizontalAlignment.HORIZONTAL_ALIGNMENT_LEFT:
	set(value):
		input_alignment = value
		_update()

var _internal_update = false

@onready var label: Label = %Label
@onready var input: LineEdit = %Input


func _ready() -> void:
	input_text = input.text
	input.text_changed.connect(func(new_text):
		_internal_update = true
		input_text = new_text
		_internal_update = false
		input_text_changed.emit(new_text)
	)

	_update()


func _update() -> void:
	if not is_node_ready(): return
	label.text = label_text
	input.placeholder_text = input_placeholder
	input.text = input_text
	input.alignment = input_alignment
