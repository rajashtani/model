package com.bank.issuerservices.authz.model;

/**
 * Standard policy actions evaluated by OPA.
 */
public enum Action {
    READ,
    CREATE,
    UPDATE,
    DELETE,
    APPROVE,
    EXPORT
}
