package tech.kayys.numou.product.spi.capability;

/** Immutable semantic version for a capability contract. */
public record CapabilityVersion(int major, int minor, int patch)
        implements Comparable<CapabilityVersion> {

    public CapabilityVersion {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("Capability version parts cannot be negative");
        }
    }

    @Override
    public int compareTo(CapabilityVersion other) {
        int result = Integer.compare(major, other.major);
        if (result == 0) result = Integer.compare(minor, other.minor);
        if (result == 0) result = Integer.compare(patch, other.patch);
        return result;
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
