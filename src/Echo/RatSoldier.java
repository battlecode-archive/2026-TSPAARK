package Echo;

import battlecode.common.*;

public class RatSoldier {
    public static final boolean ENABLE_INDICATORS = true;
    public static final boolean ENABLE_CAT_MICRO_INDICATORS = false;
    public static final boolean ENABLE_THROW_MICRO_INDICATORS = false;

    /**
     * State machine of rat soldier.<br>
     * For all modes, the rat will prioritize returning to a king if it has too much cheese, and check
     * for cats/rats nearby to engage in combat. Rats also pick up all cheese they happen to walk over.
     * At the end of a turn, rats will squeak any new POI (or combat info for combat)
     */
    private enum Mode {
        /**
         * Initial explore mode. Picks a cardinal direction from the king and then moves in that direction
         * for about 15 turns or 10 distance, then returns to the king.
         */
        EXPLORE_CARDINAL(0, 180, 0, "EXP_C"), // green
        /**
         * General exploration. Rats that enter this mode pick a random location they haven't seen in a
         * while and is also far from known mines and rat kings. As the game continues, the expected
         * explored percentage increases to encourage more complete exploring. Will also prioritize
         * predicted mines from symmetry to try and find the map symmetry.
         */
        EXPLORE(0, 255, 0, "EXP"), // lime
        /**
         * If a cheese is seen while exploring, head towards that cheese for a few turns to check if there's
         * a new mine nearby.
         */
        SCOUT_CHEESE(255, 255, 150, "SCT"), // pale yellow
        /**
         * Pick a known cheese mine and go there. Prefers going to mines it has been to before and collected
         * cheese within the turn limit, and tries to check a different mine every time otherwise.
         */
        ECON_MINE(0, 255, 255, "ECON_M"), // cyan
        /**
         * Run around a mine and collect the BIG CHEESE
         */
        ECON_COLLECT(0, 180, 180, "ECON_C"), // dark cyan
        /**
         * Return to the nearest king after exploring or gathering cheese. Will transfer cheese and squeak
         * all new POI information to the king when it reaches it.
         */
        RETURN_KING(255, 255, 0, "RET"), // yellow
        /**
         * Fighting. Idk it has micro and things and it's complicated. Also overrides POI squeaks to give
         * allied rats greater situational awareness.
         */
        COMBAT(255, 0, 0, "ATK"), // red
        /**
         * Move to a location squeaked by a friendly rat in combat.
         */
        GOTO_SQUEAKED_TARGET(255, 165, 0, "GOTO_SQ"), // orange
        /**
         * Attack a cat when it's doing its waypoints. Follows the cat and attacks it until it starts
         * turning when it reaches a waypoint.
         */
        COMBAT_CAT(255, 0, 200, "ATK_C"), // scarlet
        /**
         * Defend kings when their distress flag is high. Rats within a certain radius of the king will
         * enter this mode and path to the king, where they will eventually enter combat.
         */
        DEFEND(255, 0, 255, "DEF"), // magenta
        /**
         * Attempt to create as many kings as possible through coordination with other rats. Rats read new
         * king location from shared array and head there, the first rat that reaches the location (or sees
         * it) sits on the center. If the location is obstructed, rats spreadRandomly() until one starts
         * broadcasting KING_NUCLEUS squeaks. Any rat that hears a KING_NUCLEUS squeak will override its
         * target location. Rats avoid moving within the 3x3 range normally (micro), but will move into the
         * 3x3 range if there's <7 rats + if somehow there's >7 they will move out
         */
        CREATE_KING(0, 0, 255, "KING"); // blue

        // NOTE: New king location indicators are orange (255, 180, 0) and (255, 100, 0)

        public final int r, g, b;
        public final String shortname;

