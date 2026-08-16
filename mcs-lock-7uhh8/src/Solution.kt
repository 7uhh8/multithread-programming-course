import java.util.concurrent.atomic.*

class Solution(val env: Environment) : Lock<Solution.Node> {
    val tail = AtomicReference<Node>(null)

    override fun lock(): Node {
        val myNode = Node()

        val pred = tail.getAndSet(myNode)   
        
        if (pred != null) {
            pred.next.set(myNode)

            while (myNode.locked.get()) {
                env.park()
            }
        }

        return myNode
    }

    override fun unlock(node: Node) {
        if (node.next.get() == null) {
            if (tail.compareAndSet(node, null)) {
                return
            }
            while (node.next.get() == null) {
                continue
            }
        }

        val next = node.next.get()!!
        next.locked.set(false)
        env.unpark(next.thread)
    }

    class Node {
        val thread = Thread.currentThread() // запоминаем поток, которые создал узел
        // todo: необходимые поля (val, используем AtomicReference)
        val locked = AtomicReference<Boolean>(true)
        val next = AtomicReference<Node?>(null)
    }
}