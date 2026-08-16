import java.util.concurrent.atomic.*

/**
 * @author Gordienko Nikita
 *
 * TODO: Copy the code from `FAABasedQueueSimplified`
 * TODO: and implement the infinite array on a linked list
 * TODO: of fixed-size `Segment`s.
 */
class FAABasedQueue<E> : Queue<E> {
    private val st = Segment(0)
    private val head = AtomicReference(st)
    private val tail = AtomicReference(st)

    private val enqIdx = AtomicLong(0)
    private val deqIdx = AtomicLong(0)

    override fun enqueue(element: E) {
        while (true) {
            val currTail = tail.get()
            val i = enqIdx.getAndIncrement()
            val pos = Position(i)
            val s = findSegment(currTail, pos.segmentId)

            moveTailForward(s)

            if (s.cells.compareAndSet(pos.cellIndex, null, element)) {
                return
            }
        }
    }

    fun shouldTryToDequeue() : Boolean {
        while (true) {
            val currDeq = deqIdx.get()
            val currEnq = enqIdx.get()

            if (currDeq != deqIdx.get()) {
                continue
            }

            return currDeq < currEnq
        }
    }

    @Suppress("UNCHECKED_CAST")
    override fun dequeue(): E? {
        // TODO: Try to retrieve an element if the cell contains an
        // TODO: element, poisoning the cell if it is empty.

        while (true) {
            if (!shouldTryToDequeue()) return null
            
            val currHead = head.get()
            val i = deqIdx.getAndIncrement()
            val pos = Position(i)
            val s = findSegment(currHead, pos.segmentId)

            moveHeadForward(s)

            if (s.cells.compareAndSet(pos.cellIndex, null, POISONED))
                continue

            val el = s.cells.get(pos.cellIndex)

            if (el !== POISONED && s.cells.compareAndSet(pos.cellIndex, el, null)) {
                return el as E
            }
        }
    }

    private fun moveTailForward(s: Segment) {
        while (true) {
            var currTail = tail.get()
            if (s.id > currTail.id) {
                if (tail.compareAndSet(currTail, s)) {
                    return
                }
                continue
            } else {
                return
            }
        }
    }

    private fun moveHeadForward(s: Segment) {
        while (true) {
            var currHead = head.get()

            if (s.id > currHead.id) {
                if (head.compareAndSet(currHead, s)) {
                    return
                }
                continue
            } else {
                return
            }
        }
    }

    private fun findSegment(start: Segment, id: Long): Segment {
        var curr = start

        while (curr.id < id) {
            var next = curr.next.get()

            if (next == null) {
                val newSegment = Segment(curr.id + 1)

                if (curr.next.compareAndSet(null, newSegment)) {
                    next = newSegment
                } else {
                    next = curr.next.get()
                    if (next == null) {
                        continue
                    }
                }
            }
            curr = next
        }

        return curr
    }
}

private class Position(index: Long) {
    val segmentId: Long = index / SEGMENT_SIZE
    val cellIndex: Int = (index % SEGMENT_SIZE).toInt()
}

private class Segment(val id: Long) {
    val next = AtomicReference<Segment?>(null)
    val cells = AtomicReferenceArray<Any?>(SEGMENT_SIZE)
}

// DO NOT CHANGE THIS CONSTANT
private const val SEGMENT_SIZE = 2
private val POISONED = Any()
