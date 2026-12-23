package com.anazzm.payledger.transfer;

/** {@code replayed} is true when the key had already been used and no money moved this time. */
public record TransferResult(TransferResponse transfer, boolean replayed) {
}
