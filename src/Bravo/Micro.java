package Bravo;

import battlecode.common.Direction;
import battlecode.common.MapLocation;

@FunctionalInterface
public interface Micro {
    /**
     * Micro function - returns weights of moving each direction, where highest weight is movement
     * direction. Can be chained using the weights.
     *
     * @param d Pathfinding direction
     * @param dest Destination location
     * @return Length-11 array of weights for moving in each direction, mapped the same as
     *         G.ALL_DIRECTIONS, with two turn instructions at the end. The first is the turn direction
     *         (CENTER if not turning) and the second controls turning before (0) or after (1) moving.
     *         If the second instruction is 2, the turn direction should be the final movement direction
     *         (microMove chooses randomly if there is a tie, so getting this consistent requires this).
     * @throws Exception
     */
    public int[] micro(Direction d, MapLocation dest) throws Exception;
}
