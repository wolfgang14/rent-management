package com.example.rentmanagement.data.repository

import com.example.rentmanagement.data.local.entity.ChargeStatus
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity

data class PaymentAllocation(
    val updatedCharges: List<LedgerChargeEntity>,
    val appliedAmount: Long,
    val unappliedCredit: Long,
)

object FifoPaymentAllocator {
    fun allocate(
        charges: List<LedgerChargeEntity>,
        paymentAmount: Long,
    ): PaymentAllocation {
        require(paymentAmount >= 0) { "Payment amount cannot be negative" }
        charges.forEach {
            require(it.amountDue >= 0 && it.amountPaid in 0L..it.amountDue) {
                "Charge ${it.id} has invalid amounts"
            }
            val expectedStatus = when {
                it.amountPaid == it.amountDue -> ChargeStatus.PAID
                it.amountPaid == 0L -> ChargeStatus.UNPAID
                else -> ChargeStatus.PARTIALLY_PAID
            }
            require(it.status == expectedStatus) {
                "Charge ${it.id} status does not match its paid amount"
            }
        }

        var remaining = paymentAmount
        val changed = mutableListOf<LedgerChargeEntity>()
        charges.asSequence()
            .filter { it.amountDue > it.amountPaid }
            .sortedWith(compareBy<LedgerChargeEntity>({ it.dueDate }, { it.id }))
            .forEach { charge ->
                if (remaining > 0) {
                    val amountToApply = minOf(charge.amountDue - charge.amountPaid, remaining)
                    val paid = charge.amountPaid + amountToApply
                    changed += charge.copy(
                        amountPaid = paid,
                        status = if (paid == charge.amountDue) {
                            ChargeStatus.PAID
                        } else {
                            ChargeStatus.PARTIALLY_PAID
                        },
                    )
                    remaining -= amountToApply
                }
            }
        return PaymentAllocation(changed, paymentAmount - remaining, remaining)
    }
}

data class CheckoutSettlement(
    val unpaidDues: Long,
    val damageCharges: Long,
    val advanceCreditApplied: Long,
    val depositApplied: Long,
    val securityDepositRefund: Long,
    val advanceCreditRefund: Long,
    val refundDue: Long,
    val remainingBalanceDue: Long,
)

object CheckoutSettlementCalculator {
    fun calculate(
        securityDeposit: Long,
        unpaidDues: Long,
        damageCharges: Long = 0,
        advanceCredit: Long = 0,
    ): CheckoutSettlement {
        require(securityDeposit >= 0) { "Security deposit cannot be negative" }
        require(unpaidDues >= 0) { "Unpaid dues cannot be negative" }
        require(damageCharges >= 0) { "Damage charges cannot be negative" }
        require(advanceCredit >= 0) { "Advance credit cannot be negative" }

        val totalCharges = Math.addExact(unpaidDues, damageCharges)
        val advanceApplied = minOf(totalCharges, advanceCredit)
        val advanceRefund = advanceCredit - advanceApplied
        val dueBeforeDeposit = totalCharges - advanceApplied
        val depositApplied = minOf(securityDeposit, dueBeforeDeposit)
        val depositRefund = securityDeposit - depositApplied
        return CheckoutSettlement(
            unpaidDues = unpaidDues,
            damageCharges = damageCharges,
            advanceCreditApplied = advanceApplied,
            depositApplied = depositApplied,
            securityDepositRefund = depositRefund,
            advanceCreditRefund = advanceRefund,
            refundDue = Math.addExact(depositRefund, advanceRefund),
            remainingBalanceDue = dueBeforeDeposit - depositApplied,
        )
    }
}
