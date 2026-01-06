package Vesta_v0.Utility;

public class Random {
    public int state;

    public Random() {
        this.state = 0;
    }

    public Random(int seed) {
        this.state = seed;
    }

    public int rand() {
        // xorshift32
        state ^= state << 13;
        state ^= state >> 17;
        state ^= state << 15;
        return state & 2147483647;
    }
}