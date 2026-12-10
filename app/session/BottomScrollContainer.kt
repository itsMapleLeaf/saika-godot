package app.session

import godot.annotation.Script
import godot.api.ScrollContainer
import godot.coroutines.await
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlin.math.roundToInt

@Script
class BottomScrollContainer : ScrollContainer() {
    companion object {
        private const val AT_BOTTOM_THRESHOLD = 10
    }

    override fun _ready() {
        visibilityChanged.connectLambda { onVisibilityChanged() }
    }

    fun followScroll(updateUi: () -> Unit) {
        val atBottomBeforeUpdate = scrollVertical > getScrollVerticalMax() - AT_BOTTOM_THRESHOLD

        updateUi()

        launch {
            getTree()!!.processFrame.await()
            if (atBottomBeforeUpdate) scrollToBottom()
        }
    }

    private fun onVisibilityChanged() {
        if (visible) scrollToBottom()
    }

    private fun scrollToBottom() {
        scrollVertical = getScrollVerticalMax().roundToInt()
    }

    private fun getScrollVerticalMax() = getVScrollBar()!!.maxValue - size.y
}
