package com.francisco.trms.models;

/**
 * Every status a request can be in. Stored as text (e.g. "PENDING") so the database stays
 * readable, and the database has a CHECK constraint with the same list (see V2 migration).
 */
public enum ReimbursementStatus {
    PENDING,
    APPROVED,
    REJECTED
}
