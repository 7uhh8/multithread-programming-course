import java.util.concurrent.*
import java.util.concurrent.atomic.*

/**
 * @author TODO: Gordienko Nikita
 */
class FlatCombiningQueue<E> : Queue<E> {
    private val queue = ArrayDeque<E>() // sequential queue
    private val combinerLock = AtomicBoolean(false) // unlocked initially
    private val tasksForCombiner = AtomicReferenceArray<Any?>(TASKS_FOR_COMBINER_SIZE)

    private fun enqueueAsCombiner(element: E) {
        queue.addLast(element)
        performHelping()
    }

    private fun dequeueAsCombiner() : E? {
        val toReturn = queue.removeFirstOrNull()
        performHelping()
        return toReturn;
    }

    private fun performHelping() {
        for (i in 0..tasksForCombiner.length()-1) {
            val v = tasksForCombiner.get(i)

            when (v) {
                is Result<*> -> {}
                is Dequeue -> {
                   val elem = queue.removeFirstOrNull()
                   tasksForCombiner.set(i, Result(elem))
                }
                null -> {}
                else -> {
                  queue.addLast(v as E)
                  tasksForCombiner.set(i, Result(null))
                }
            }
        }   
    }

    private fun announceOp(op: Any?): Int {
        while (true) {
            val index = randomCellIndex()
            if (tasksForCombiner.compareAndSet(index, null, op)) {
                return index;
            }
        }
    }

    override fun enqueue(element: E) {
        // TODO: Make this code thread-safe using the flat-combining technique.
        // TODO: 1.  Try to become a combiner by
        // TODO:     changing `combinerLock` from `false` (unlocked) to `true` (locked).
        // TODO: 2a. On success, apply this operation and help others by traversing
        // TODO:     `tasksForCombiner`, performing the announced operations, and
        // TODO:      updating the corresponding cells to `Result`.
        // TODO: 2b. If the lock is already acquired, announce this operation in
        // TODO:     `tasksForCombiner` by replacing a random cell state from
        // TODO:      `null` with the element. Wait until either the cell state
        // TODO:      updates to `Result` (do not forget to clean it in this case),
        // TODO:      or `combinerLock` becomes available to acquire.

        while (true) {
            if (combinerLock.compareAndSet(false, true)) {
                try {
                    enqueueAsCombiner(element)
                } finally {
                    combinerLock.set(false)
                }

                return
            } else {
                val index = announceOp(element)

                while (true) {
                    val result = tasksForCombiner.get(index) as? Result<*>
                    if (result != null) {
                        tasksForCombiner.set(index, null)
                        return
                    }

                    if (combinerLock.compareAndSet(false, true)) {
                        try {
                            performHelping()
                        } finally {
                            combinerLock.set(false)
                        }
                    }
                }
            }
        }
    }


    override fun dequeue(): E? {
        // TODO: Make this code thread-safe using the flat-combining technique.
        // TODO: 1.  Try to become a combiner by
        // TODO:     changing `combinerLock` from `false` (unlocked) to `true` (locked).
        // TODO: 2a. On success, apply this operation and help others by traversing
        // TODO:     `tasksForCombiner`, performing the announced operations, and
        // TODO:      updating the corresponding cells to `Result`.
        // TODO: 2b. If the lock is already acquired, announce this operation in
        // TODO:     `tasksForCombiner` by replacing a random cell state from
        // TODO:      `null` with `Dequeue`. Wait until either the cell state
        // TODO:      updates to `Result` (do not forget to clean it in this case),
        // TODO:      or `combinerLock` becomes available to acquire.

        while (true) {
            if (combinerLock.compareAndSet(false, true)) {
               try {
                    return dequeueAsCombiner()
                } finally {
                    combinerLock.set(false)
                } 
            } else {
                val index = announceOp(Dequeue)

                while (true) {
                    val result = tasksForCombiner.get(index) as? Result<E>
                    if (result != null) {
                        tasksForCombiner.set(index, null)
                        return result.value
                    }

                    if (combinerLock.compareAndSet(false, true)) {
                        try {
                            performHelping()
                        } finally {
                            combinerLock.set(false)
                        }
                    }
                }
            }
        }
    }

    private fun randomCellIndex(): Int =
        ThreadLocalRandom.current().nextInt(tasksForCombiner.length())
}

private const val TASKS_FOR_COMBINER_SIZE = 3 // Do not change this constant!

// TODO: Put this token in `tasksForCombiner` for dequeue().
// TODO: enqueue()-s should put the inserting element.
private object Dequeue

// TODO: Put the result wrapped with `Result` when the operation in `tasksForCombiner` is processed.
private class Result<V>(
    val value: V
)
