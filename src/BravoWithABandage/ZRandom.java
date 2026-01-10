package BravoWithABandage;

public class ZRandom {
    public static int state;

    public static int rand() {
        // xorshift32
        state ^= state << 13;
        state ^= state >> 17;
        state ^= state << 15;
        return state & 2147483647;
    }

    public static int randInt(int bound) {
        return rand() % bound;
    }
}