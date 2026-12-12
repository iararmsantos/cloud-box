package com.dgb.cloudbox.entity;

public enum VmStatus {
    RUNNING, STOPPED, PROVISIONING;

    /**
     * Allowed Vm Status transitions.
     *
     * @return true or false
     */
    public boolean canTransitionTo(VmStatus target) {
        return switch (this) {
            case PROVISIONING, RUNNING -> target == STOPPED;
            case STOPPED      -> target == RUNNING || target == PROVISIONING;
        };
    }
}
