package com.anazzm.payledger.user;

public enum Role {
    /** Owns a wallet and sends money. */
    USER,
    /** Can look at any account but change nothing. */
    SUPPORT,
    /** Can deposit, freeze, reverse and change roles. */
    ADMIN
}
