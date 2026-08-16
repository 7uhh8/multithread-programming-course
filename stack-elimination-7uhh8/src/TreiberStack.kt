import java.lang.IllegalStateException
import java.util.concurrent.atomic.*

/**
 * @author Gordienko Nikita
 */
class TreiberStack<E> : Stack<E> {
    // Initially, the stack is empty.
    private val top = AtomicReference<Node<E>?>(null)

    override fun push(element: E) {
        while (true) {
            val currTop = top.get()
            val newTop = Node<E>(element, currTop)

            if (top.compareAndSet(currTop, newTop)) {
                return
            }
        }
    }

    override fun pop(): E? {
        while (true) {
            var currTop = top.get()
            if (currTop == null) {
                return null
            }

            val newTop = currTop.next
            if (top.compareAndSet(currTop, newTop)) {
                return currTop.element
            }
        }
    }

    private class Node<E>(
        val element: E,
        val next: Node<E>?
    )
}
