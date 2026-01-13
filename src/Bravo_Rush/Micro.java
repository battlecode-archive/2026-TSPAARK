package Bravo_Rush;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;

/**
 * Interface to define movement behavior for the Motion class.
 */
@FunctionalInterface
public interface Micro {
    /**
     * <b>Micro function</b> - Weights movement in each direction and returns a set of weights and
     * turning instructions for each direction.<br>
     * Scores and instructions are returned as a length-19 array of weights for moving in each
     * direction, mapped the same as <code>G.ALL_DIRECTIONS</code>, with 9 turn directions and a turn
     * instruction at the end.<br>
     * 
     * <pre>
     * [N, NE, E, SE, S, SW, W, NW, C, N, NE, E, SE, S, SW, W, NW, C, INST]
     *  ┖───────────────────────────┚  ┖───────────────────────────┚  ┖──┚
     *        Move Scores (0-8)            Turn Directions (9-17)   Turn Instruction (18)
     * </pre>
     * 
     * The move scores weight the desirability of moving in each direction, and the highest score is
     * picked by <code>Motion.microMove</code>, with a random tiebreaker.<br>
     * The turn instructions define a direction ordinal (from <code>G.ALL_DIRECTIONS</code>) to turn in
     * if its corresponding move direction is chosen. The last instruction controls turning behavior:
     * <code>0</code> = turn before moving, and <code>1</code> = turn after moving.<br>
     *
     * @param d Pathfinding direction
     * @param dest Destination location
     * @return Array of weights and turn instructions.
     * @throws GameActionException
     */
    public int[] micro(Direction d, MapLocation dest) throws GameActionException;
}
