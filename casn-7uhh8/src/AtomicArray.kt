import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicReferenceArray

/**
 * AtomicArray with practical lock-free implementation of CAS and CAS2 operations
 * based on paper by Timothy L. Harris, Keir Fraser and Ian A. Pratt:
 * [A Practical Multi-Word Compare-and-Swap Operation](https://www.cl.cam.ac.uk/research/srg/netos/papers/2002-casn.pdf).
 *
 * @author Gordienko Nikita
 */

 class AtomicArray<E>(size: Int, initialValue: E) {
    private val a = Array(size) { AtomicReference(initialValue as Any) }

    init {
        for (i in 0 until size) {
            a.set(i, AtomicReference(initialValue as Any))
        }
    }

    private fun getRef(index: Int): AtomicReference<Any> = a.get(index)

    fun get(index: Int): E = cas2read(getRef(index))

    fun set(index: Int, value: E) =
        a.get(index).set(value as Any)

    fun cas(index: Int, expected: E, update: E): Boolean {
        val addr = getRef(index)

        while (true) {
            val v = cas2read(addr)

            if (v != expected) {
                return false
            }

            if (addr.compareAndSet(v as Any, update as Any)) {
                return true
            }
        }
    }

    enum class OpStatus { UNDECIDED, SUCCESS, FAILURE }

    private data class Entry<E>(
        val index: Int,
        val expected: E,
        val update: E,
    )

    private data class Cas2Descriptor<E>(
        val entry1: Entry<E>,
        val entry2: Entry<E>,
        val status: AtomicReference<OpStatus> = AtomicReference(OpStatus.UNDECIDED)
    )

    private data class RDCSSDescriptor(
        val ctrlAddr: AtomicReference<Any>, // a1
        val ctrlExpected: Any, // o1
        val addr: AtomicReference<Any>, // a2
        val expected: Any, // o2
        val update: Any // n2
    )

    fun cas1(addr: AtomicReference<Any>, expected: Any, update: Any): Any {
        while (true) {
            val old = addr.get()
            if (old != expected) {
                return old
            }

            if (addr.compareAndSet(expected, update)) {
                return expected
            }
        }
    }

    private fun RDCSS(desc: RDCSSDescriptor): Any {
        var r: Any

        do {
            r = cas1(desc.addr, desc.expected, desc)
            if (r is RDCSSDescriptor) {
                complete(r)
            }
        } while (r is RDCSSDescriptor)

        if (r == desc.expected) {
            complete(desc)
        }

        return r
    }

    private fun RDCSSRead(addr: AtomicReference<Any>): Any {
        var r: Any
        do {
            r = addr.get()
            if (r is RDCSSDescriptor) {
                complete(r)
            }
        } while (r is RDCSSDescriptor)

        return r
    }

    private fun complete(desc: RDCSSDescriptor) {
        if (desc.ctrlAddr.get() == desc.ctrlExpected) {
            cas1(desc.addr, desc, desc.update)
        } else {
            cas1(desc.addr, desc, desc.expected)
        }
    }

    private fun <E> cas2Impl(desc: Cas2Descriptor<E>): Boolean {
        if (desc.status.get() == OpStatus.UNDECIDED) {
            var status = OpStatus.SUCCESS

            val phase_1: (Entry<E>) -> Unit = { entry ->
                while (status == OpStatus.SUCCESS) {
                    val rdcssDesc = RDCSSDescriptor(
                        desc.status as AtomicReference<Any>,
                        OpStatus.UNDECIDED,
                        getRef(entry.index),
                        entry.expected as Any,
                        desc)

                    val v = RDCSS(rdcssDesc)

                    if (v is Cas2Descriptor<*>) {
                        if (v != desc) {
                            cas2Impl(v)
                            continue
                        }
                    } else if (v != entry.expected) {
                        status = OpStatus.FAILURE
                    }

                    break
                }
            }

            // phase 1
            phase_1(desc.entry1)
            phase_1(desc.entry2)

            desc.status.compareAndSet(OpStatus.UNDECIDED, status)
        }

        // phase 2
        val succeeded = (desc.status.get() == OpStatus.SUCCESS)

        cas1(getRef(desc.entry1.index), desc, if (succeeded) desc.entry1.update as Any else desc.entry1.expected as Any)
        cas1(getRef(desc.entry2.index), desc, if (succeeded) desc.entry2.update as Any else desc.entry2.expected as Any)

        return succeeded
    }

    private fun cas2read(index: AtomicReference<Any>): E {
        var r: Any
        do {
            r = RDCSSRead(index)
            if (r is Cas2Descriptor<*>) {
                cas2Impl(r)
            }
        } while (r is Cas2Descriptor<*>)

        return r as E
    }

    fun cas2(index1: Int, expected1: E, update1: E,
             index2: Int, expected2: E, update2: E): Boolean {

        if (index1 == index2 && expected1 != expected2) {
            return false
        }

        if (index1 == index2) {
            return cas(index1, expected1, update2)
        }

        var ind1  = index1
        var ind2 = index2
        var exp1 = expected1
        var exp2 = expected2
        var upd1 = update1
        var upd2 = update2

        if (index1 > index2) {
            ind1 = index2; exp1 = expected2; upd1 = update2
            ind2 = index1; exp2 = expected1; upd2 = update1
        }

        val desc = Cas2Descriptor(
            entry1 = Entry(ind1, exp1, upd1),
            entry2 = Entry(ind2, exp2, upd2),
        )

        return cas2Impl(desc)
    }
}
