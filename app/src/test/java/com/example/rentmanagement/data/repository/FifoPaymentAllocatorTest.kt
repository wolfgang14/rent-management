package com.example.rentmanagement.data.repository

import com.example.rentmanagement.data.local.entity.ChargeStatus
import com.example.rentmanagement.data.local.entity.ChargeType
import com.example.rentmanagement.data.local.entity.LedgerChargeEntity
import java.time.LocalDate
import org.testng.Assert.assertEquals
import org.testng.annotations.Test

class FifoPaymentAllocatorTest {
    @Test
    fun `partial payment is applied to oldest charge first`() {
        val olderCharge = charge(id = 1, amountDue = 100, dueDate = LocalDate.of(2026, 1, 1))
        val newerCharge = charge(id = 2, amountDue = 80, dueDate = LocalDate.of(2026, 2, 1))

        val allocation = FifoPaymentAllocator.allocate(
            charges = listOf(newerCharge, olderCharge),
            paymentAmount = 130,
        )

        assertEquals(allocation.updatedCharges.map { it.id }, listOf(1L, 2L))
        assertEquals(allocation.updatedCharges[0].amountPaid, 100L)
        assertEquals(allocation.updatedCharges[0].status, ChargeStatus.PAID)
        assertEquals(allocation.updatedCharges[1].amountPaid, 30L)
        assertEquals(allocation.updatedCharges[1].status, ChargeStatus.PARTIALLY_PAID)
        assertEquals(allocation.appliedAmount, 130L)
        assertEquals(allocation.unappliedCredit, 0L)
    }

    @Test
    fun `payment fully settles all charges and carries excess as credit`() {
        val firstCharge = charge(id = 1, amountDue = 100, dueDate = LocalDate.of(2026, 1, 1))
        val secondCharge = charge(id = 2, amountDue = 80, dueDate = LocalDate.of(2026, 2, 1))

        val allocation = FifoPaymentAllocator.allocate(
            charges = listOf(firstCharge, secondCharge),
            paymentAmount = 250,
        )

        assertEquals(allocation.updatedCharges.map { it.status }, listOf(ChargeStatus.PAID, ChargeStatus.PAID))
        assertEquals(allocation.updatedCharges.sumOf { it.amountPaid }, 180L)
        assertEquals(allocation.appliedAmount, 180L)
        assertEquals(allocation.unappliedCredit, 70L)
    }

    @Test
    fun `checkout settlement applies advance then deposit and reports refund`() {
        val settlement = CheckoutSettlementCalculator.calculate(
            securityDeposit = 1_000,
            unpaidDues = 700,
            damageCharges = 200,
            advanceCredit = 100,
        )

        assertEquals(settlement.advanceCreditApplied, 100L)
        assertEquals(settlement.depositApplied, 800L)
        assertEquals(settlement.securityDepositRefund, 200L)
        assertEquals(settlement.advanceCreditRefund, 0L)
        assertEquals(settlement.refundDue, 200L)
        assertEquals(settlement.remainingBalanceDue, 0L)
    }

    private fun charge(
        id: Long,
        amountDue: Long,
        dueDate: LocalDate,
    ) = LedgerChargeEntity(
        id = id,
        tenantId = 10,
        propertyId = 20,
        type = ChargeType.MONTHLY_RENT,
        description = "Rent",
        amountDue = amountDue,
        dueDate = dueDate,
        billingMonthYear = "2026-01",
    )
}
