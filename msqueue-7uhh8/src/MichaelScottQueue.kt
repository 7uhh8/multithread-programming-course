import java.util.concurrent.atomic.*

/**
 * Implementation of the Michael-Scott queue algorithm.
 *
 * @author Gordienko Nikita
 */
class MichaelScottQueue<E> {
    private val head: AtomicReference<Node<E>>
    private val tail: AtomicReference<Node<E>>

    init {
        val dummy = Node<E>(null)
        head = AtomicReference(dummy)
        tail = AtomicReference(dummy)
    }

    fun enqueue(element: E) {
        val node = Node<E>(element)
        while (true) {
            val currTail = tail.get()
            val next = currTail.next.get()
            if (next == null) {
                if (currTail.next.compareAndSet(null, node)) {
                   tail.compareAndSet(currTail, node)
                   return
                }
            } else {
               tail.compareAndSet(currTail, next)
            }
        }
    }

    fun dequeue(): E? {
    while (true) {
        val currHead = head.get()
        val next = currHead.next.get()

        if (next == null) {
            return null
        }

        if (head.compareAndSet(currHead, next)) {
            val el = next.element
            next.element = null
            return el
        }
     }
   }

    // FOR TEST PURPOSE, DO NOT CHANGE IT.
    fun validate() {
        check(tail.get().next.get() == null) {
            "At the end of the execution, `tail.next` must be `null`"
        }
        check(head.get().element == null) {
            "At the end of the execution, the dummy node shouldn't store an element"
        }
    }

    private class Node<E>(
        var element: E?
    ) {
        val next = AtomicReference<Node<E>?>(null)
    }
}
