package Vesta_v0_nav;

public class Random {
    public static int state;

    public static int rand() {
        // xorshift32
        state ^= state << 13;
        state ^= state >> 17;
        state ^= state << 15;
        return state & 2147483647;
    }
}