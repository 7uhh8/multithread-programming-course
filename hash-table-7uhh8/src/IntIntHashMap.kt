import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Int-to-Int hash map with open addressing and linear probes.
 * @author Gordienko Nikita
 */
class IntIntHashMap {
    private var core = AtomicReference(Core(INITIAL_CAPACITY))

    /**
     * Returns value for the corresponding key or zero if this key is not present.
     *
     * @param key a positive key.
     * @return value for the corresponding or zero if this key is not present.
     * @throws IllegalArgumentException if key is not positive.
     */
    operator fun get(key: Int): Int {
        require(key > 0) { "Key must be positive: $key" }
        return toValue(core.get().getInternal(key))
    }

    /**
     * Changes value for the corresponding key and returns old value or zero if key was not present.
     *
     * @param key   a positive key.
     * @param value a positive value.
     * @return old value or zero if this key was not present.
     * @throws IllegalArgumentException if key or value are not positive, or value is equal to
     * [Integer.MAX_VALUE] which is reserved.
     */
    fun put(key: Int, value: Int): Int {
        require(key > 0) { "Key must be positive: $key" }
        require(isValue(value)) { "Invalid value: $value" }
        return toValue(putAndRehashWhileNeeded(key, value))
    }

    /**
     * Removes value for the corresponding key and returns old value or zero if key was not present.
     *
     * @param key a positive key.
     * @return old value or zero if this key was not present.
     * @throws IllegalArgumentException if key is not positive.
     */
    fun remove(key: Int): Int {
        require(key > 0) { "Key must be positive: $key" }
        return toValue(putAndRehashWhileNeeded(key, DEL_VALUE))
    }

    private fun putAndRehashWhileNeeded(key: Int, value: Int): Int {
        while (true) {
            val oldCore = core.get()
            val oldValue = oldCore.putInternal(key, value)
            if (oldValue != NEEDS_REHASH) return oldValue

            val newCore = oldCore.rehash()
            core.compareAndSet(oldCore, newCore)
        }
    }


    private class Core(capacity: Int) {
        // Pairs of <key, value> here, the actual
        // size of the map is twice as big.
        val map: AtomicIntegerArray = AtomicIntegerArray(2 * capacity)
        val shift: Int
        val next: AtomicReference<Core?> = AtomicReference(null)

        init {
            val mask = capacity - 1
            assert(mask > 0 && mask and capacity == 0) { "Capacity must be power of 2: $capacity" }
            shift = 32 - Integer.bitCount(mask)
        }

        fun getInternal(key: Int): Int {
            var index = index(key)
            var probes = 0

            while (true) {
                val currKey = map.get(index)

                if (currKey == key) break;
                if (currKey == NULL_KEY) return NULL_VALUE
                if (++probes >= MAX_PROBES) return NULL_VALUE
                if (index == 0) index = map.length()
                index -= 2
            }

            // found key
            while (true) {
                var foundVal = map.get(index + 1)

                if (isMoved(foundVal)) {
                    return nextCore().getInternal(key)
                } else if (isFixed(foundVal)) {
                    helpMove(index)
                    continue
                } else return toValue(foundVal)
            }
        }

        fun helpMove(index: Int) {
            val keyToMove = map.get(index)
            val value = map.get(index + 1)
            if (isMoved(value)) return

            val valueToMove = unfix(value)
            var newCore = nextCore()
            var newIndex = -1

            fun findKeyIndex(): Boolean {
                var ncIndex = newCore.index(keyToMove)
                var probes = 0

                while (true) {
                    val currKey = newCore.map.get(ncIndex)
                    if (currKey == keyToMove) {
                        newIndex = ncIndex
                        return true
                    }
                    if (currKey == NULL_KEY) {
                        if (newCore.map.compareAndSet(ncIndex, NULL_KEY, keyToMove)) {
                            newIndex = ncIndex
                            return true
                        }
                        continue
                    }

                    if (++probes >= MAX_PROBES) return false
                    if (ncIndex == 0) ncIndex = newCore.map.length()
                    ncIndex -= 2
                }
            }

            while (!findKeyIndex()) {
                newCore = newCore.rehash()
            }

            newCore.map.compareAndSet(newIndex + 1, 0, valueToMove)
            map.compareAndSet(index + 1, value, MOVED_VALUE)
        }

        fun putInternal(key: Int, value: Int): Int {
            var index = index(key)
            var probes = 0

            while (true) {
                val currKey = map.get(index)
                if (currKey == key) break

                if (currKey == NULL_KEY) {
                    if (value == DEL_VALUE) return NULL_VALUE
                    if (!map.compareAndSet(index, NULL_KEY, key)) {
                        continue
                    }
                    break
                }

                if (++probes >= MAX_PROBES) return NEEDS_REHASH 
                if (index == 0) index = map.length() 
                index -= 2
            }
            
             while (true) {
                val oldValue = map.get(index + 1)

                if (isMoved(oldValue)) {
                    return nextCore().putInternal(key, value)
                } else if (isFixed(oldValue)) {
                    helpMove(index)
                    continue
                } 
                    
                if (map.compareAndSet(index + 1, oldValue, value)) return oldValue
            }
        }


        fun rehash(): Core {
            val newCore = nextCore()
            var index = 0

            while (index < map.length()) {
                val value = map.get(index + 1)

                if (isValue(value)) {
                    if (!map.compareAndSet(index + 1, value, fix(value))) continue
                    helpMove(index)
                } else if (isFixed(value)) {
                    helpMove(index)
                } else if (value == NULL_VALUE || value == DEL_VALUE) {
                    if (!map.compareAndSet(index + 1, value, MOVED_VALUE)) continue
                }

                index += 2
            }

            return newCore
        }

        private fun nextCore(): Core {
            while (true) {
                val existing = next.get()
                if (existing != null) return existing

                val newCore = Core(map.length())
                if (next.compareAndSet(null, newCore)) return newCore
            }
        }


        /**
         * Returns an initial index in map to look for a given key.
         */
        fun index(key: Int): Int = (key * MAGIC ushr shift) * 2
    }
}

private const val MAGIC = -0x61c88647 // golden ratio
private const val INITIAL_CAPACITY = 2 // !!! DO NOT CHANGE INITIAL CAPACITY !!!
private const val MAX_PROBES = 8 // max number of probes to find an item
private const val NULL_KEY = 0 // missing key (initial value)
private const val NULL_VALUE = 0 // missing value (initial value)
private const val DEL_VALUE = Int.MAX_VALUE // mark for removed value
private const val NEEDS_REHASH = -1 // returned by `putInternal` to indicate that rehash is needed
private const val MOVED_VALUE = Int.MIN_VALUE

// Checks is the value is in the range of allowed values
private fun isValue(value: Int): Boolean = value in (1 until DEL_VALUE)

// Converts internal value to the public results of the methods
private fun toValue(value: Int): Int = if (isValue(value)) value else 0

private fun isMoved(value: Int): Boolean = value == MOVED_VALUE

private fun isFixed(value: Int): Boolean = !isMoved(value) && value < 0

private fun fix(value: Int): Int = if (value > 0) value * -1 else value

private fun unfix(value: Int): Int = if (value < 0) value * -1 else value