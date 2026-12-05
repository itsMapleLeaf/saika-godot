package app.helpers

import godot.core.asNodePath
import godot.core.asStringName

fun Number.toStringName() =
    toString().asStringName()

fun Number.toNodePath() =
    toString().asNodePath()
