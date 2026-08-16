/**
 * В теле класса решения разрешено использовать только переменные делегированные в класс RegularInt.
 * Нельзя volatile, нельзя другие типы, нельзя блокировки, нельзя лазить в глобальные переменные.
 *
 * @author Gordienko Nikita
 */
class Solution : MonotonicClock {
    // right copy
    private var c1 by RegularInt(0) // h
    private var c2 by RegularInt(0) // m
    private var c3 by RegularInt(0) // s

    // left copy
    private var d1 by RegularInt(0) // h
    private var d2 by RegularInt(0) // m
    private var d3 by RegularInt(0) // s

    override fun write(time: Time) {
        // write left-to-right
        d1 = time.d1
        d2 = time.d2
        d3 = time.d3

        // write right-to-left
        c3 = time.d3
        c2 = time.d2
        c1 = time.d1
    }

    override fun read(): Time {
        val r1 = c1
        val r2 = c2
        val r3 = c3

        val l3 = d3
        val l2 = d2
        val l1 = d1

        if (r1 == l1 && r2 == l2) {
            return Time(l1, l2, l3)
        }

        if (r1 == l1) {
            return Time(l1, l2, 0)
        }

        return Time(l1, 0, 0)
    }
}