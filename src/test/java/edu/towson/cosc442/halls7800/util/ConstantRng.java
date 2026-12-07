package edu.towson.cosc442.halls7800.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Test double for {@link Rng} that always gives the lowest possible value, or always the highest.
 * Use it where the code under test makes many rolls whose exact sequence does not matter, such as
 * item generation: every choice is then the first option, or the last.
 */
public final class ConstantRng implements Rng {

    private final boolean highest;
    private final List<Integer> bounds = new ArrayList<>();

    private ConstantRng(boolean highest) {
        this.highest = highest;
    }

    /** @return a generator whose every roll is the lowest possible: 0, the first item, a chance that succeeds */
    public static ConstantRng lowest() {
        return new ConstantRng(false);
    }

    /** @return a generator whose every roll is the highest possible: bound - 1, the last item, a chance that fails */
    public static ConstantRng highest() {
        return new ConstantRng(true);
    }

    @Override
    public int nextInt(int bound) {
        bounds.add(bound);
        return highest ? bound - 1 : 0;
    }

    @Override
    public long nextLong() {
        return highest ? Long.MAX_VALUE : 0L;
    }

    @Override
    public double nextDouble() {
        return highest ? 0.999 : 0.0;
    }

    /** @return the bound of every {@link #nextInt(int)} call so far, in order */
    public List<Integer> bounds() {
        return List.copyOf(bounds);
    }

    /**
     * @param bound a bound
     * @return how many rolls so far had that bound
     */
    public long rollsWithBound(int bound) {
        return bounds.stream().filter(b -> b == bound).count();
    }
}
