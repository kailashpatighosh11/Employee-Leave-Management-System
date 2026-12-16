package com.company.leavemanagement.entity;

public enum LeaveType {
    ANNUAL(true),
    SICK(true),
    CASUAL(true),
    UNPAID(false);

    private final boolean balanceTracked;

    LeaveType(boolean balanceTracked) {
        this.balanceTracked = balanceTracked;
    }

    /**
     * Returns whether this leave type consumes from an annual quota balance.
     */
    public boolean isBalanceTracked() {
        return balanceTracked;
    }
}

