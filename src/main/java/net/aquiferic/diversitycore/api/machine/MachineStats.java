package net.aquiferic.diversitycore.api.machine;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;

/** Immutable base or effective stats. Additional stats use IDs owned by the declaring mod. */
public record MachineStats(Map<Identifier, Long> values) {
    public static final Identifier CAPACITY = Identifier.parse("diversitycore:energy_capacity");
    public static final Identifier MAX_INPUT = Identifier.parse("diversitycore:max_energy_input");
    public static final Identifier MAX_OUTPUT = Identifier.parse("diversitycore:max_energy_output");

    public MachineStats {
        values = Map.copyOf(values);
        values.forEach((id, value) -> {
            if (value < 0 || value > limit(id)) {
                throw new IllegalArgumentException("Invalid value for " + id + ": " + value);
            }
        });
    }

    public long get(Identifier id) {
        Long value = values.get(id);
        if (value == null) throw new IllegalArgumentException("Undeclared machine stat " + id);
        return value;
    }

    public EnergySpec energy() {
        return new EnergySpec(get(CAPACITY), Math.toIntExact(get(MAX_INPUT)), Math.toIntExact(get(MAX_OUTPUT)));
    }

    private static long limit(Identifier id) {
        return id.equals(MAX_INPUT) || id.equals(MAX_OUTPUT) ? Integer.MAX_VALUE : Long.MAX_VALUE;
    }

    /** Contributions are resolved in the order override, add, multiply, then round and clamp. */
    public static final class Modifiers {
        private final MachineStats base;
        private final Map<Identifier, Long> overrides = new LinkedHashMap<>();
        private final Map<Identifier, BigInteger> additions = new LinkedHashMap<>();
        private final Map<Identifier, BigDecimal> factors = new LinkedHashMap<>();

        public Modifiers(MachineStats base) { this.base = base; }

        public void override(Identifier id, long value) {
            base.get(id);
            overrides.put(id, value);
        }

        public void add(Identifier id, long value) {
            base.get(id);
            additions.merge(id, BigInteger.valueOf(value), BigInteger::add);
        }

        public void multiply(Identifier id, double factor) {
            base.get(id);
            if (!Double.isFinite(factor) || factor < 0) {
                throw new IllegalArgumentException("Expected a finite non-negative factor for " + id);
            }
            factors.merge(id, BigDecimal.valueOf(factor), BigDecimal::multiply);
        }

        public MachineStats resolve() {
            var resolved = new LinkedHashMap<>(base.values);
            for (var entry : base.values.entrySet()) {
                Identifier id = entry.getKey();
                if (!overrides.containsKey(id) && !additions.containsKey(id) && !factors.containsKey(id)) continue;
                var sum = BigInteger.valueOf(overrides.getOrDefault(id, entry.getValue()))
                    .add(additions.getOrDefault(id, BigInteger.ZERO));
                var result = new BigDecimal(sum).multiply(factors.getOrDefault(id, BigDecimal.ONE));
                resolved.put(id, result.max(BigDecimal.ZERO).min(BigDecimal.valueOf(limit(id)))
                    .setScale(0, RoundingMode.HALF_UP).longValueExact());
            }
            return new MachineStats(resolved);
        }
    }
}
