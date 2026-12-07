package com.chainproof.domain.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ordered supply chain lifecycle. Transitions are forward-only and validated by the
 * lifecycle service. Re-inspection at QUALITY_INSPECTION is permitted; all other
 * transitions must advance exactly one stage.
 */
public enum LifecycleStage {
    RAW_MATERIAL_PROCUREMENT(1),
    MANUFACTURING(2),
    QUALITY_INSPECTION(3),
    PACKAGING(4),
    WAREHOUSE_ENTRY(5),
    SHIPMENT_DISPATCH(6),
    DISTRIBUTOR_RECEIPT(7),
    RETAILER_RECEIPT(8),
    FINAL_VERIFICATION(9);

    private final int order;

    LifecycleStage(int order) {
        this.order = order;
    }

    public int order() {
        return order;
    }

    public Set<LifecycleStage> allowedNext() {
        if (this == QUALITY_INSPECTION) {
            return EnumSet.of(MANUFACTURING, QUALITY_INSPECTION, PACKAGING);
        }
        for (LifecycleStage s : values()) {
            if (s.order == this.order + 1) {
                return EnumSet.of(s);
            }
        }
        return Collections.emptySet();
    }

    public boolean canTransitionTo(LifecycleStage next) {
        return allowedNext().contains(next);
    }

    public static LifecycleStage first() {
        return RAW_MATERIAL_PROCUREMENT;
    }
}
