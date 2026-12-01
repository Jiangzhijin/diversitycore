package net.aquiferic.diversitycore.api.machine;

/** Base storage capacity in FE and shared per-machine transfer limits in FE/t. */
public record EnergySpec(long capacity, int maxInput, int maxOutput) {
    public EnergySpec {
        if (capacity < 0 || maxInput < 0 || maxOutput < 0) {
            throw new IllegalArgumentException("Energy values must be non-negative");
        }
    }

    public static final class Builder {
        private long capacity;
        private int maxInput;
        private int maxOutput;
        private boolean acceptsEnergy = true;
        private boolean suppliesEnergy = true;

        public Builder capacity(long value) { capacity = value; return this; }
        public Builder maxInput(int value) { maxInput = value; return this; }
        public Builder maxOutput(int value) { maxOutput = value; return this; }
        public Builder acceptsEnergy(boolean value) { acceptsEnergy = value; return this; }
        public Builder suppliesEnergy(boolean value) { suppliesEnergy = value; return this; }

        public boolean acceptsEnergy() { return acceptsEnergy; }
        public boolean suppliesEnergy() { return suppliesEnergy; }
        public EnergySpec build() { return new EnergySpec(capacity, maxInput, maxOutput); }
    }
}
