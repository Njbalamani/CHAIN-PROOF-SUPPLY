package com.chainproof.domain.enums;

public enum RoleName {
    PLATFORM_ADMIN,
    ORG_ADMIN,
    SUPPLY_CHAIN_OPERATOR,
    AUDITOR,
    VERIFIER;

    public String authority() {
        return "ROLE_" + name();
    }
}
