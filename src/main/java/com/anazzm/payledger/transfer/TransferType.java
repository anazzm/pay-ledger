package com.anazzm.payledger.transfer;

public enum TransferType {
    /** From one user to another. */
    PAYMENT,
    /** From the treasury to a user. */
    DEPOSIT,
    /** Sends an earlier transfer back. */
    REVERSAL
}
