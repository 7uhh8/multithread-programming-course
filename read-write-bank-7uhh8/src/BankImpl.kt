

import java.util.concurrent.locks.ReentrantReadWriteLock/**
 * Bank implementation.
 *
 * :TODO: This implementation has to be made thread-safe.
 *
 * @author Gordienko Nikita
 */
class BankImpl(n: Int) : Bank {
    private val accounts: Array<Account> = Array(n) { Account() }

    override val accountsCount: Int
        get() = accounts.size

    /**
     * :TODO: This method has to be made thread-safe.
     */
    override fun amount(id: Int): Long {
        val account = accounts[id]
        try {
            account.lock.readLock().lock()
            return account.amount
        } finally {
            account.lock.readLock().unlock()
        }
    }

    /**
     * :TODO: This method has to be made thread-safe.
     */
    override val totalAmount: Long
    get() {
        try {
            for (i in accounts.indices) {
                accounts[i].lock.readLock().lock()
            }

            return accounts.sumOf { it.amount }
        } finally {
            for (i in accounts.indices.reversed()) {
                accounts[i].lock.readLock().unlock()
            }
        }
    }

    /**
     * :TODO: This method has to be made thread-safe.
     */
    override fun deposit(id: Int, amount: Long): Long {
        require(amount > 0) { "Invalid amount: $amount" }
        val account = accounts[id]

        try {
            account.lock.writeLock().lock()
            check(amount <= Bank.MAX_AMOUNT && account.amount + amount <= Bank.MAX_AMOUNT) { "Overflow" }
            account.amount += amount
            return account.amount
        } finally {
            account.lock.writeLock().unlock()
        } 
    }

    /**
     * :TODO: This method has to be made thread-safe.
     */
    override fun withdraw(id: Int, amount: Long): Long {
        require(amount > 0) { "Invalid amount: $amount" }

        val account = accounts[id]
        try {
            account.lock.writeLock().lock()
            check(account.amount - amount >= 0) { "Underflow" }
            account.amount -= amount
            return account.amount
        } finally {
            account.lock.writeLock().unlock()
        }
    }

    /**
     * :TODO: This method has to be made thread-safe.
     */
    override fun transfer(fromId: Int, toId: Int, amount: Long) {
        require(amount > 0) { "Invalid amount: $amount" }
        require(fromId != toId) { "fromId == toId" }

        val i = minOf(fromId, toId)
        val j = maxOf(fromId, toId)

        val from = accounts[fromId]
        val to = accounts[toId]

        try {
            accounts[i].lock.writeLock().lock()
            accounts[j].lock.writeLock().lock()

            check(amount <= from.amount) { "Underflow" }
            check(amount <= Bank.MAX_AMOUNT && to.amount + amount <= Bank.MAX_AMOUNT) { "Overflow" }

            from.amount -= amount
            to.amount += amount
        } finally {
            accounts[j].lock.writeLock().unlock()
            accounts[i].lock.writeLock().unlock()
        }
    }

    /**
     * :TODO: This method has to be made thread-safe.
     */
    override fun consolidate(fromIds: List<Int>, toId: Int) {
        require(fromIds.isNotEmpty()) { "empty fromIds" }
        require(fromIds.distinct() == fromIds) { "duplicates in fromIds" }
        require(toId !in fromIds) { "toId in fromIds" }

        val full = (fromIds + toId).sorted()
        val fromList = fromIds.map { accounts[it] }
        val to = accounts[toId]

        try {
            for (id in full) {
                accounts[id].lock.writeLock().lock()
            }

            val amount = fromList.sumOf { it.amount }
            check(to.amount + amount <= Bank.MAX_AMOUNT) { "Overflow" }
            for (from in fromList) from.amount = 0
            to.amount += amount
        } finally {
            for (id in full.reversed()) {
                accounts[id].lock.writeLock().unlock()
            }
        }
    }

    /**
     * Private account data structure.
     */
    class Account {
        /**
         * Amount of funds in this account.
         */
        var amount: Long = 0
        var lock: ReentrantReadWriteLock = ReentrantReadWriteLock()
    }
}
