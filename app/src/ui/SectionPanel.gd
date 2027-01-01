@tool
# class_name SectionPanel
extends Control

@export var title: String = "Section Title":
	set(value):
		title = value
		_update()

# @export var body: Node:
# 	set(new_body):
# 		body = new_body
# 		_update()


@onready var title_label: Label = %Title
# @onready var body_container: Node = %Body


func _ready():
	_update()


func _update():
	if not is_node_ready():
		return

	title_label.text = title

	# for child in body_container.get_children():
	# 	if child != body:
	# 		body_container.remove_child(child)
	# 		child.queue_free()
	#
	# if body == null:
	# 	return
	#
	# if not body.is_inside_tree():
	# 	body_container.add_child(body)
	# 	return
	#
	# if body.get_parent() != body_container:
	# 	body.reparent(body_container)
