package app.mycar.core

/** Translates protocol B updates into snapshots only at SYN_REPORT boundaries. */
class EvdevTouchFrames(
    private val xAxis: EvdevAxis,
    private val yAxis: EvdevAxis,
    private val width: Int,
    private val height: Int,
    private val density: Float,
) {
    private data class Slot(var id: Int = -1, var x: Int? = null, var y: Int? = null)

    private val slots = Array(MAX_SLOTS) { Slot() }
    private var selectedSlot: Slot? = slots[0]
    private var previous = emptyList<SwipePointer>()
    private val lifted = mutableMapOf<Int, SwipePointer>()
    private var lost = false
    private var rejectUntilLift = false

    fun update(event: EvdevEvent, emit: (SwipeSample) -> Unit) {
        if (event.type == EV_SYN && event.code == SYN_DROPPED) {
            slots.forEach { it.id = -1; it.x = null; it.y = null }
            selectedSlot = null
            lifted.clear()
            lost = true
            cancel(event.timeMs, emit)
            return
        }
        if (event.type == EV_SYN && event.code == SYN_REPORT) {
            if (lost) lost = false else frame(event.timeMs, emit)
            lifted.clear()
            return
        }
        if (lost || event.type != EV_ABS) return
        when (event.code) {
            ABS_MT_SLOT -> selectedSlot = slots.getOrNull(event.value)
            ABS_MT_TRACKING_ID -> selectedSlot?.let { slot ->
                if (slot.id >= 0 && event.value != slot.id) pointer(slot)?.let { lifted[it.id] = it }
                slot.id = event.value
            }
            ABS_MT_POSITION_X -> selectedSlot?.x = event.value
            ABS_MT_POSITION_Y -> selectedSlot?.y = event.value
        }
    }

    private fun frame(time: Long, emit: (SwipeSample) -> Unit) {
        val active = slots.filter { it.id >= 0 }
        if (rejectUntilLift || active.size > 2) {
            if (!rejectUntilLift) cancel(time, emit)
            rejectUntilLift = active.isNotEmpty()
            return
        }
        val current = active.mapNotNull(::pointer)
        if (current.size != active.size) return
        fun send(phase: SwipePhase, pointers: List<SwipePointer>) = emit(SwipeSample(time, phase, pointers))
        val previousIds = previous.map(SwipePointer::id)
        val currentIds = current.map(SwipePointer::id)
        when {
            previous.isEmpty() && current.isNotEmpty() -> {
                send(SwipePhase.DOWN, current.take(1))
                if (current.size == 2) send(SwipePhase.POINTER_DOWN, current)
            }
            previous.size == 1 && current.size == 2 && previousIds[0] in currentIds ->
                send(SwipePhase.POINTER_DOWN, current)
            previous.size == 2 && current.size < 2 && currentIds.all { it in previousIds } -> {
                val last = previous.map { old ->
                    current.firstOrNull { it.id == old.id } ?: lifted[old.id] ?: old
                }
                send(SwipePhase.POINTER_UP, last)
                if (current.isEmpty()) send(SwipePhase.UP, last.take(1))
            }
            previous.size == 1 && current.isEmpty() -> send(SwipePhase.UP, previous)
            previousIds == currentIds && current.isNotEmpty() -> send(SwipePhase.MOVE, current)
            previousIds != currentIds -> send(SwipePhase.CANCEL, emptyList())
        }
        previous = current
    }

    private fun pointer(slot: Slot): SwipePointer? {
        val x = slot.x?.let { xAxis.toDp(it, width, density) } ?: return null
        val y = slot.y?.let { yAxis.toDp(it, height, density) } ?: return null
        return SwipePointer(slot.id, x, y)
    }

    private fun cancel(time: Long, emit: (SwipeSample) -> Unit) {
        previous = emptyList()
        emit(SwipeSample(time, SwipePhase.CANCEL, emptyList()))
    }

    companion object {
        const val MAX_SLOTS = 32
        const val EV_SYN = 0
        const val SYN_REPORT = 0
        const val SYN_DROPPED = 3
        const val EV_ABS = 3
        const val ABS_MT_SLOT = 0x2f
        const val ABS_MT_POSITION_X = 0x35
        const val ABS_MT_POSITION_Y = 0x36
        const val ABS_MT_TRACKING_ID = 0x39
    }
}
