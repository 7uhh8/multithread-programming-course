import java.util.concurrent.atomic.*
import kotlin.random.Random

/**
 * @author Gordienko Nikita
 */
open class TreiberStackWithElimination<E> : Stack<E> {
    private val stack = TreiberStack<E>()

    // TODO: Try to optimize concurrent push and pop operations,
    // TODO: synchronizing them in an `rendezvousSlots` cell.
    private val rendezvousSlots = AtomicReferenceArray<Any?>(ELIMINATION_ARRAY_SIZE)

    override fun push(element: E) {
        if (tryPushWithElimination(element)) return
        stack.push(element)
    }

    protected open fun tryPushWithElimination(element: E): Boolean {

        // TODO: Choose a random cell in `rendezvousSlots`
        // TODO: and try to install the element there.
        // TODO: Wait `ELIMINATION_WAIT_CYCLES` loop cycles
        // TODO: in hope that a concurrent `pop()` grabs the
        // TODO: element. If so, clean the cell and finish,
        // TODO: returning `true`. Otherwise, move the cell
        // TODO: to the empty state and return `false`.

        val index = Random.nextInt(ELIMINATION_ARRAY_SIZE)

        if (rendezvousSlots.compareAndSet(index, CELL_STATE_EMPTY, element)) {
                repeat(ELIMINATION_WAIT_CYCLES) {
                if (rendezvousSlots.compareAndSet(index, CELL_STATE_RETRIEVED, CELL_STATE_EMPTY)) {
                    return true
                }
            }  

            if (rendezvousSlots.compareAndSet(index, element, CELL_STATE_EMPTY)) {
                return false
            }

            if (rendezvousSlots.compareAndSet(index, CELL_STATE_RETRIEVED, CELL_STATE_EMPTY)) {
                return true
            }
        }

        return false
    }

    override fun pop(): E? = tryPopWithElimination() ?: stack.pop()

    @SuppressWarnings("unchecked")
    private fun tryPopWithElimination(): E? {
        // TODO: Choose a random cell in `rendezvousSlots`
        // TODO: and try to retrieve an element from there.
        // TODO: On success, return the element.
        // TODO: Otherwise, if the cell is empty, return `null`.

        val index = Random.nextInt(ELIMINATION_ARRAY_SIZE)
        val value = rendezvousSlots.get(index) as E?
    
        return if (value != CELL_STATE_RETRIEVED && value != CELL_STATE_EMPTY && rendezvousSlots.compareAndSet(index, value, CELL_STATE_RETRIEVED)) {
            value
       } else {
            null
       }
    }

    companion object {
        private const val ELIMINATION_ARRAY_SIZE = 3 // Do not change!
        private const val ELIMINATION_WAIT_CYCLES = 1 // Do not change!

        // Initially, all cells are in EMPTY state.
        private val CELL_STATE_EMPTY = null

        // `tryPopElimination()` moves the cell state
        // to `RETRIEVED` if the cell contains an element.
        private val CELL_STATE_RETRIEVED = Any()
    }
}
