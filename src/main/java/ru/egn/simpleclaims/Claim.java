package ru.egn.simpleclaims;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Приват: участок по X/Z в определённом измерении. Высота не ограничена. */
public class Claim {
    public String name;
    public UUID owner;
    public Set<UUID> members = new HashSet<>();
    public String dimension;
    public int minX, minZ, maxX, maxZ;

    public boolean contains(String dim, int x, int z) {
        return dimension.equals(dim) && x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean overlaps(Claim other) {
        return dimension.equals(other.dimension)
                && minX <= other.maxX && maxX >= other.minX
                && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public boolean isOwner(UUID id) {
        return owner.equals(id);
    }

    public boolean canEdit(UUID id) {
        return isOwner(id) || members.contains(id);
    }
}
