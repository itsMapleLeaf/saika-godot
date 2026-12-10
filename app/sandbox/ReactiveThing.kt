package app.sandbox

import godot.annotation.Script
import godot.api.*
import godot.extension.connectLambda
import kotlin.reflect.KProperty

@Script
class ReactiveThing : Control() {
    override fun _ready() {
        addChild(reactiveScope { counter() })
    }
}

context(scope: ReactiveScope)
fun counter(): Node {
    return hbox {
        var count by source(0)

        button {
            text = "-"
            onPress { count -= 1 }
        }

        label {
            observer {
                text = count.toString()
            }
        }

        button {
            text = "+"
            onPress { count += 1 }
        }
    }
}

fun <T> reactiveScope(block: context(ReactiveScope) () -> T): T {
    return context(ReactiveScope()) { block() }
}

class ReactiveScope {
    val sources = mutableSetOf<Source>()
    val touchedSources = mutableSetOf<Source>()
}

interface ObserverScope

context(scope: ReactiveScope)
fun <V> source(initialValue: V): SourceProperty<V> {
    var currentValue = initialValue

    val source = Source()
    scope.sources.add(source)

    val prop =
        object : SourceProperty<V> {
            override operator fun getValue(thisRef: Any?, property: KProperty<*>): V {
                scope.touchedSources.add(source)
                return currentValue
            }

            override operator fun setValue(thisRef: Any?, property: KProperty<*>, value: V) {
                currentValue = value
                scope.touchedSources.add(source)
            }
        }

    return prop
}

context(scope: ReactiveScope)
fun observer(block: () -> Unit) {
    val observer =
        object : Observer {
            override fun run() {
                block()
            }
        }

    block()

    for (source in scope.touchedSources) {
        source.observers.add(observer)
    }
    scope.touchedSources.clear()
}

context(scope: ReactiveScope)
private fun render() {
    for (source in scope.touchedSources) {
        for (observer in source.observers) {
            observer.run()
        }
    }
    scope.touchedSources.clear()
}

context(scope: ReactiveScope)
fun Button.onPress(callback: () -> Unit) {
    pressed.connectLambda {
        callback()
        render()
    }
}

class Source {
    val observers = mutableSetOf<Observer>()
}

interface Observer {
    fun run()
}

interface SourceProperty<V> {
    operator fun getValue(thisRef: Any?, property: KProperty<*>): V

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: V)
}

fun hbox(content: HBoxContainer.() -> Unit): HBoxContainer {
    val container = HBoxContainer()
    content(container)
    return container
}

fun Control.button(init: Button.() -> Unit): Button {
    val button = Button()
    init(button)
    addChild(button)
    return button
}

fun Control.label(init: Label.() -> Unit): Label {
    val label = Label()
    init(label)
    addChild(label)
    return label
}

fun Label.text(evaluate: () -> String) {
    text = evaluate()
}