        Mode(int r, int g, int b, String shortname) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.shortname = shortname;
        }
    }

    private static Mode mode = Mode.EXPLORE_CARDINAL;

    public static void run() throws GameActionException {
        runPre();
        G.indicatorString.append("PRE=").append(Clock.getBytecodeNum()).append(' ');
        G.indicatorString.append("CHK_").append(mode.shortname).append(' ');
        switch (mode) {
            case EXPLORE_CARDINAL -> checkExploreCardinal();
            case EXPLORE -> checkExplore();
            case SCOUT_CHEESE -> checkScoutCheese();
            case ECON_MINE -> checkEconMine();
            case ECON_COLLECT -> checkEconCollect();
            case RETURN_KING -> checkReturnKing();
            case GOTO_SQUEAKED_TARGET -> checkGotoSqueakedTarget();
            case COMBAT -> checkCombat();
            case COMBAT_CAT -> checkCombatCat();
            case DEFEND -> checkDefend();
            case CREATE_KING -> checkCreateKing();
        }
        G.indicatorString.append("CHK=").append(Clock.getBytecodeNum()).append(' ');
        G.indicatorString.append(mode.shortname).append(' ');
        switch (mode) {
            case EXPLORE_CARDINAL -> runExploreCardinal();
            case EXPLORE -> runExplore();
            case SCOUT_CHEESE -> runScoutCheese();
            case ECON_MINE -> runEconMine();
            case ECON_COLLECT -> runEconCollect();
            case RETURN_KING -> runReturnKing();
            case GOTO_SQUEAKED_TARGET -> runGotoSqueakedTarget();
            case COMBAT -> runCombat();
            case COMBAT_CAT -> runCombatCat();
            case DEFEND -> runDefend();
            case CREATE_KING -> runCreateKing();
        }
        G.indicatorString.append("RUN=").append(Clock.getBytecodeNum()).append(' ');
        runPost();
        G.indicatorString.append("POST=").append(Clock.getBytecodeNum()).append(' ');
    }

    /* -------- COMMON -------- */

    // maximum cheese to avoid rats with really large movement cooldown
    public static final int CHEESE_RETURN_THRESH = 40;
    private static MapLocation kingLocation;
    private static int[] opponentRatHistory = new int[3];
    private static int opponentHistoryIndex = 0;

    private static void tryPickupCheese() throws GameActionException {
        MapLocation loc;
        for (int i = 8; --i >= 0;) {
            if (G.rc.canPickUpCheese(loc = G.me.add(G.DIRECTIONS[i]))) {
                G.rc.pickUpCheese(loc);
            }
        }
    }

    /* -------- PRE -------- */

    private static void runPre() throws GameActionException {
        kingLocation = G.spawn;
        // check for a nearby king in the allyRobots list
        if (G.allyKings.size() > 0) {
            kingLocation = G.allyKings.get(0).location;
        }
        // if no king is nearby, get the location from the shared array
        MapLocation closest = Comms.kings[0];
        if (kingLocation == G.spawn && closest != null) {
            int closestDist = G.me.distanceSquaredTo(closest);
            int dist;
            for (int i = 1; i < Comms.kingCount; i++) {
                dist = G.me.distanceSquaredTo(Comms.kings[i]);
                if (dist < closestDist) {
                    closest = Comms.kings[i];
                    closestDist = dist;
                }
            }
            kingLocation = closest;
        }

        // track number of opponents
        opponentRatHistory[opponentHistoryIndex++] = G.opponentRobots.length;
        opponentHistoryIndex %= 3;

        // TOO MUCH CHEESE
        if (G.rc.getRawCheese() >= CHEESE_RETURN_THRESH) {
            mode = Mode.RETURN_KING;
        }

        // reverse priority
        Mode now = mode;
        if (mode != Mode.COMBAT && Comms.inCombatTarget != null) {
            mode = Mode.GOTO_SQUEAKED_TARGET;
        }
        checkCreateKingConditions();
        checkDefendConditions();
        checkCombatCatConditions();
        checkCombatConditions();
        if (mode != now) {
            G.indicatorString.append("PRE->").append(mode.shortname).append(' ');
        }

        tryPickupCheese();
    }

    /* -------- CARDINAL EXPLORE -------- */

    public static final int C_EXPL_DIST = 10;
    public static final int C_EXPL_TIME = 15;
    private static MapLocation cardinalExploreTarget;

    private static void checkExploreCardinal() throws GameActionException {
        // don't cardinal explore later
        if (G.roundSpawned > 15) {
            resetToExploreOrEcon();
            return;
        }

        // return if really far (its probably safe)
        if (G.me.x <= 2 || G.me.x >= G.mapWidth - 3 || G.me.y <= 2 || G.me.y >= G.mapHeight - 3 || G.round - G.roundSpawned > C_EXPL_TIME) {
            mode = Mode.RETURN_KING;
            checkReturnKing();
            return;
        }

        // king will spawn rat facing in direction it wants and we get the target first turn
        if (cardinalExploreTarget == null) {
            cardinalExploreTarget = G.translateByStepsCount(G.me, G.rc.getDirection(), 10);
        }
        if (G.me.distanceSquaredTo(cardinalExploreTarget) <= 5) {
            mode = Mode.RETURN_KING;
            checkReturnKing();
        }
    }

    private static void runExploreCardinal() throws GameActionException {
        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;

        Motion.bugnavTowards(cardinalExploreTarget, Motion.lookbackMicro);

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, cardinalExploreTarget, mode.r, mode.g, mode.b);
        }
    }

    /* -------- EXPLORE -------- */

    public static final int EXPL_PASS_DIRT_CHEESE_THRESH = 500; // OPTNET_PARAM
    // avoid sending way too many rats back to the king
    public static final int EXPL_POI_IMMEDIATE_RETURN_BOT_THRESH = 1;
    // avoid exploring near explored locations
    public static final int EXPL_HISTORY_SIZE = 5;
    // expect to have explored log(x/500+1) * (base + areascale * maparea) proportion of the map
    public static final double EXPL_EXPECTED_AREA_SCALE_BASE = 0.15;
    public static final double EXPL_EXPECTED_AREA_SCALE_MAP_AREA = 0.0001;
    // random chance that allows criteria to put the rat in explore mode (0-100)
    public static final int EXPL_EXPECTED_AREA_IMPORTANCE = 10;
    public static final int EXPL_UNCHECKED_SYMMETRY_IMPORTANCE = 10;
    // randomly put bot in explore, more random = lower chance
    public static final int EXPL_RANDOM_BASE = 1;
    public static final int EXPL_RANDOM_MINE = 2;
    public static final int EXPL_RANDOM_KING = 10;
    // low amount of rats means less explore, more economy - (n - 1) / n explore rats will econ
    public static final int EXPL_LOW_CHEESE_THRESH = 800;
    public static final int EXPL_LOW_CHEESE_CULL = 4;
    public static final int EXPL_LOW_RATS_THRESH = 12;
    public static final int EXPL_LOW_RATS_CULL = 100;
    // weights for exploration targets
    public static final int EXPL_KING_DIST_WEIGHT = 10;
    public static final int EXPL_MINE_DIST_WEIGHT = 5;
    public static final int EXPL_HIST_DIST_WEIGHT = 20;
    public static final int EXPL_INTERIOR_WEIGHT = 30;
    public static final int EXPL_CENTER_WEIGHT = 30;
    // HEAVILY penalize opponents (we keep throwing our bots into them) also x distance
    public static final int EXPL_OPP_PENALTY = 100;
    // maximum time allowed to explore, based on distance to explore target
    public static final double EXPL_TIME_LIMIT_DIST_MULT = 1.2;
    // hard cap on explore time is sqrt(map area) * this
    public static final double EXPL_TIME_LIMIT_CAP = 0.8;
    private static MapLocation exploreTarget = null;
    private static final ZRingBuffer<MapLocation> previousExploredLocations = new ZRingBuffer<>(10);
    private static int exploreTime = 0;
    private static int exploreTimeLimit;

    // we're just reusing this to avoid excessive reallocation
    private static ZArrayList<MapLocation> exploreSamples = new ZArrayList<>();

    private static void checkExplore() throws GameActionException {
        // we don't want to spammy return too much
        if (POI.seenNewCheeseMine) {
            if (G.allyRobots.size() <= EXPL_POI_IMMEDIATE_RETURN_BOT_THRESH && Comms.heardSqueaks <= EXPL_POI_IMMEDIATE_RETURN_BOT_THRESH) {
                mode = Mode.RETURN_KING;
            } else {
                mode = Mode.ECON_COLLECT;
                setEconCheeseThreshold(exploreTime);
            }
            exploreTarget = null;
            return;
        }

        // if we see a cheese we check if there's a mine in that direction
        MapInfo info;
        int chDist = -1;
        for (int i = G.visibleMapInfos.length; --i >= 0;) {
            if ((info = G.visibleMapInfos[i]).getCheeseAmount() > 0 && !info.hasCheeseMine()) {
                int d = info.getMapLocation().distanceSquaredTo(G.me);
                if (d > chDist) {
                    chDist = -1;
                    scoutingTarget = info.getMapLocation();
                    mode = Mode.SCOUT_CHEESE;
                    return;
                }
            }
        }

        if (exploreTarget == null)
            generateExploreTarget();

        // stop exploring if we can see our target or we're taking too long
        if (G.rc.canSenseLocation(exploreTarget) || exploreTime > exploreTimeLimit) {
            // if we have new mines let's just go back to king
            if (!POI.newCheeseMineQueue.isEmpty()) {
                mode = Mode.RETURN_KING;
                exploreTarget = null;
            } else {
                resetToExploreOrEcon();
            }
            return;
        }

        exploreTime++;

        G.indicatorString.append("T=").append(exploreTime).append('/').append(exploreTimeLimit).append(' ');
    }

    private static void runExplore() throws GameActionException {
        attemptPlaceTrapsOpportunistically();
        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;

        Motion.bugnavTowards(exploreTarget, Motion.lookbackMicro);

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, exploreTarget, mode.r, mode.g, mode.b);
        }
    }

    private static void generateExploreTarget() {
        exploreTarget = null;
        exploreTime = 0;
        // vector from center of map to king
        MapLocation u = G.vecSub(kingLocation, G.mapCenter);
        // randomly sample a few places
        exploreSamples.clear();
        for (int i = 3; --i >= 0;) {
            exploreSamples.add(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)));
        }
        // rats are all picking the same explore location
        switch (ZRandom.randInt(4)) {
            case 0:
                exploreSamples.add(new MapLocation(0, 0));
                break;
            case 1:
                exploreSamples.add(new MapLocation(0, G.mapHeight - 1));
                break;
            case 2:
                exploreSamples.add(new MapLocation(G.mapWidth - 1, 0));
                break;
            case 3:
                exploreSamples.add(new MapLocation(G.mapWidth - 1, G.mapHeight - 1));
        }
        if (POI.symmetry[0])
            for (int i = POI.predictedCheeseMines[0].size(); --i >= 0;) {
                exploreSamples.add(POI.predictedCheeseMines[0].get(i));
            }
        if (POI.symmetry[1])
            for (int i = POI.predictedCheeseMines[1].size(); --i >= 0;) {
                exploreSamples.add(POI.predictedCheeseMines[1].get(i));
            }
        if (POI.symmetry[2])
            for (int i = POI.predictedCheeseMines[2].size(); --i >= 0;) {
                exploreSamples.add(POI.predictedCheeseMines[2].get(i));
            }
        if (ENABLE_INDICATORS) {
            try {
                for (int i = exploreSamples.size(); --i >= 0;) {
                    G.rc.setIndicatorDot(exploreSamples.get(i), 0, 255, 0);
                }
            } catch (GameActionException e) {
            }
        }
        MapLocation best = exploreSamples.get(0);
        double bestScore = Integer.MIN_VALUE;
        int numBest = 0;
        for (MapLocation sample : exploreSamples) {
            double score = 0;
            // weight farther from kings (yes its squared)
            for (int i = Comms.kingCount; --i >= 0;) {
                score += EXPL_KING_DIST_WEIGHT * sample.distanceSquaredTo(Comms.kings[i]);
            }
            // weight farther from known mines (oh boy i hope there isn't an edge case map with 248289374 mines)
            for (int i = POI.cheeseMines.size(); --i >= 0;) {
                score += EXPL_MINE_DIST_WEIGHT * sample.distanceSquaredTo(POI.cheeseMines.get(i));
            }
            // weight farther from previous explored locations
            for (int i = previousExploredLocations.size(); --i >= 0;) {
                score += EXPL_HIST_DIST_WEIGHT * sample.distanceSquaredTo(previousExploredLocations.get(i));
            }
            // OOF OPPONENTS (and make farther opponents worse)
            score -= EXPL_OPP_PENALTY * POI.getOpponentTrackingAtLocation(sample) * G.vecMag(G.vecSub(G.me, sample));
            // weight exploring away from the center in our direction
            // this combats issues with rats only exploring the opposite side of the map
            MapLocation v = G.vecSub(sample, G.mapCenter);
            // take projection of sample onto king, exponentiate to scale like other weights
            double comp = G.vecComp(v, u);
            score += EXPL_INTERIOR_WEIGHT * comp * G.vecMag(v);
            // encourage center control by nuking weights for far stuff
            score -= EXPL_CENTER_WEIGHT * Math.sqrt(sample.distanceSquaredTo(G.mapCenter));
            // microMove moment
            if (score > bestScore) {
                best = sample;
                bestScore = score;
                numBest = 1;
            } else if (score == bestScore && ZRandom.rand() % ++numBest == 0) {
                best = sample;
                bestScore = score;
            }
        }
        exploreTarget = best;
        if (previousExploredLocations.size() == previousExploredLocations.capacity())
            previousExploredLocations.poll();
        previousExploredLocations.offer(best);
        exploreTimeLimit = (int) Math.min((Math.sqrt(G.me.distanceSquaredTo(best)) * EXPL_TIME_LIMIT_DIST_MULT), Math.sqrt(G.mapArea) * EXPL_TIME_LIMIT_CAP);
    }

    private static void resetToExploreOrEcon() {
        // reduce explore ratio the more mines and kings we have
        // also try to explore if insufficent map area explored or unchecked predicted mines
        int randBound = EXPL_RANDOM_BASE + POI.cheeseMines.size() * EXPL_RANDOM_MINE + Comms.kingCount * EXPL_RANDOM_KING;
        double expectedExploreRatio = Math.log((G.round - G.roundSpawned) / 500.0 + 1) * (EXPL_EXPECTED_AREA_SCALE_BASE + G.mapArea * EXPL_EXPECTED_AREA_SCALE_MAP_AREA);
        boolean random = ZRandom.randInt(randBound) == 0;
        boolean hasInsufficientExplore = POI.exploredArea < expectedExploreRatio * G.mapArea;
        boolean hasUncheckedPredictions = (POI.symmetry[0] && !POI.predictedCheeseMines[0].isEmpty()) || (POI.symmetry[1] && !POI.predictedCheeseMines[1].isEmpty()) || (POI.symmetry[2] && !POI.predictedCheeseMines[2].isEmpty());
        G.indicatorString.append("E=").append(POI.exploredArea).append('/').append((int) expectedExploreRatio * G.mapArea).append(' ');
        boolean isExploreByConditions = random || hasInsufficientExplore && ZRandom.randInt(100) < EXPL_EXPECTED_AREA_IMPORTANCE || hasUncheckedPredictions && ZRandom.randInt(100) < EXPL_UNCHECKED_SYMMETRY_IMPORTANCE;
        if (isExploreByConditions && (G.rc.getGlobalCheese() >= EXPL_LOW_CHEESE_THRESH || ZRandom.randInt(EXPL_LOW_CHEESE_CULL) == 0) && (G.getNumRats() >= EXPL_LOW_RATS_THRESH || ZRandom.randInt(EXPL_LOW_RATS_CULL) == 0)) {
            mode = Mode.EXPLORE;
            generateExploreTarget();
        } else {
            mode = Mode.ECON_MINE;
            generateEconTarget();
            // buh
            if (econTarget == null) {
                mode = Mode.EXPLORE;
                generateExploreTarget();
            }
        }
    }

    /* -------- CHEESE MINE SCOUTING -------- */

    private static MapLocation scoutingTarget = null;
    private static int scoutingTime = 0;

    private static void checkScoutCheese() throws GameActionException {
        if (POI.seenNewCheeseMine) {
            if (G.allyRobots.size() <= EXPL_POI_IMMEDIATE_RETURN_BOT_THRESH && Comms.heardSqueaks <= EXPL_POI_IMMEDIATE_RETURN_BOT_THRESH) {
                mode = Mode.RETURN_KING;
            } else {
                mode = Mode.ECON_COLLECT;
            }
            exploreTarget = null;
            return;
        }

        // if taking too long there's no mine
        if (scoutingTime > 4) {
            mode = Mode.EXPLORE;
            if (exploreTarget == null)
                generateExploreTarget();
            scoutingTime = 0;
            return;
        }

        scoutingTime++;
    }

    private static void runScoutCheese() throws GameActionException {
        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;

        Motion.bugnavTowards(scoutingTarget, Motion.lookbackMicro);

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, scoutingTarget, mode.r, mode.g, mode.b);
        }
    }

    /* -------- ECONOMY (MINE + COLLECT) -------- */

    public static final int ECON_PASS_DIRT_CHEESE_THRESH = 300; // OPTNET_PARAM
    // limit cheese before returning - increased if mine is "close" to king
    public static final int ECON_CHEESE_THRESH = 20;
    // threshold for how many turns spent getting to the mine is considered "close"
    public static final int ECON_CHEESE_CLOSE_THRESH = 20;
    // bonus cheese threshold for every turn under the "close" threshold taken to get to mine
    public static final int ECON_CHEESE_CLOSE_BONUS = 5;
    // maximum number of turns for a mine to get preferred status
    public static final int ECON_TURN_PREFERRED_THRESH = 4;
    // limit time spent collecting with a hard cap
    public static final int ECON_TURN_THRESH = 10;
    // if not picking preferred mine, avoid picking these mines
    public static final int ECON_RECENT_MINE_SIZE = 5;
    // visit fast mines more - smaller means stricter requirements to maintain preference
    public static final int ECON_PREFERRED_MINE_SIZE = 3;
    // don't go to mines with lots of opponents
    public static final int ECON_OPPONENT_THRESH = 999;
    // maximum time allowed to travel, based on distance to target
    public static final double ECON_TIME_LIMIT_DIST_MULT = 1.5;
    // hard cap on travel time is sqrt(map area) * this
    public static final double ECON_TIME_LIMIT_CAP = 1.5;
    private static MapLocation econTarget = null;
    private static int econTravelTime = 0;
    private static int econTravelTimeLimit = 0;
    private static int econCollectTime = 0;
    private static int econCheeseThreshold = 0;
    // the last few mines the bot has been to
    private static final ZRingBuffer<MapLocation> recentMines = new ZRingBuffer<>(ECON_RECENT_MINE_SIZE);
    // the last few mines the bot was able to collect cheese quickly at (polls on every cycle)
    private static final ZRingBuffer<MapLocation> preferredMines = new ZRingBuffer<>(ECON_PREFERRED_MINE_SIZE);

    private static void checkEconMine() throws GameActionException {
        if (econTarget == null)
            generateEconTarget();
        if (econTarget == null) {
            // we really shouldn't hit this case?
            System.err.println("Entered economy mode without known cheese mines!");
            G.indicatorString.append("Econ_no_mines!");
            mode = Mode.EXPLORE;
            generateExploreTarget();
        }

        if (econTravelTime > econTravelTimeLimit) {
            // aw hell no
            preferredMines.poll();
            if (recentMines.size() == recentMines.capacity())
                recentMines.poll();
            recentMines.offer(econTarget);
            generateEconTarget();
            if (econTarget == null) {
                mode = Mode.EXPLORE;
                generateExploreTarget();
            }
            return;
        }

        // distance of 2 to avoid getting stuck if a king's on the mine
        if (G.getChebyshevDistance(G.me, econTarget) <= 2) {
            mode = Mode.ECON_COLLECT;
            econCollectTime = 0;
            setEconCheeseThreshold(econTravelTime);
            return;
        }

        econTravelTime++;

        G.indicatorString.append("T=").append(econTravelTime).append('/').append(econTravelTimeLimit).append(' ');
    }

    private static void checkEconCollect() throws GameActionException {
        G.indicatorString.append("C=").append(G.rc.getRawCheese()).append('/').append(econCheeseThreshold).append(' ');
        G.indicatorString.append("T=").append(econCollectTime).append('/').append(ECON_TURN_THRESH).append(' ');

        if (econCollectTime > ECON_TURN_THRESH) {
            mode = Mode.RETURN_KING;
            // this was not a good mine, don't add to preferred mines
            // preferred mines empties 1 anyway
            preferredMines.poll();
            // avoid having recent mines exclude all cheese mines
            if (recentMines.size() == recentMines.capacity())
                recentMines.poll();
            recentMines.offer(econTarget);
            return;
        }
        if (G.rc.getRawCheese() >= econCheeseThreshold) {
            mode = Mode.RETURN_KING;
            if (econCollectTime <= ECON_TURN_PREFERRED_THRESH) {
                if (preferredMines.size() == preferredMines.capacity())
                    preferredMines.poll();
                preferredMines.offer(econTarget);
                if (ENABLE_INDICATORS)
                    G.rc.setIndicatorLine(G.me, econTarget, mode.r, mode.g, mode.b);
            } else {
                // still not fast enough
                preferredMines.poll();
            }
            if (recentMines.size() == recentMines.capacity())
                recentMines.poll();
            recentMines.offer(econTarget);
            return;
        }

        econCollectTime++;
    }

    private static void runEconMine() throws GameActionException {
        Motion.treatDirtAsPassable = G.rc.getAllCheese() > ECON_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;

        // move to mine
        Motion.bugnavTowards(econTarget, Motion.lookbackMicro);

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, econTarget, mode.r, mode.g, mode.b);
        }
    }

    private static void runEconCollect() throws GameActionException {
        attemptPlaceTrapsOpportunistically();
        Motion.treatDirtAsPassable = G.rc.getAllCheese() > ECON_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;

        // go to the BIG CHEESE YAAAS
        MapLocation bestCheese = null;
        int maxCheese = 0;
        for (MapInfo info : G.visibleMapInfos) {
            if (info.getCheeseAmount() > maxCheese) {
                maxCheese = info.getCheeseAmount();
                bestCheese = info.getMapLocation();
            }
        }
        if (bestCheese != null) {
            Motion.bugnavTowards(bestCheese, Motion.lookbackMicro);
        } else {
            // spinny bot go wee
            // TODO: test what movement tactics are best for cheese
            Motion.bugnavAround(econTarget, 1, 4, Motion.lookbackMicro);
        }
    }

    private static void generateEconTarget() {
        econTarget = null;
        econTravelTime = 0;
        ZIndexableLocationSet pool = new ZIndexableLocationSet();
        // go back to mines that we collected cheese quickly from last time
        if (preferredMines.size() > 0) {
            for (MapLocation l : preferredMines) {
                pool.add(l);
            }
        }
        if (pool.size() == 0) {
            if (POI.cheeseMines.size() == 0) {
                // NO CHEESE MINES???
                return;
            }
            pool = POI.cheeseMines.clone();
            // don't visit mines that have kings on top of them
            MapLocation king;
            for (int i = Comms.kingCount; --i >= 0;) {
                king = Comms.kings[i];
                pool.remove(king);
                for (int j = 8; --j >= 0;) {
                    pool.remove(king.add(G.DIRECTIONS[j]));
                }
            }
            for (int i = G.allyKings.size(); --i >= 0;) {
                king = G.allyKings.get(i).location;
                pool.remove(king);
                for (int j = 8; --j >= 0;) {
                    pool.remove(king.add(G.DIRECTIONS[j]));
                }
            }
            if (pool.size() == 0) {
                // ok guess we explore since kings are on all the mines
                return;
            }
            // visited mines don't strictly prevent visiting
            for (MapLocation visited : recentMines) {
                pool.remove(visited);
            }
            MapLocation loc;
            for (int i = pool.size(); --i >= 0;) {
                if (POI.getOpponentTrackingAtLocation(loc = pool.get(i)) > ECON_OPPONENT_THRESH) {
                    pool.remove(loc);
                }
            }
            if (pool.size() == 0) {
                // oldest mine??
                pool.add(recentMines.peekStart());
            }
        }
        if (pool.size() > 0) {
            econTarget = pool.get(ZRandom.randInt(pool.size()));
            econTravelTimeLimit = (int) Math.min((Math.sqrt(G.me.distanceSquaredTo(econTarget)) * ECON_TIME_LIMIT_DIST_MULT), Math.sqrt(G.mapArea) * ECON_TIME_LIMIT_CAP);
        }
    }

    private static void setEconCheeseThreshold(int travelTime) {
        econCheeseThreshold = ECON_CHEESE_THRESH;
        if (travelTime < ECON_CHEESE_CLOSE_THRESH) {
            econCheeseThreshold += ECON_CHEESE_CLOSE_BONUS * (ECON_CHEESE_CLOSE_THRESH - travelTime);
        }
    }

    private static boolean attemptPlaceTrapsOpportunistically() throws GameActionException {
        // only when we have excess cheese
        if (G.rc.getNumberRatTraps() >= 20 || G.rc.getRawCheese() < 120 || !G.rc.isActionReady()) {
            return false;
        }

        for (Direction placeDir : G.DIRECTIONS) {
            MapLocation trapLocation = G.me.add(placeDir);
            if (!G.rc.canPlaceRatTrap(trapLocation)) {
                continue;
            }

            // Now check if this location is a diagonal of a cheese mine
            for (Direction diagonalDir : G.DIAGONAL_DIRECTIONS) {
                // trapLocation - diagonalDir = potential mine location
                MapLocation potentialMineLocation = trapLocation.translate(-diagonalDir.dx, -diagonalDir.dy);

                if (POI.cheeseMines.contains(potentialMineLocation)) {
                    // It is a diagonal of a cheese mine. Check king distance.
                    if (G.getChebyshevDistance(potentialMineLocation, kingLocation) > 5) {
                        G.rc.placeRatTrap(trapLocation);
                        return true; // Placed one trap
                    }
                }
            }
        }
        return false;
    }

    /* -------- RETURN TO KING -------- */

    public static final int RET_PASS_DIRT_CHEESE_THRESH = 1000; // OPTNET_PARAM

    private static void checkReturnKing() throws GameActionException {
        // this threshold is a little more arbitrary
        if (POI.newCheeseMineQueue.isEmpty() && G.rc.getRawCheese() == 0 && G.me.distanceSquaredTo(kingLocation) <= 12) {
            resetToExploreOrEcon();
        }
    }

    private static void runReturnKing() throws GameActionException {
        // if the king has placed dirt around itself we don't want to get stuck
        Motion.treatDirtAsPassable = G.me.distanceSquaredTo(kingLocation) <= 20 || G.rc.getAllCheese() > RET_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;

        if (G.me.distanceSquaredTo(kingLocation) <= GameConstants.CHEESE_TRANSFER_RADIUS_SQUARED) {
            // very aggressively transfer cheese
            // spin if we're at the king but can't see it
            if (G.rc.canTransferCheese(kingLocation, G.rc.getRawCheese())) {
                G.rc.transferCheese(kingLocation, G.rc.getRawCheese());
            } else {
                if (!Motion.turn(G.me.directionTo(kingLocation))) { // on top of location
                    Motion.turn(G.rc.getDirection().rotateRight().rotateRight());
                }
                if (G.rc.canTransferCheese(kingLocation, G.rc.getRawCheese())) {
                    G.rc.transferCheese(kingLocation, G.rc.getRawCheese());
                }
            }
        }
        Motion.bugnavTowards(kingLocation, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, kingLocation, mode.r, mode.g, mode.b);
        }
    }

    /* -------- GOTO SQUEAKED TARGET -------- */

    private static void checkGotoSqueakedTarget() throws GameActionException {
        if (Comms.inCombatTarget == null) {
            mode = Mode.EXPLORE;
            if (exploreTarget == null)
                generateExploreTarget();
            return;
        }
        if (G.opponentRobots.length > 0) {
            mode = Mode.COMBAT;
            checkCombat();
            return;
        }
        if (G.me.distanceSquaredTo(Comms.inCombatTarget) <= 2) {
            mode = Mode.EXPLORE;
            if (exploreTarget == null)
                generateExploreTarget();
            return;
        }

        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;
    }

    private static void runGotoSqueakedTarget() throws GameActionException {
        if (Comms.inCombatTarget != null) {
            Motion.bugnavTowards(Comms.inCombatTarget, Motion.lookbackMicro);
            if (ENABLE_INDICATORS) {
                G.setIndicatorLineClamped(G.me, Comms.inCombatTarget, mode.r, mode.g, mode.b);
            }
        }
    }

    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE
    // DO NOT TOUCH DELTA WILL UPDATE THESE

    /* -------- COMBAT (RATS) -------- */

    private static RobotInfo attackTarget = null;
    private static RobotInfo previousAttackTarget = null;

    private static void checkCombatConditions() throws GameActionException {
        if (G.opponentRobots.length > 0) {
            mode = Mode.COMBAT;
            // Find the closest enemy
            int minPlayerDistSq = Integer.MAX_VALUE;
            RobotInfo closestEnemy = null;
            for (int i = -1; ++i < G.opponentRobots.length;) {
                RobotInfo enemy = G.opponentRobots.get(i);
                int distSq = G.me.distanceSquaredTo(enemy.getLocation());
                if (distSq < minPlayerDistSq) {
                    minPlayerDistSq = distSq;
                    closestEnemy = enemy;
                } else if (distSq == minPlayerDistSq) {
                    // Tie-breaker: distance to king
                    if (enemy.getLocation().distanceSquaredTo(kingLocation) < closestEnemy.getLocation().distanceSquaredTo(kingLocation)) {
                        closestEnemy = enemy;
                    }
                }
            }
            if (attackTarget != null) {
                previousAttackTarget = attackTarget;
            }
            attackTarget = closestEnemy;

            if (G.rc.getCarrying() != null) {
                doThrowMicro();
                return;
            }
        } else {
            if (G.rc.getCarrying() != null) {
                if (mode == Mode.COMBAT) {
                    mode = Mode.EXPLORE;
                    if (exploreTarget == null)
                        generateExploreTarget();
                }
                doThrowMicro();
                return;
            }
        }
    }

    private static void checkCombat() throws GameActionException {
        if (previousAttackTarget != null && !G.rc.canSenseRobot(previousAttackTarget.getID()) && previousAttackTarget.getHealth() > 10) {
            MapLocation prevLoc = previousAttackTarget.getLocation();
            MapLocation closestLoc = null;
            int closestDist = Integer.MAX_VALUE;
            for (Direction dir : G.DIRECTIONS) {
                if (!G.rc.canSenseLocation(prevLoc.add(dir))) {
                    int dist = G.getChebyshevDistance(prevLoc.add(dir), G.me);
                    if (closestLoc == null || closestDist > dist) {
                        closestLoc = prevLoc.add(dir);
                        closestDist = dist;
                    }
                }
            }

            // if (closestLoc == null) {
            // // opponent bot despawned? wtf something's wrong
            // G.rc.resign();
            // }

            if (closestLoc != null && closestLoc.distanceSquaredTo(G.me) <= 13) {
                Motion.turn(G.me.directionTo(closestLoc));
                if (G.rc.canSenseRobot(previousAttackTarget.getID())) {
                    attackTarget = G.rc.senseRobot(previousAttackTarget.getID());
                }
            }
        }
        if (attackTarget == null || !G.rc.canSenseRobot(attackTarget.getID())) {
            mode = Mode.EXPLORE;
            attackTarget = null;
            if (exploreTarget == null)
                generateExploreTarget();
            return;
        }

        Motion.treatDirtAsPassable = false;
        Motion.allowDigging = true;
    }

    private static void attemptPlaceRatTrap() throws GameActionException {
        Direction[] dirs = new Direction[] {
                G.rc.getDirection(),
                G.rc.getDirection().rotateRight(),
                G.rc.getDirection().rotateLeft()
        };
        for (Direction dir : dirs) {
            if (G.rc.canPlaceRatTrap(G.me.add(dir))) {
                G.rc.placeRatTrap(G.me.add(dir));
                return;
            }
        }
    }

    private static void handleAttack(RobotInfo target) throws GameActionException {
        MapLocation targetLoc = target.getLocation();
        if (G.rc.canAttack(targetLoc)) {
            if (target.getHealth() - 10 > G.rc.getHealth()) {
                G.rc.attack(targetLoc, 2);
            } else {
                G.rc.attack(targetLoc);
            }
        }
    }

    private static boolean hasTrapBetween(MapLocation a, MapLocation b) {
        Direction dirTo = a.directionTo(b);
        MapInfo a1 = G.getMapData(a.add(dirTo));
        MapInfo a2 = G.getMapData(a.add(dirTo.rotateRight()));
        MapInfo a3 = G.getMapData(a.add(dirTo.rotateLeft()));
        if (a1 != null && a1.getTrap() == TrapType.RAT_TRAP) {
            return true;
        }
        if (a2 != null && a2.getTrap() == TrapType.RAT_TRAP) {
            return true;
        }
        return a3 != null && a3.getTrap() == TrapType.RAT_TRAP;
    }

    private static void runCombat() throws GameActionException {
        if (Comms.canSqueak() && attackTarget != null) {
            Comms.squeak(Comms.constructMessage(Comms.MessageType.IN_COMBAT_TARGET, Comms.packLocation12(attackTarget.getLocation())));
        }
        Motion.allowDigging = true;
        MapLocation targetLoc = attackTarget.getLocation();
        Direction toTarget = G.me.directionTo(targetLoc);
        // if (G.rc.getHealth() <= 50 && G.rc.getID() % 2 == 0 && G.allyRobots.length > 2) {
        // runCombatThrow();
        // }
        if (previousAttackTarget != null) {
            if (attackTarget.getRawCheeseAmount() == previousAttackTarget.getRawCheeseAmount() - 20 && G.isInVisionConeOf(attackTarget)) {
                Motion.move(toTarget.opposite());
                return;
            }
        }
        if (G.opponentRobots.length >= 3 && G.getChebyshevDistance(kingLocation, targetLoc) > 6 && G.getChebyshevDistance(G.me, targetLoc) > 2) {
            if (G.rc.getRawCheese() >= 40) {
                G.rc.placeRatTrap(G.me.add(G.rc.getDirection()));
            }
            // Motion.fuzzyMove(G.me.directionTo(kingLocation));
            Motion.bugnavTowards(kingLocation, Motion.lookbackMicro);
        }

        if (attackTarget.getType() == UnitType.RAT_KING) {
            if (G.getChebyshevDistance(G.me, targetLoc) == 2) {
                Motion.turn(toTarget);
                if (G.rc.canAttack(G.me.add(toTarget))) {
                    G.rc.attack(G.me.add(toTarget));
                }
                Motion.fuzzyMove(toTarget.opposite());
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 3) {
                if (G.rc.isMovementReady() && G.rc.isActionReady()) {
                    Motion.fuzzyMove(toTarget);
                    Motion.turn(toTarget);
                    toTarget = G.me.directionTo(targetLoc);
                    if (G.rc.canAttack(G.me.add(toTarget))) {
                        G.rc.attack(G.me.add(toTarget));
                    }
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 4 && G.rc.canMove(toTarget) && G.rc.isActionReady()) {
                Motion.turn(toTarget);
                Motion.move(toTarget);
                if (G.rc.canPlaceRatTrap(G.me.add(toTarget))) {
                    G.rc.placeRatTrap(G.me.add(toTarget));
                }
            } else {
                Motion.lookbackRequiredTarget = targetLoc;
                Motion.bugnavTowards(targetLoc, Motion.lookbackMicro);
                Motion.lookbackRequiredTarget = null;
            }
            return;
        }
        boolean useThrow = true;
        for (int count : opponentRatHistory) {
            if (count > 1) {
                useThrow = false;
                break;
            }
        }
        if (useThrow || G.getChebyshevDistance(targetLoc, kingLocation) <= 5 && G.rc.getID() % 2 == 0) {
            runCombatThrow();
            return;
        }

        if (attackTarget.getCarryingRobot() != null) {
            runCombatThrow();
            return;
        }


        // CASE 1: WE CAN ENGAGE THE OPPONENT
        if (G.rc.isMovementReady() && G.getMapData(G.me.add(toTarget)) != null && !G.getMapData(G.me.add(toTarget)).isWall()) {
            // this should never happen in this situation
            if (!G.rc.isTurningReady())
                G.rc.setTimelineMarker("MICRO ERROR: CANNOT TURN IN COMBAT", mode.r, mode.g, mode.b);
            if (G.getChebyshevDistance(G.me, targetLoc) > 2) {
                if (attackTarget.getHealth() - 10 > G.rc.getHealth() && (G.rc.getRawCheese() < 20 || !G.rc.isActionReady())) {
                    Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                } else {
                    if (G.getChebyshevDistance(G.me, targetLoc) == 3) {
                        if (G.rc.getHealth() >= attackTarget.getHealth() - 40 && G.rc.isActionReady() || !G.isInVisionConeOf(attackTarget)) {
                            Motion.fuzzyMove(toTarget, true, true);
                        }
                    } else {
                        Motion.fuzzyMove(toTarget, true, true);
                    }
                    if (G.rc.isActionReady() && (attackTarget.getHealth() > 50 || attackTarget.getHealth() - 10 > G.rc.getHealth()) && !hasTrapBetween(G.me, targetLoc) && G.isInVisionConeOf(attackTarget)) {
                        attemptPlaceRatTrap();
                    }
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 2) {
                if (G.rc.isActionReady()) {
                    boolean canBeSeen = G.isInVisionConeOf(attackTarget);
                    if (attackTarget.getHealth() > 50 && !hasTrapBetween(G.me, targetLoc) && canBeSeen) {
                        Motion.turn(toTarget);
                        attemptPlaceRatTrap();
                    } else if (canBeSeen && attackTarget.getHealth() - 10 > G.rc.getHealth()) {
                        if (G.rc.getRawCheese() >= 20) {
                            Motion.turn(toTarget);
                            attemptPlaceRatTrap();
                        } else {
                            Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                        }
                    } else {
                        MapLocation expectedLocation = G.me.add(toTarget);
                        if (!isCardinal(expectedLocation.directionTo(targetLoc))) {
                            if (G.rc.getDirection() != toTarget) {
                                Motion.turn(toTarget);
                            }
                            Motion.move(toTarget);
                            if (G.rc.canTurn()) {
                                Motion.turn(G.me.directionTo(targetLoc));
                            }
                            handleAttack(attackTarget);
                        } else if (!canBeSeen) {
                            runCombatThrow();
                        } else {
                            MapLocation moveTarget = null;
                            for (Direction dir : G.DIAGONAL_DIRECTIONS) {
                                MapLocation temp = targetLoc.add(dir);
                                if (G.getChebyshevDistance(G.me, temp) == 1) {
                                    moveTarget = temp;
                                    break;
                                }
                            }

                            if (moveTarget != null) {
                                toTarget = G.me.directionTo(moveTarget);
                                if (G.rc.getDirection() != toTarget) {
                                    Motion.turn(toTarget);
                                }
                                Motion.move(toTarget);
                                if (G.rc.canTurn()) {
                                    Motion.turn(G.me.directionTo(targetLoc));
                                }
                                handleAttack(attackTarget);
                            } else {
                                Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                            }

                        }
                    }
                } else {
                    Motion.fuzzyMove(toTarget.opposite());
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) < 2) {
                if (G.rc.getHealth() < attackTarget.getHealth() - 10) {
                    runCombatThrow();
                }
                if (G.rc.isActionReady()) {
                    if (attackTarget.getHealth() > 50 && G.isInVisionConeOf(attackTarget)) {
                        Motion.fuzzyMove(toTarget.opposite());
                        Motion.turn(toTarget);
                        attemptPlaceRatTrap();
                    } else {
                        if (isCardinal(attackTarget.getDirection())) {
                            runCombatThrow();
                        } else {
                            Motion.turn(toTarget);
                            handleAttack(attackTarget);
                            if (G.isInVisionConeOf(attackTarget) && !isCardinal(toTarget)) {
                                Motion.fuzzyMove(toTarget.opposite());
                            }
                        }
                    }
                }
            }
        } else {
            Motion.turn(toTarget);
        }

        handleAttack(attackTarget);

        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorLine(G.me, attackTarget.getLocation(), mode.r, mode.g, mode.b);
        }
    }

    private static boolean isCardinal(Direction dir) {
        for (Direction d : G.CARDINAL_DIRECTIONS) {
            if (d == dir) {
                return true;
            }
        }
        return false;
    }

    private static void runCombatThrow() throws GameActionException {
        if (G.rc.getCarrying() != null) {
            doThrowMicro();
        }
        MapLocation targetLoc = attackTarget.getLocation();

        if (G.rc.canCarryRat(targetLoc)) {
            G.rc.carryRat(targetLoc);
            doThrowMicro();
            return;
        }

        Direction counterDirection = attackTarget.getDirection();
        MapLocation[] negativeTargets;

        MapLocation[] positiveTargets;
        // essentially "can i pick up this rat" with health comparison, accounting for bite w/ cheese
        if (G.rc.getHealth() > attackTarget.getHealth() || (G.rc.getHealth() > attackTarget.getHealth() + 10 && G.rc.isActionReady())
                || (G.rc.getRawCheese() >= 100 && G.rc.isMovementReady() && G.rc.isActionReady() && G.rc.getHealth() > attackTarget.getHealth() + 10)) {
            negativeTargets = new MapLocation[] {};
            positiveTargets = new MapLocation[] {
                    targetLoc.add(counterDirection),
                    targetLoc.add(counterDirection.rotateLeft()),
                    targetLoc.add(counterDirection.rotateRight()),
                    targetLoc.add(counterDirection.opposite()),
                    targetLoc.add(counterDirection.opposite().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight()),
                    targetLoc.add(counterDirection.opposite().rotateLeft().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight().rotateRight())
            };
        } else {
            positiveTargets = new MapLocation[] {
                    targetLoc.add(counterDirection.opposite()),
                    targetLoc.add(counterDirection.opposite().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight()),
                    targetLoc.add(counterDirection.opposite().rotateLeft().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight().rotateRight())
            };
            negativeTargets = new MapLocation[] {
                    targetLoc.add(counterDirection),
                    targetLoc.add(counterDirection.rotateLeft()),
                    targetLoc.add(counterDirection.rotateRight())
            };
        }

        if (ENABLE_THROW_MICRO_INDICATORS) {
            G.setIndicatorLineSafe(G.me, targetLoc, mode.r, mode.g, mode.b);
            for (MapLocation neg : negativeTargets) {
                G.setIndicatorDotSafe(neg, 255, 0, 0);
            }
            for (MapLocation pos : positiveTargets) {
                G.setIndicatorDotSafe(pos, 0, 255, 0);
            }
        }

        boolean dangerFlag = false;
        for (MapLocation neg : negativeTargets) {
            if (G.me == neg) {
                dangerFlag = true;
                break;
            }
        }

        // CASE 1: WE CAN MOVE THIS TURN
        // boolean turnAvailable = false;
        boolean strafeLocationFound = false;
        if (G.rc.isMovementReady()) {
            if (ENABLE_THROW_MICRO_INDICATORS) {
                for (MapLocation pos : positiveTargets) {
                    if (G.getChebyshevDistance(G.me, pos) == 1) {
                        G.setIndicatorLineSafe(G.me, pos, 0, 255, 0);
                    }
                }
            }
            // for (MapLocation pos : positiveTargets) {
            // if (G.getMapData(pos))
            // }
            for (MapLocation pos : positiveTargets) {
                // Direction strafeDirection = G.me.directionTo(pos);
                if (G.getChebyshevDistance(G.me, pos) == 1 && G.rc.canMove(G.me.directionTo(pos))) {
                    strafeLocationFound = true;
                    // if (G.rc.getDirection() == strafeDirection) {
                    // turnAvailable = true;
                    // }
                    Motion.move(G.me.directionTo(pos)); // force move, even if it means strafing
                    if (!G.rc.canSenseRobot(attackTarget.getID())) {
                        if (Motion.turn(G.me.directionTo(targetLoc))) {
                            if (G.rc.canCarryRat(targetLoc)) {
                                G.rc.carryRat(targetLoc);
                                doThrowMicro();
                            } else {
                                doThrowAttack(targetLoc, attackTarget);
                                if (G.rc.canTurn()) {
                                    Motion.turn(G.me.directionTo(targetLoc));
                                }
                            }
                        }
                    } else {
                        if (G.rc.canCarryRat(targetLoc)) {
                            G.rc.carryRat(targetLoc);
                            doThrowMicro();
                        } else {
                            doThrowAttack(targetLoc, attackTarget);
                            if (G.rc.canTurn()) {
                                Motion.turn(G.me.directionTo(targetLoc));
                            }
                        }
                    }

                }
            }

            if (strafeLocationFound) {
                Motion.bugnavTowards(targetLoc);
            } else if (dangerFlag) {
                if (G.rc.isActionReady() && G.rc.getGlobalCheese() > 750) {
                    MapLocation trapLoc = G.me;
                    if (G.rc.canMove(G.me.directionTo(targetLoc).opposite())) {
                        Motion.move(G.me.directionTo(targetLoc).opposite());
                    } else if (G.rc.canMove(G.me.directionTo(targetLoc).opposite().rotateLeft())) {
                        Motion.move(G.me.directionTo(targetLoc).opposite().rotateLeft());
                    } else if (G.rc.canMove(G.me.directionTo(targetLoc).opposite().rotateRight())) {
                        Motion.move(G.me.directionTo(targetLoc).opposite().rotateRight());
                    }
                    if (G.rc.canPlaceRatTrap(G.me.add(G.me.directionTo(targetLoc)))) {
                        G.rc.placeRatTrap(G.me.add(G.me.directionTo(targetLoc)));
                    } else {
                        G.rc.placeRatTrap(trapLoc);
                    }
                } else {
                    Motion.lookbackRequiredTarget = targetLoc;
                    Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                    Motion.lookbackRequiredTarget = null;
                }
            } else {

                if (G.rc.isActionReady() && G.rc.getGlobalCheese() > 750) {
                    if (G.rc.canPlaceRatTrap(targetLoc.add(targetLoc.directionTo(G.me)))) {
                        if (G.rc.canTurn(G.me.directionTo(targetLoc))) {
                            G.rc.turn(G.me.directionTo(targetLoc));
                        }
                        G.rc.placeRatTrap(targetLoc.add(targetLoc.directionTo(G.me)));
                        return;
                    }
                }
            }
        }

        if (G.rc.canAttack(targetLoc)) {
            G.rc.attack(targetLoc);
        } else {
            Motion.bugnavTowards(targetLoc);
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc);
            }
        }
    }

    private static void doThrowMicro() throws GameActionException {
        if (!G.rc.isActionReady()) {
            if (attackTarget != null) {
                if (G.getChebyshevDistance(G.me, attackTarget.getLocation()) <= 2) {
                    Motion.fuzzyMove(G.me.directionTo(attackTarget.getLocation()).opposite());
                }
            }
            return;
        }
        // I will assume the rat is already being carried.

        Direction bestDir = null;
        int closestTargetDist = 6; // max search distance + 1
        // MapLocation throwTarget = null;
        boolean opponentBonus = false;

        for (Direction dir : G.DIRECTIONS) {
            MapLocation oneStep = G.me.add(dir);

            // Disqualify if the tile in that direction next to our unit is blocked
            boolean isBlocked = false;
            if (!G.rc.onTheMap(oneStep) || G.getMapData(oneStep) != null && !G.getMapData(oneStep).isPassable()) {
                continue;
            }
            MapInfo mi = G.getMapData(oneStep);
            if (mi != null && (mi.isWall() || mi.isDirt())) {
                isBlocked = true;
                if (ENABLE_THROW_MICRO_INDICATORS) {
                    G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                    G.setIndicatorDotSafe(oneStep, 0, 0, 0);
                }
            } else if (mi == null) {
                // Can't sense, assume blocked
                isBlocked = true;
                if (ENABLE_THROW_MICRO_INDICATORS)
                    G.indicatorString.append("N").append(dir.ordinal()).append(" ");
            }

            if (!isBlocked) {
                for (int i = -1; ++i < G.allyRobots.size();) {
                    RobotInfo ri = G.allyRobots.get(i);
                    if (ri.location.equals(oneStep)) {
                        isBlocked = true;
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.setIndicatorDotSafe(oneStep, 255, 255, 255);
                            G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                        }
                        break;
                    }
                }
            }

            if (!isBlocked) {
                for (int i = -1; ++i < G.opponentRobots.size();) {
                    RobotInfo ri = G.opponentRobots.get(i);
                    if (ri.location.equals(oneStep) && G.rc.getCarrying().getID() != ri.getID()) {
                        isBlocked = true;
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.setIndicatorDotSafe(oneStep, 255, 150, 150);
                            G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                        }
                        break;
                    }
                }
            }

            if (isBlocked)
                continue;


            boolean allyInTheWay = false;
            for (int j = -1; ++j < G.allyRobots.size();) {
                RobotInfo ri = G.allyRobots.get(j);
                int dx = ri.location.x - G.me.x;
                int dy = ri.location.y - G.me.y;
                int dist = Math.max(Math.abs(dx), Math.abs(dy));
                if (dist > 0 && dist <= 3) {
                    // Check if it is in the same direction as dir
                    if (dx * dir.dy == dy * dir.dx && Integer.signum(dx) == dir.dx && Integer.signum(dy) == dir.dy) {
                        allyInTheWay = true;
                        if (ENABLE_THROW_MICRO_INDICATORS)
                            G.indicatorString.append("A").append(dir.ordinal()).append(" ");
                        break;
                    }
                }
            }
            if (allyInTheWay) {
                continue;
            }

            // Now find the closest wall/dirt in this valid direction
            for (int i = 2; i <= 5; i++) {
                MapLocation scanLoc = G.me.translate(dir.dx * i, dir.dy * i);
                if (!G.rc.onTheMap(scanLoc)) {
                    if (!opponentBonus) {
                        // G.setIndicatorLineSafe(G.me, scanLoc, 0, 0, 0);
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            // throwTarget = scanLoc;
                        }
                        if (ENABLE_THROW_MICRO_INDICATORS)
                            G.indicatorString.append("M").append(dir.ordinal()).append(" ");
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }


                MapInfo info = G.getMapData(scanLoc);

                boolean currentHasOpponentBonus = false;
                // Check for opponents
                for (int j = -1; ++j < G.opponentRobots.size();) {
                    RobotInfo robot = G.opponentRobots.get(j);
                    if (robot.location.equals(scanLoc)) {
                        currentHasOpponentBonus = true;
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.rc.setIndicatorLine(G.me, scanLoc, 255, 255, 255);
                            G.indicatorString.append("V").append(dir.ordinal()).append(" ");
                        }
                        break;
                    }
                }
                if (currentHasOpponentBonus) {
                    if (!opponentBonus) {
                        closestTargetDist = i;
                        bestDir = dir;
                        // throwTarget = scanLoc;
                        opponentBonus = true;
                    } else {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            // throwTarget = scanLoc;
                        }
                    }
                    break; // found opponent, so stop scan
                }

                if (info != null && (info.isWall() || info.isDirt())) {
                    if (currentHasOpponentBonus == opponentBonus) {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            // throwTarget = scanLoc;
                        }
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.rc.setIndicatorLine(G.me, scanLoc, 0, 0, 0);
                            G.indicatorString.append("W").append(dir.ordinal()).append(" ");
                        }
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }
            }
        }

        if (bestDir == null) {
            // bestDir = getKingLocation().directionTo(G.me);
        }

        if (bestDir != null) {
            if (G.facing != bestDir) {
                Motion.turn(bestDir);
            }
            if (G.rc.getDirection() == bestDir) {
                G.rc.throwRat();
            }
        }
    }

    private static void doThrowAttack(MapLocation targetLoc, RobotInfo attackTarget) throws GameActionException {
        int myHealth = G.rc.getHealth();
        int oppHealth = attackTarget.getHealth();
        if (oppHealth == myHealth) {
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc, 1);
            }
        } else if (oppHealth < myHealth) {
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc);
            }
        } else if (oppHealth - 2 < myHealth) {
            if (G.rc.canAttack(targetLoc, Math.max(2, oppHealth - 9 - myHealth))) {
                G.rc.attack(targetLoc, Math.max(2, oppHealth - 9 - myHealth));
            }
        } else if (G.rc.getRawCheese() >= 100 && oppHealth - 8 < myHealth) {
            if (G.rc.canAttack(targetLoc, Math.max(50, oppHealth - 9 - myHealth))) {
                G.rc.attack(targetLoc, Math.max(50, oppHealth - 9 - myHealth));
            }
        } else {
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc, 1);
            }
        }

        // G.indicatorString.append("THP:").append(G.rc.senseRobot(attackTarget.getID()).getHealth()).append("
        // ");
    }

    /* -------- COMBAT (CATS) -------- */

    private static boolean canPlaceCatTrap() {
        return (G.rc.isCooperation() || G.rc.getBackstabbingTeam() != G.team && G.round - G.cooperationEndedTurn < 99) && G.rc.getNumberCatTraps() < 10;
    }

    private static void checkCombatCatConditions() throws GameActionException {
        // TODO: re-implement this mode? cats are too difficult to kite now
        if (G.cats.length > 0 && (G.rc.getRawCheese() <= 20 || canPlaceCatTrap())) {
            RobotInfo cat = G.cats.get(0);
            Direction catDir = cat.getDirection();
            Direction dirToMe = cat.getLocation().directionTo(G.me);
            int angle = Math.abs(catDir.ordinal() - dirToMe.ordinal());
            if (G.rc.getGlobalCheese() > 1500 && angle > 2 && angle < 6 || canPlaceCatTrap()) { // cat is facing away
                mode = Mode.COMBAT_CAT;
            }
        }
    }

    private static void checkCombatCat() throws GameActionException {
        if (G.cats.length == 0) {
            mode = Mode.EXPLORE;
            if (exploreTarget == null)
                generateExploreTarget();
        }

        Motion.treatDirtAsPassable = false;
        Motion.allowDigging = true;
    }

    private static void runCombatCat() throws GameActionException {
        if (G.cats.length > 0) {
            RobotInfo cat = G.cats.get(0);
            MapLocation attackLoc = G.me.add(G.me.directionTo(cat.getLocation()));
            MapLocation catLoc = cat.getLocation();

            MapLocation[] catBody = new MapLocation[4];
            catBody[0] = cat.getLocation();
            catBody[1] = new MapLocation(cat.getLocation().x + 1, cat.getLocation().y);
            catBody[2] = new MapLocation(cat.getLocation().x, cat.getLocation().y + 1);
            catBody[3] = new MapLocation(cat.getLocation().x + 1, cat.getLocation().y + 1);

            if (canPlaceCatTrap()) {
                int minDist = Integer.MAX_VALUE;
                MapLocation closestBody = null;
                for (MapLocation body : catBody) {
                    // minDist = Math.min(G.getChebyshevDistance(body, G.me), minDist);
                    if (minDist > G.getChebyshevDistance(body, G.me)) {
                        closestBody = body;
                        minDist = G.getChebyshevDistance(body, G.me);
                    }
                    for (Direction dir : G.ALL_DIRECTIONS) {
                        G.indicatorString.append("T").append(body.add(dir)).append(" ");
                        if (ENABLE_CAT_MICRO_INDICATORS) {
                            G.setIndicatorDotSafe(body.add(dir), mode.r, mode.g, mode.b);
                            G.setIndicatorDotSafe(G.me, mode.r, mode.g, mode.b);
                        }
                        if (G.rc.canPlaceCatTrap(body.add(dir))) {
                            if (ENABLE_CAT_MICRO_INDICATORS)
                                G.setIndicatorLineClamped(G.me, body.add(dir), mode.r, mode.g, mode.b);
                            G.rc.placeCatTrap(body.add(dir));
                        }
                    }
                }

                if (minDist > 2) {
                    if (G.rc.isMovementReady()) {
                        Motion.bugnavTowards(catLoc);
                    }
                } else if (minDist == 1) {
                    Motion.fuzzyMove(G.me.directionTo(catLoc).opposite());
                }

                if (ENABLE_CAT_MICRO_INDICATORS)
                    G.setIndicatorLineClamped(G.me, closestBody, mode.r, mode.g, mode.b);

                if (G.rc.isActionReady()) {
                    for (Direction dir : G.ALL_DIRECTIONS) {
                        if (ENABLE_CAT_MICRO_INDICATORS)
                            G.setIndicatorLineClamped(G.me, closestBody.add(dir), mode.r, mode.g, mode.b);
                        if (G.rc.canPlaceCatTrap(closestBody.add(dir))) {
                            G.rc.placeCatTrap(closestBody.add(dir));
                            break;
                        }
                    }
                }
                return;
            }
            // if already in a blind spot and can attack, do it
            if (!G.rc.isActionReady() || G.rc.canAttack(attackLoc)) {
                Direction catDir = cat.getDirection();
                Direction dirToMe = cat.getLocation().directionTo(G.me);
                Motion.turn(dirToMe.opposite());
                int angle = Math.abs(catDir.ordinal() - dirToMe.ordinal());
                if (ENABLE_CAT_MICRO_INDICATORS)
                    G.rc.setIndicatorLine(G.me, catLoc, mode.r, mode.g, mode.b);
                if (angle > 2 && angle < 6 && G.rc.canAttack(attackLoc)) { // cat is facing away
                    G.rc.attack(attackLoc);
                    return;
                }
            }

            // Move to a blind spot
            Direction behindCatDir = cat.getDirection().opposite();
            MapLocation targetLoc = cat.getLocation().add(behindCatDir);

            // find a bordering tile that is a blind spot

            MapLocation bestTarget = null;
            int bestDist = Integer.MAX_VALUE;

            for (MapLocation bodyPart : catBody) {
                for (Direction dir : G.DIRECTIONS) {
                    MapLocation borderingTile = bodyPart.add(dir);
                    if (G.rc.canMove(G.me.directionTo(borderingTile))) {
                        Direction catDir = cat.getDirection();
                        Direction dirToTile = cat.getLocation().directionTo(borderingTile);
                        int angle = Math.abs(catDir.ordinal() - dirToTile.ordinal());
                        if (angle > 2 && angle < 6) { // tile is in blind spot
                            int dist = G.me.distanceSquaredTo(borderingTile);
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestTarget = borderingTile;
                            }
                        }
                    }
                }
            }

            if (bestTarget != null) {
                Motion.bugnavTowards(bestTarget, Motion.lookbackMicro);
            } else {
                // if no such tile, just move behind
                Motion.bugnavTowards(targetLoc, Motion.lookbackMicro);
            }
            if (G.rc.canAttack(G.me.add(G.me.directionTo(cat.getLocation())))) {
                G.rc.attack(G.me.add(G.me.directionTo(cat.getLocation())));
            }
        }
    }

    /* -------- DEFENSE -------- */

    // bots override movement to move back towards king if it's close by and in distress
    public static final int DEFENSE_RESPONSE_DIST_SQ = 100;
    private static int defendKing = -1;

    private static void checkDefendConditions() throws GameActionException {
        // override movement if a neraby king is in danger (hopefully they end up in combat)
        defendKing = -1;
        for (int i = -1; ++i < Comms.kingDistressed.length;) {
            if (Comms.kingDistressed[i] && G.me.distanceSquaredTo(Comms.kings[i]) <= DEFENSE_RESPONSE_DIST_SQ) {
                defendKing = i;
                mode = Mode.DEFEND;
                break;
            }
        }
    }

    private static void checkDefend() throws GameActionException {
        if (defendKing == -1 || defendKing >= Comms.kingCount) {
            defendKing = -1;
            resetToExploreOrEcon();
        }
    }

    private static void runDefend() throws GameActionException {
        if (defendKing != -1) {
            MapLocation target = Comms.kings[defendKing];
            if (G.me.distanceSquaredTo(target) < 12) {
                // if we're this close we should see the king, or it's the closest king anyway
                target = kingLocation;
            }
            Motion.lookbackPriorityTarget = target;
            Motion.bugnavTowards(target, Motion.lookbackMicro);
            Motion.lookbackPriorityTarget = null;
            if (ENABLE_INDICATORS)
                G.setIndicatorLineSafe(G.me, target, 255, 0, 255);
        }
    }

    /* -------- KING CREATION -------- */

    public static final int NEW_KING_DROP_CHEESE_RATE = 100; // OPTNET_PARAM
    public static final int NEW_KING_DROP_CHEESE = 1000; // OPTNET_PARAM
    public static final int NEW_KING_DROP_DIST = 225; // OPTNET_PARAM
    public static final int NEW_KING_PASS_DIRT_CHEESE_THRESH = 2000; // OPTNET_PARAM
    public static final int NEW_KING_MIN_DIST_OBSTRUCT_CHECK = 40; // OPTNET_PARAM
    private static int newKingBroadcastX = 0;
    private static int newKingBroadcastY = 0;
    private static MapLocation newKingTarget = null;
    private static MapLocation lastArrayNewKingTarget = null;
    private static boolean newKingTargetObstructed = false;
    private static boolean foundKingNucleus = false;
    private static boolean isKingNucleus = false;
    private static int nucleusSearchCooldown = 0;

    private static void checkCreateKingConditions() throws GameActionException {
        newKingBroadcastX = G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION);
        newKingBroadcastY = G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1);
        // this can be triggered at any point
        if (newKingBroadcastX > 0) {
            MapLocation target = new MapLocation(newKingBroadcastX & 0b111111, newKingBroadcastY);
            // drop all explore but only do economy if cheese sufficient
            // returning to king means slow rats + we need the cheese
            switch (mode) {
                case EXPLORE_CARDINAL:
                case EXPLORE:
                case SCOUT_CHEESE:
                    // all of these can be interrupted by create king call
                    mode = Mode.CREATE_KING;
                    exploreTarget = null;
                    break;
                case ECON_MINE:
                case COMBAT_CAT:
                    // these only get interrupted with sufficient cheese
                    if ((G.cheeseRate >= NEW_KING_DROP_CHEESE_RATE && G.rc.getGlobalCheese() > NEW_KING_DROP_CHEESE) || G.me.distanceSquaredTo(target) <= NEW_KING_DROP_DIST) {
                        mode = Mode.CREATE_KING;
                    }
                    break;
                case ECON_COLLECT:
                case RETURN_KING:
                case COMBAT:
                case DEFEND:
                case CREATE_KING:
                case GOTO_SQUEAKED_TARGET:
                    // these can't be interrupted at all
                    break;
            }
        }
        // if we got pulled out of king creation mode we reset
        if (mode != Mode.CREATE_KING && newKingTarget != null) {
            newKingTarget = null;
            lastArrayNewKingTarget = null;
            newKingTargetObstructed = false;
            foundKingNucleus = false;
            isKingNucleus = false;
            G.indicatorString.append("KING_RESET ");
        }
    }

    private static void checkCreateKing() throws GameActionException {
        // yeah we ain't leaving if we can help it
        if (newKingBroadcastX == 0) {
            newKingTarget = null;
            lastArrayNewKingTarget = null;
            newKingTargetObstructed = false;
            foundKingNucleus = false;
            isKingNucleus = false;
            resetToExploreOrEcon();
            return;
        }
        // reset if changed
        MapLocation target = new MapLocation(newKingBroadcastX & 0b111111, newKingBroadcastY);
        if (newKingTarget == null || !target.equals(lastArrayNewKingTarget)) {
            newKingTarget = target;
            newKingTargetObstructed = false;
            foundKingNucleus = false;
            isKingNucleus = false;
            nucleusSearchCooldown = 2; // prevent previous nuclei squeaks from being processed
            G.indicatorString.append("KING_LOC_RESET ");
        }
        lastArrayNewKingTarget = target;
        nucleusSearchCooldown--;
    }

    private static void runCreateKing() throws GameActionException {
        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;

        // path to target first, and if obstructed, spread and greedily become king center
        // we might end up making a lot of kings accidentally but whatever
        // if however there's a nearby king nuclei we go there
        if (!foundKingNucleus && !Comms.nearbyKingNuclei.isEmpty() && nucleusSearchCooldown <= 0) {
            newKingTarget = G.getClosest(Comms.nearbyKingNuclei.getKeys());
            foundKingNucleus = true;
            G.indicatorString.append("NUCLEUS=").append(newKingTarget).append(' ');
        }
        if (isKingNucleus && Comms.nearbyKingNuclei.size() > 2 && ZRandom.randInt(4) == 0) {
            // aggressively cull the number of nuclei
            isKingNucleus = false;
            foundKingNucleus = false;
            nucleusSearchCooldown = 2;
            G.indicatorString.append("CULL_NUCLEUS ");
        }
        if (isKingNucleus) {
            // isKingNucleus not necessarily already on the target
            if (!G.me.equals(newKingTarget)) {
                Motion.bugnavTowards(newKingTarget, Motion.lookbackMicro);
            }
            // constantly broadcast this
            Comms.squeak(Comms.constructMessage(Comms.MessageType.KING_NUCLEUS, 0));
            // spin
            Motion.turn(G.facing.rotateRight().rotateRight());
            // try to form
            if (G.rc.canBecomeRatKing()) {
                G.rc.becomeRatKing();
                // the queue is useless now
                POI.newCheeseMineQueue.clear();
            }
            G.indicatorString.append("IS_NUCLEUS ");
            if (ENABLE_INDICATORS) {
                G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                G.setIndicatorLineSafe(G.me, newKingTarget, 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.NORTHWEST), G.me.add(Direction.NORTHEAST), 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.NORTHEAST), G.me.add(Direction.SOUTHEAST), 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.SOUTHEAST), G.me.add(Direction.SOUTHWEST), 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.SOUTHWEST), G.me.add(Direction.NORTHWEST), 255, 100, 0);
            }
        } else {
            // don't randomly create a king nucleus out in the middle of nowhere (and no redundant checks)
            if (!foundKingNucleus && !newKingTargetObstructed && G.me.distanceSquaredTo(newKingTarget) < NEW_KING_MIN_DIST_OBSTRUCT_CHECK) {
                MapInfo[] targetAreaInfos = G.getMapDataRect(G.clampLocationToMap(newKingTarget.add(Direction.NORTHWEST)), G.clampLocationToMap(newKingTarget.add(Direction.NORTHEAST)));
                for (int i = targetAreaInfos.length; --i >= 0;) {
                    if (targetAreaInfos[i] != null && targetAreaInfos[i].isWall()) {
                        newKingTargetObstructed = true;
                        break;
                    }
                }
                RobotInfo r;
                for (int i = G.allyRobots.size(); --i >= 0;) {
                    if ((r = G.allyRobots.get(i)).getType() == UnitType.RAT_KING && G.getChebyshevDistance(r.getLocation(), newKingTarget) <= 2) {
                        newKingTargetObstructed = true;
                        break;
                    }
                }
            }
            if (newKingTargetObstructed) {
                // greedily grab locations (using all the bytecode in the world to do so)
                Motion.spreadRandomly();
                G.indicatorString.append("OBSTRUCTED ");
                MapLocation seedLoc = getNewKingNucleusLocation();
                if (seedLoc != null) {
                    newKingTarget = seedLoc;
                    foundKingNucleus = true;
                    isKingNucleus = true;
                    // squeak this to try and stop other rats from also becoming nucleus
                    Comms.squeak(Comms.constructMessage(Comms.MessageType.KING_NUCLEUS, 0));
                    // probably go sit on it
                    Motion.bugnavTowards(newKingTarget, Motion.lookbackMicro);
                    G.indicatorString.append("IS_NUCLEUS=").append(newKingTarget).append(' ');
                    if (ENABLE_INDICATORS) {
                        G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                        G.setIndicatorLineSafe(G.me, newKingTarget, 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.NORTHWEST), newKingTarget.add(Direction.NORTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.NORTHEAST), newKingTarget.add(Direction.SOUTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.SOUTHEAST), newKingTarget.add(Direction.SOUTHWEST), 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.SOUTHWEST), newKingTarget.add(Direction.NORTHWEST), 255, 100, 0);
                    }
                }
            } else {
                // not a nucleus and target not obstructed
                int numRats = 0;
                for (int i = 9; --i >= 0;) {
                    if (G.rc.canSenseRobotAtLocation(newKingTarget.add(G.ALL_DIRECTIONS[i])))
                        numRats++;
                }
                Motion.lookbackPriorityTarget = newKingTarget;
                if (numRats < 7) {
                    if (!G.me.isAdjacentTo(newKingTarget) || !G.rc.canSenseRobotAtLocation(newKingTarget)) {
                        // sit there once we're there (but also become nucleus if no nucleus)
                        Motion.bugnavTowards(newKingTarget, Motion.lookbackMicro);
                    }
                    G.indicatorString.append("NUCLEUS_<7 ");
                } else if (numRats > 7 && G.getChebyshevDistance(G.me, newKingTarget) <= 2) {
                    Motion.bugnavAway(newKingTarget, Motion.lookbackMicro);
                    G.indicatorString.append("NUCLEUS_>7 ");
                } else {
                    Motion.bugnavAround(newKingTarget, 2, 15);
                    G.indicatorString.append("NUCLEUS_=7 ");
                }
                Motion.lookbackPriorityTarget = null;
                if (G.me.equals(newKingTarget)) {
                    foundKingNucleus = true;
                    isKingNucleus = true;
                    G.indicatorString.append("IS_NUCLEUS=").append(newKingTarget).append(' ');
                    if (ENABLE_INDICATORS) {
                        G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.NORTHWEST), G.me.add(Direction.NORTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.NORTHEAST), G.me.add(Direction.SOUTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.SOUTHEAST), G.me.add(Direction.SOUTHWEST), 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.SOUTHWEST), G.me.add(Direction.NORTHWEST), 255, 100, 0);
                    }
                }
                if (ENABLE_INDICATORS) {
                    G.setIndicatorLineSafe(G.me, newKingTarget, mode.r, mode.g, mode.b);
                    G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                }
            }
        }
        // just in case we have cheese
        if (G.me.distanceSquaredTo(kingLocation) <= 12) {
            // very aggressively transfer cheese
            if (G.rc.canTransferCheese(kingLocation, G.rc.getRawCheese())) {
                G.rc.transferCheese(kingLocation, G.rc.getRawCheese());
            }
        }
    }

    private static MapLocation getNewKingNucleusLocation() throws GameActionException {
        ZLocationSet locs = Codegen.getNewKingNucleusLocationCodegen();
        if (locs.isEmpty())
            return null;
        // non-codegen king exclusion (still expensive)
        ZLocationSet filtered = locs;
        if (!G.allyKings.isEmpty()) {
            // expensive copy
            filtered = locs.clone();
            MapLocation check;
            for (int i = locs.size(); --i >= 0;) {
                check = locs.get(i);
                for (int j = G.allyKings.size(); --j >= 0;) {
                    if (G.getChebyshevDistance(check, G.allyKings.get(j).getLocation().translate(-G.me.x + 1, -G.me.y + 1)) <= 2) {
                        filtered.remove(check);
                    }
                }
            }
        }
        if (filtered.isEmpty())
            return null;
        if (ENABLE_INDICATORS) {
            for (MapLocation l : filtered) {
                G.setIndicatorDotSafe(G.me.translate(l.x - 1, l.y - 1), 255, 180, 0);
            }
        }
        if (filtered.contains(1, 1))
            return G.me;
        return (filtered.get(ZRandom.randInt(filtered.size())).translate(G.me.x - 1, G.me.y - 1));
    }

    /* -------- POST -------- */

    private static void runPost() throws GameActionException {
        tryPickupCheese();

        // combat info takes priority
        broadcastCombatInfo();
        // also try to transfer info to kings if possible (transfer radius is 12)
        if (G.me.distanceSquaredTo(kingLocation) <= 12 && Comms.canSqueak() && !POI.newCheeseMineQueue.isEmpty()) {
            // 12 bit loc, 3 bit symmetry mask, 2 bit known symmetry
            int message = POI.getSymmetryBitmask() << 12 | Comms.packLocation12(POI.newCheeseMineQueue.poll());
            Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, message));
        }
        // POI is lowest priority
        POI.spreadPOIInfo();
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }

    public static void broadcastCombatInfo() {}
}
