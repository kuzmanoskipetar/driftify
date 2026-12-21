package com.driftify.payment.model.enumeration;

public enum RefundState {
    REQUESTED,
    PENDING,
    REQUIRES_ACTION,
    SUCCEEDED,
    FAILED,
    CANCELLED
}
