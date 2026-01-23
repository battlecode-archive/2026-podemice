package WhitneyHouston;

import battlecode.common.*;
public class Navigation {
    static Robot r;
    static RobotController rc;
    static MapLocation lastTarget = null, lastPosition = null,
            lastBugNavPos = null, lastLastBugNavPos = null;
    static MapLocation target;
    static Direction lastDir = null;

    static int stuckCnt, outerStuckCnt = 0;
    static int minDistToTarget;

    static int lastBFTry = -1000, lastBFSuccess = -1000,
            lastBlurryBFTry = -1000, lastBlurryBFSuccess = -1000;


    static void initNav(RobotController rc, Robot r) {
        Navigation.rc = rc;
        Navigation.r = r;
    }

    static Direction navigate(MapLocation target) throws GameActionException {
        Navigation.target = target;
        if (!rc.isMovementReady())
            return Direction.CENTER;

        if (lastTarget == null || lastTarget.distanceSquaredTo(target) > 3) { // sufficiently new target
            // reset nav
            lastTarget = target;
            lastPosition = null;
            minDistToTarget = rc.getLocation().distanceSquaredTo(target);

            lastBFTry = lastBFSuccess = lastBlurryBFTry = lastBlurryBFSuccess = -1000;
        }

        if (!rc.getLocation().equals(lastPosition)) {
            lastDir = rc.getLocation().directionTo(target);
            lastPosition = rc.getLocation();

            if (minDistToTarget > rc.getLocation().distanceSquaredTo(target) - 2) {
                minDistToTarget = rc.getLocation().distanceSquaredTo(target);
            }

            outerStuckCnt = 0;
        } else {
            lastBFSuccess--;
            lastBlurryBFSuccess--;
            outerStuckCnt++;
        }

        // to prevent blockages
        // 10 is a big number so hopefully won't happen accidentally
        if (outerStuckCnt >= 10 && rc.getType() != UnitType.RAT_KING) rc.disintegrate();

        if (rc.onTheMap(lastTarget) && Util.distance(rc.getLocation(), lastTarget) <= 7 &&
                (rc.getRoundNum() > lastBFTry + 5 || rc.getRoundNum() <= lastBFSuccess + 3)) {
            lastBFTry = rc.getRoundNum();

            Direction dir;
            BellmanFordNavigator.clearInvalids(false, rc.getLocation());
            if (rc.getRoundNum() > lastBFSuccess + 3) { // don't reuse previous result
                BellmanFordNavigator.navigate(rc.getLocation(), lastTarget);
            }

            if (BellmanFordNavigator.getBFDist(false, rc.getLocation()) != Constants.INF) {
                dir = evaluateDirs(false);

                if (dir != null) {
                    rc.setIndicatorDot(rc.getLocation().add(dir), 128, 128, 255);
                    if (rc.canMove(dir)) lastBFSuccess = rc.getRoundNum();
                    return dir;
                }
            }
        }

//        Debug.appendWord("BF1. ");

        if (rc.onTheMap(lastTarget) && Util.distance(rc.getLocation(), lastTarget) <= 15 &&
                (rc.getRoundNum() > lastBlurryBFTry + 5 || rc.getRoundNum() <= lastBlurryBFSuccess + 3)) {
            lastBlurryBFTry = rc.getRoundNum();

            Direction dir;
            BellmanFordNavigator.clearInvalids(true, rc.getLocation());
            if (rc.getRoundNum() > lastBlurryBFSuccess + 3) { // don't reuse previous result
                BellmanFordNavigator.navigateBlurry(rc.getLocation(), lastTarget);
            }

//            Debug.appendWord("BF2-1. ");

            if (BellmanFordNavigator.getBFDist(true, rc.getLocation()) != Constants.INF) {
//                Debug.appendWord("BF2-2. ");

                dir = evaluateDirs(true);
                if (dir != null) {
                    rc.setIndicatorDot(rc.getLocation().add(dir), 255, 128, 128);
                    if (rc.canMove(dir)) lastBlurryBFSuccess = rc.getRoundNum();
                    return dir;
                }
            }
        }

//        Debug.appendWord("BF2. ");

        if (Robot.closeCat != null) {
            lastDir = pureEvalDirs();

//            Debug.appendWord("Pure eval. ");
        }
        else {
            lastDir = BugNav.getMoveDir();

//            Debug.appendWord("Bug. ");
        }

        if (lastDir == null)
            return Direction.CENTER;

        return lastDir;
    }

    static Direction evaluateDirs(boolean blurry) {
        Direction desiredDir = null;
        int bestScore = -Constants.INF;

        for (int i=8; i>=0; i--) {
            Direction dir = Constants.allDirections[i];
            MapLocation dest;
            if (blurry) {
                dest = new MapLocation(
                (rc.getLocation().x + 2 * dir.dx) / 2 * 2,
                (rc.getLocation().y + 2 * dir.dy) / 2 * 2
                );
            } else {
                dest = rc.getLocation().add(dir);
            }

            if (!rc.onTheMap(dest)) continue;

            int dist = BellmanFordNavigator.getBFDist(blurry, dest);
            if (dist == Constants.INF || (!blurry
                    && (rc.canSenseRobotAtLocation(dest) || !rc.canMove(dir))))
                continue;

            int score = -dist * 1000 - dest.distanceSquaredTo(lastTarget);
            if (Robot.closeCat != null && Util.canCatSee(Robot.closeCat, dest))
                score -= 30000 - Robot.closeCat.location.distanceSquaredTo(dest) * 100;

            if (Robot.closeCat == null)
                score += Cache.getNumCloseAlly(dest) * 100;
            score -= Cache.getNumCloseEnemy(dest) * 300;

            if (dir.dx != 0 && dir.dy != 0)
                score += 400;

            if (score > bestScore) {
                desiredDir = dir;
                bestScore = score;
            }
        }

        return blurry
                ? BellmanFordNavigator.blurReconstructionHelper(
                        rc.getLocation(),
                        new MapLocation(
                        (rc.getLocation().x + 2 * desiredDir.dx) / 2 * 2,
                        (rc.getLocation().y + 2 * desiredDir.dy) / 2 * 2
                        )
                )
                : desiredDir;
    }

    static Direction pureEvalDirs() {
        Direction desiredDir = null;
        int bestScore = -Constants.INF;

        for (int i=8; i>=0; i--) {
            Direction dir = Constants.allDirections[i];
            if (!rc.canMove(dir)) continue;

            MapLocation dest = rc.getLocation().add(dir);

            int score = -dest.distanceSquaredTo(lastTarget) * 50;
            if (Robot.closeCat != null && Util.canCatSee(Robot.closeCat, dest))
                score -= 30000 - Robot.closeCat.location.distanceSquaredTo(dest) * 100;

            if (Robot.closeCat == null)
                score -= Cache.getNumCloseAlly(dest) * 50;

            if (dir.dx != 0 && dir.dy != 0)
                score += 400;

            if (score > bestScore) {
                desiredDir = dir;
                bestScore = score;
            }
        }

        return desiredDir;
    }

    static Direction ratKingDirEval() {
        Direction desiredDir = null;
        int bestScore = -Constants.INF;

        for (int i=8; i>=0; i--) {
            Direction dir = Constants.allDirections[i];
            if (!rc.canMove(dir)) continue;

            MapLocation dest = rc.getLocation().add(dir);

            int score = 0;
            if (Robot.closeCat != null)
                score -= 20000 - dest.distanceSquaredTo(Robot.closeCat.location) * 10000;

            score -= Cache.getNumCloseEnemyKing(dest) * 3000;

//            int turn = rc.getRoundNum() / 4;
//            if (turn % 15 == 0)
//                score -= Robot.center.distanceSquaredTo(dest) * 40;

            if (dir == Direction.CENTER)
                score += 100;

            if (score > bestScore) {
                desiredDir = dir;
                bestScore = score;
            }
        }

        return desiredDir;
    }














    static class BugNav {
        static DirectionStack dirStack = new DirectionStack();
        static MapLocation prevTarget = null; // previous target
        static int currentTurnDir = 0;
        static final int MAX_DEPTH = 15;
        static final int BYTECODE_CUTOFF = 6000;

        static Direction turn(Direction dir) {
            return currentTurnDir == 0 ? dir.rotateLeft() : dir.rotateRight();
        }

        static Direction turn(Direction dir, int turnDir) {
            return turnDir == 0 ? dir.rotateLeft() : dir.rotateRight();
        }

        static Direction getMoveDir() throws GameActionException {
            // different target? ==> previous data does not help!
            if (prevTarget == null || target.distanceSquaredTo(prevTarget) > 0) {
                resetPathfinding();
            }
            prevTarget = target;
            if (lastBugNavPos == rc.getLocation()) {
                stuckCnt++;
            } else {
                lastLastBugNavPos = lastBugNavPos;
                lastBugNavPos = rc.getLocation();
            }
            if (dirStack.size == 0) {
                Direction dir = rc.getLocation().directionTo(target);
                if (canMoveOrFill(dir)) {
                    return dir;
                }
                currentTurnDir = getTurnDir(dir);
                Direction dirL = dir.rotateLeft();
                Direction dirR = dir.rotateRight();

                MapLocation locL = rc.getLocation().add(dirL);
                MapLocation locR = rc.getLocation().add(dirR);

                if (currentTurnDir == 0) {
                    if (canMoveOrFill(dirL) && !locL.equals(lastLastBugNavPos)) { return dirL; }
                    if (canMoveOrFill(dirR) && !locR.equals(lastLastBugNavPos)) { return dirR; }
                } else {
                    if (canMoveOrFill(dirR) && !locR.equals(lastLastBugNavPos)) { return dirR; }
                    if (canMoveOrFill(dirL) && !locL.equals(lastLastBugNavPos)) { return dirL; }
                }

                // obstacle encountered, rotate and add new dirs to stack
                while (!canMoveOrFill(dir) && dirStack.size < 8) {
                    rc.setIndicatorDot(rc.getLocation().add(dir), 255, 255, 0);
                    if (!rc.onTheMap(rc.getLocation().add(dir))) {
                        currentTurnDir ^= 1;
                        dirStack.clear();
                        return null; // do not move
                    }
                    dirStack.push(dir);
                    dir = turn(dir);
                }
                rc.setIndicatorDot(rc.getLocation().add(dir), 255, 255, 0);
                if (dirStack.size != 8) {
                    return dir;
                }
            }
            else {
                // TODO: don't understand this (why pop 2?)
                // dxx
                // xo
                // x
                // suppose you are at o, x is wall, and d is another duck, you are pathing left and bugging up rn
                // and the duck moves away, you wanna take its spot
                if (dirStack.size > 1 && canMoveOrFill(dirStack.top(2))) {
                    dirStack.pop(2);
                }
                while (dirStack.size > 0 && canMoveOrFill(dirStack.top())) {
                    dirStack.pop();
                }
                if (dirStack.size == 0) {
                    Direction dir = rc.getLocation().directionTo(target);
                    if (canMoveOrFill(dir)) {
                        return dir;
                    }
                    Direction dirL = dir.rotateLeft();
                    if (canMoveOrFill(dirL)) {
                        return dirL;
                    }
                    Direction dirR = dir.rotateRight();
                    if (canMoveOrFill(dirR)) {
                        return dirR;
                    }
                    dirStack.push(dir);
                }
                // keep rotating and adding things to the stack
                Direction curDir;
                int stackSizeLimit = Math.min(DirectionStack.STACK_SIZE, dirStack.size + 8);
                while (dirStack.size > 0 && !canMoveOrFill(curDir = turn(dirStack.top()))) {
                    if (!rc.onTheMap(rc.getLocation().add(curDir))) {
                        currentTurnDir ^= 1;
                        dirStack.clear();
                        return null; // do not move
                    }
                    dirStack.push(curDir);
                    if (dirStack.size == stackSizeLimit) {
                        dirStack.clear();
                        return null;
                    }
                }
                Direction moveDir = dirStack.size == 0 ? dirStack.dirs[0] : turn(dirStack.top());
                if (canMoveOrFill(moveDir)) {
                    return moveDir;
                }
            }
            return null;
        }

        static int simulate(int turnDir, Direction dir) throws GameActionException {
            MapLocation now = rc.getLocation();
            DirectionStack dirStack = new DirectionStack();
            while (!canPass(now, dir) && dirStack.size < 8) {
                dirStack.push(dir);
                dir = turn(dir, turnDir);
            }
            now = now.add(dir);
            int ans = 1;

            while (!now.isAdjacentTo(target)) {
                if (ans > MAX_DEPTH || Clock.getBytecodesLeft() < BYTECODE_CUTOFF) {
                    break;
                }
                Direction moveDir = now.directionTo(target);
                if (dirStack.size == 0) {
                    if (!canPass(now, moveDir)) {
                        // obstacle encountered, rotate and add new dirs to stack
                        while (!canPass(now, moveDir) && dirStack.size < 8) {
                            dirStack.push(moveDir);
                            moveDir = turn(moveDir, turnDir);
                        }
                    }
                } else {
                    if (dirStack.size > 1 && canPass(now, dirStack.top(2))) {
                        dirStack.pop(2);
                    }
                    while (dirStack.size > 0 && canPass(now, dirStack.top())) {
                        dirStack.pop();
                    }

                    while (dirStack.size > 0 && !canPass(now, turn(dirStack.top(), turnDir))) {
                        dirStack.push(turn(dirStack.top(), turnDir));
                        if (dirStack.size > 8) {
                            return -1;
                        }
                    }
                    moveDir = dirStack.size == 0 ? dirStack.dirs[0] : turn(dirStack.top(), turnDir);
                }
                now = now.add(moveDir);
                ans++;
            }
//            Robot.rc.setIndicatorDot(now, turnDir == 0? 255 : 0, 0, turnDir == 0? 0 : 255);
            return ans + Util.distance(now, target);
        }

        static int getTurnDir(Direction dir) throws GameActionException {
            MapLocation loc = rc.getLocation().add(dir);
//            if (rc.canSenseLocation(loc) && rc.senseRobotAtLocation(loc) != null)
//                return FastMath.rand256() % 2;
//            Debug.bytecodeDebug += "  turnDir=" + Clock.getBytecodeNum();
            int ansL = simulate(0, dir);
            int ansR = simulate(1, dir);
//            Debug.bytecodeDebug += "  turnDir=" + Clock.getBytecodeNum();
//            Debug.printString(Debug.PATHFINDING, String.format("t%d|%d", ansL, ansR));
            if (ansL == -1 || ansR == -1 || ansL == ansR) return r.rng.nextInt(0, 2);
            if (ansL <= ansR) {
                return 0;
            }
            else {
                return 1;
            }
        }

        // clear some of the previous data
        static void resetPathfinding() {
            dirStack.clear();
            stuckCnt = 0;
            lastBugNavPos = null;
        }

        static boolean canMoveOrFill(Direction dir) throws GameActionException {
            MapLocation loc = rc.getLocation().add(dir);
            if (rc.canMove(dir)) {
                // TODO: Implement once caching nearby allies
//                // it is not ok to move onto a tile to block a teammate's movement
//                for (int i = Cache.nearbyFriends.length; --i >= 0;) {
//                    RobotInfo ally = Cache.nearbyFriends[i];
//                    if (!ally.location.isAdjacentTo(loc))
//                        continue;
//                    boolean ok = false;
//                    for (Direction d: Robot.directions) {
//                        MapLocation a = ally.location.add(d);
//                        if (rc.canSenseLocation(a) && rc.sensePassability(a) && (rc.senseRobotAtLocation(a) == null || a.equals(rc.getLocation())) && !loc.equals(a)) {
//                            ok = true;
//                            break;
//                        }
//                    }
//                    if (!ok) {
//                        Debug.setIndicatorDot(Debug.MICRO, rc.getLocation().add(dir), 255, 0, 0);
//                        return false;
//                    }
//                }
                return true;
            }

            if (!rc.onTheMap(loc)) return false;

            if (!rc.canSenseLocation(loc))
                return Robot.directTiles[loc.x][loc.y] != -1;
                // naively assume we can pass until we're shown we can't

            MapInfo info = rc.senseMapInfo(loc);
            if (info.isDirt()) {
                if (rc.canMove(dir.rotateLeft()) || rc.canMove(dir.rotateRight()))
                    return false;
                if (rc.getRawCheese() < GameConstants.DIG_DIRT_CHEESE_COST && rc.getGlobalCheese() < 200)
                    return false;
                int wall_cnt = 0;
                boolean lastWall = false;
                for (Direction d : Robot.directions) {
                    // technically this doesn't wrap around... future TODO
                    MapLocation adjLoc = loc.add(d);
                    if (!rc.canSenseLocation(adjLoc) || rc.senseMapInfo(adjLoc).isWall()) {
                        if (!lastWall) {
                            wall_cnt++;
                        }
                    } else {
                        lastWall = false;
                    }
                }
                // We must be allowed to remove water if it is adjacent to two non-connected walls
                if (wall_cnt > 1)
                    return true;
                MapLocation N = loc.add(Direction.NORTH);
                MapLocation E = loc.add(Direction.EAST);
                MapLocation S = loc.add(Direction.SOUTH);
                MapLocation W = loc.add(Direction.WEST);
                boolean canN = rc.canSenseLocation(N) && rc.sensePassability(N) || Robot.directTiles[N.x][N.y] != -1;
                boolean canE = rc.canSenseLocation(E) && rc.sensePassability(E) || Robot.directTiles[E.x][E.y] != -1;
                boolean canS = rc.canSenseLocation(S) && rc.sensePassability(S) || Robot.directTiles[S.x][S.y] != -1;
                boolean canW = rc.canSenseLocation(W) && rc.sensePassability(W) || Robot.directTiles[W.x][W.y] != -1;
                // we must be allowed to remove water
                if (!canN && !canS) return true;
                if (!canE && !canW) return true;
                return false;
            }
            return false;
        }

        static boolean canPass(MapLocation loc, Direction targetDir) throws GameActionException {
            MapLocation newLoc = loc.add(targetDir);
            if (!rc.onTheMap(newLoc))
                return false;
            if (rc.canSenseLocation(newLoc)) {
                return rc.sensePassability(newLoc);
            } else {
                // since this is used only in simulation,
                // have the simulation be naively optimistic
                return Robot.directTiles[loc.x][loc.y] >= 0;
            }
        }
    }

    static class BellmanFordNavigator {
        static final int MAX_BF_STEPS = 7;

        static long[] passable = new long[62];
        static long[][] history = new long[MAX_BF_STEPS+1][62]; // what tiles are passable at what turns
        static int startX, startY, endX;

        // for a blurry 2x2 BF for longer distances
        static long[] blurPassable = new long[32];
        static long[][] blurHistory = new long[MAX_BF_STEPS+1][32];
        static int[][] myRecord = new int[60][60], blobs = new int[30][30];
        static int blurStartX, blurStartY, blurEndX;

        static void setPassable(MapLocation loc, boolean val) {
            int x = loc.x, y = loc.y;

            long mask = 1L << (y+1);
            passable[x+1] &= ~mask;
            if (val) passable[x+1] |= mask;

            int posNeg = (val ? 1 : -1);
            blobs[x/2][y/2] += posNeg - myRecord[x][y];
            myRecord[x][y] = posNeg;

            mask = 1L << (y/2+1);
            blurPassable[x/2+1] &= ~mask;
            if (blobs[x/2][y/2] > 0) {
                blurPassable[x/2+1] |= mask;
            }
        }

        static void setPassableBlur(MapLocation loc, int posNeg) {
            int x = loc.x, y = loc.y;

            blobs[x/2][y/2] += posNeg - myRecord[x][y];
            myRecord[x][y] = posNeg;

            long mask = 1L << ((y+1)/2+1);
            blurPassable[x/2+1] &= ~mask;
            if (blobs[x/2][(y+1)/2] > 0) {
                blurPassable[x/2+1] |= mask;
            }
        }

        static void navigate(MapLocation start, MapLocation end) throws GameActionException {
            BellmanFordNavigator.reset(start, end);

            for (int i=1; i<8; i++) {
                BellmanFordNavigator.updateFromPrev(i);
            }

//            Navigation.BellmanFordNavigator.drawHistory(7);
        }

        static void navigateBlurry(MapLocation start, MapLocation end) throws GameActionException {
            BellmanFordNavigator.resetBlur(start, end);

            for (int i=1; i<8; i++) {
                BellmanFordNavigator.updateFromPrevBlur(i);
            }

//            Navigation.BellmanFordNavigator.drawBlurHistory(7);
        }

        static void reset(MapLocation start, MapLocation end) {
            if (start == null || end == null) return;

            startX = start.x+1; startY = start.y+1;
            for (int i=MAX_BF_STEPS; i>=0; i--) history[i][startX] = 0;

            endX = end.x+1;
            history[0][endX] = 1L << (end.y+1);

            if (endX - MAX_BF_STEPS - 1 >= 0)
                history[MAX_BF_STEPS][endX - MAX_BF_STEPS - 1] = 0;
            if (endX + MAX_BF_STEPS + 1 < 62)
                history[MAX_BF_STEPS][endX + MAX_BF_STEPS + 1] = 0;
        }

        static void resetBlur(MapLocation start, MapLocation end) {
            if (start == null || end == null) return;

            blurStartX = start.x/2+1; blurStartY = start.y/2+1;
            for (int i=MAX_BF_STEPS; i>=0; i--) blurHistory[i][blurStartX] = 0;

            blurEndX = end.x/2+1;
            blurHistory[0][blurEndX] = 1L << ((end.y+1)/2+1);

            if (blurEndX - MAX_BF_STEPS - 1 >= 0)
                blurHistory[MAX_BF_STEPS][blurEndX - MAX_BF_STEPS - 1] = 0;
            if (blurEndX + MAX_BF_STEPS + 1 < 32)
                blurHistory[MAX_BF_STEPS][blurEndX + MAX_BF_STEPS + 1] = 0;
        }

        static void updateFromPrev(int turn) {
            int ub = endX+turn, lb = endX-turn-1;

            long[] h1 = history[turn-1], h = history[turn];

            if (ub < rc.getMapWidth()) h1[ub+1] = 0;
            else ub = rc.getMapWidth();
            h1[ub] = 0;

            if (lb > 0) h1[lb+1] = 0;
            else lb = 0;
            h1[lb] = 0;

            for (int i=ub; i>lb; i--) {
                h[i] = (h1[i] | h1[i+1] | h1[i-1]);
                h[i] |= ((h[i] << 1) | (h[i] >> 1));
                h[i] &= passable[i];
            }
        }

        static void updateFromPrevBlur(int turn) {
            int ub = Math.min(blurEndX+turn, rc.getMapWidth()/2),
                    lb = Math.max(blurEndX-turn-1, 0);

            blurHistory[turn-1][ub  ] = 0;
            if (ub < rc.getMapWidth()/2) blurHistory[turn-1][ub+1] = 0;
            blurHistory[turn-1][lb  ] = 0;
            if (lb > 0) blurHistory[turn-1][lb+1] = 0;

            for (int i=ub; i>lb; i--) {
                blurHistory[turn][i] = (blurHistory[turn-1][i] | blurHistory[turn-1][i+1] | blurHistory[turn-1][i-1]) & blurPassable[i];
                blurHistory[turn][i] |= ((blurHistory[turn][i] << 1) | (blurHistory[turn][i] >> 1)) & blurPassable[i];
            }
        }

        static void drawHistory(int turn) throws GameActionException {
            for (int i=rc.getMapWidth(); i>0; i--) {
                if (history[turn][i] == 0) continue;

                long val = history[turn][i];
                int j = 0;
                while ((val >>= 1) > 0) {
                    if (val % 2 == 1) {
                        rc.setIndicatorDot(new MapLocation(i-1, j), 128, 128, 255);
                    }

                    j++;
                }
            }
        }

        static void drawBlurHistory(int turn) throws GameActionException {
            for (int i=(rc.getMapWidth()+1)/2; i>0; i--) {
                if (blurHistory[turn][i] == 0) continue;

                long val = blurHistory[turn][i];
                int j = 0;
                while ((val >>= 1) > 0) {
                    if (val % 2 == 1) {
                        rc.setIndicatorDot(new MapLocation(2*(i-1), 2*j), 128, 128, 255);
                    }

                    j++;
                }
            }
        }

        /**
         * Clears out invalid values at x-positions that weren't really updated.
         */
        static void clearInvalids(boolean blurry, MapLocation start) {
            if (!blurry) {
                int sx = start.x+1;
                for (int x=sx-1; x<=sx+1; x++) {
                    for (int i=Math.min(Math.abs(x-endX)-1, MAX_BF_STEPS); i>=0; i--)
                        history[i][x] = 0;
                }
            } else {
                int sx = start.x/2+1;
                for (int x=sx-1; x<=sx+1; x++) {
                    for (int i=Math.min(Math.abs(x-blurEndX)-1, MAX_BF_STEPS); i>=0; i--)
                        blurHistory[i][x] = 0;
                }
            }
        }

        static int getBFDist(boolean blurry, MapLocation loc) {
            long[][] hist;
            int x, y;

            if (blurry) {
                hist = blurHistory;
                x = loc.x/2+1;
                y = loc.y/2+1;
            } else {
                hist = history;
                x = loc.x+1;
                y = loc.y+1;
            }

            if ((hist[MAX_BF_STEPS][x] & (1L << y)) == 0) return Constants.INF;

            int turn = 0;
            while ((hist[turn][x] & (1L << y)) == 0) turn++;
            return turn-1;
        }

//        /**
//         * Gets the move without needing to do an entire new BF iteration
//         * @param start The new start location
//         */
//        static Direction reconstructLastMove(boolean blurry, MapLocation start) {
//            startX = start.x+1;
//            startY = start.y+1;
//            for (int x=startX-1; x<=startX+1; x++) {
//                for (int i=Math.min(Math.abs(x-endX)-1, MAX_BF_STEPS); i>=0; i--)
//                    history[i][x] = 0;
//            }
//
//            blurStartX = start.x/2+1;
//            blurStartY = start.y/2+1;
//            for (int x=blurStartX-1; x<=blurStartX+1; x++) {
//                for (int i=Math.min(Math.abs(x-blurEndX)-1, MAX_BF_STEPS); i>=0; i--)
//                    blurHistory[i][x] = 0;
//            }
//
//            return reconstructLastMove(blurry);
//        }
//
//        static Direction reconstructLastMove(boolean blurry) {
//            long[][] hist;
//            int x, y;
//            MapLocation loc;
//            Direction[] dirs;
//
//            if (blurry) {
//                x = blurStartX;
//                y = blurStartY;
//                loc = new MapLocation(blurStartX, blurStartY);
//                hist = blurHistory;
//                dirs = Constants.directionsPreferOrth;
//            } else {
//                x = startX;
//                y = startY;
//                loc = new MapLocation(startX, startY);
//                hist = history;
//                dirs = Constants.directionsPreferDiag;
//            }
//
//            if ((hist[MAX_BF_STEPS][x] & (1L << y)) == 0) return null;
//
//            int turn = 0;
//            while ((hist[turn][x] & (1L << y)) == 0) turn++;
//
//            // we're at our destination already
//            if (turn == 0) return Direction.CENTER;
//
//            for (int i=7; i>=0; i--) {
//                MapLocation newLoc = loc.add(dirs[i]);
//                if ((hist[turn-1][newLoc.x] & (1L << (newLoc.y))) != 0)
//                    return blurry
//                            ? blurReconstructionHelper(Robot.rc.getLocation(),
//                                    new MapLocation((newLoc.x-1)*2, (newLoc.y-1)*2))
//                            : Constants.directionsPreferDiag[i];
//            }
//
//            return null;
//        }

        /**
         * Helps with exact pathing using blurry BF
         *
         * start: exact location of rat
         * end: desired direction gridded to mod2 = 0
         */
        static Direction blurReconstructionHelper(MapLocation start, MapLocation end) {
            MapLocation gridStart = new MapLocation(start.x / 2 * 2, start.y / 2 * 2);
            int sx = start.x % 2, sy = start.y % 2;

            switch (gridStart.directionTo(end)) {
                case NORTH -> {
                    if ((passable[(start.x+1)] >> ((start.y+1)+1)) % 2 != 0) {
                        return Direction.NORTH;
                    } else return sx == 0 ? Direction.NORTHEAST : Direction.NORTHWEST;
                }
                case EAST -> {
                    if ((passable[(start.x+1)+1] >> (start.y+1)) % 2 != 0) {
                        return Direction.EAST;
                    } else return sy == 0 ? Direction.NORTHEAST : Direction.SOUTHEAST;
                }
                case SOUTH -> {
                    if ((passable[(start.x+1)] >> ((start.y+1)-1)) % 2 != 0) {
                        return Direction.SOUTH;
                    } else return sx == 0 ? Direction.SOUTHEAST : Direction.SOUTHWEST;
                }
                case WEST -> {
                    if ((passable[(start.x+1)-1] >> (start.y+1)) % 2 != 0) {
                        return Direction.WEST;
                    } else return sy == 0 ? Direction.NORTHWEST : Direction.SOUTHWEST;
                }
                case NORTHEAST -> {
                    MapLocation loc = (sx == 1 && sy == 1) ? start : gridStart.add(Direction.CENTER);
                    if ((passable[(loc.x+1)+1] >> ((loc.y+1)+1)) % 2 == 0) { // can't go directly
                        if ((blurPassable[(loc.x/2+1)+1] >> (loc.y/2+1)) == 1)
                            return blurReconstructionHelper(start, gridStart.add(Direction.EAST).add(Direction.EAST));
                        else
                            return blurReconstructionHelper(start, gridStart.add(Direction.NORTH).add(Direction.NORTH));
                    } else {
                        return Robot.rc.getLocation().directionTo(loc.add(Direction.NORTHEAST));
                    }
                }
                case SOUTHEAST -> {
                    MapLocation loc = (sx == 1 && sy == 0) ? start : gridStart.add(Direction.NORTH);
                    if ((passable[(loc.x+1)+1] >> ((loc.y+1)-1)) % 2 == 0) { // can't go directly
                        if ((blurPassable[(loc.x/2+1)+1] >> (loc.y/2+1)) == 1)
                            return blurReconstructionHelper(start, gridStart.add(Direction.EAST).add(Direction.EAST));
                        else
                            return blurReconstructionHelper(start, gridStart.add(Direction.SOUTH).add(Direction.SOUTH));
                    } else {
                        return Robot.rc.getLocation().directionTo(loc.add(Direction.SOUTHEAST));
                    }
                }
                case SOUTHWEST -> {
                    MapLocation loc = (sx == 0 && sy == 0) ? start : gridStart.add(Direction.NORTHEAST);
                    if ((passable[(loc.x+1)-1] >> ((loc.y+1)-1)) % 2 == 0) { // can't go directly
                        if ((blurPassable[(loc.x/2+1)-1] >> (loc.y/2+1)) == 1)
                            return blurReconstructionHelper(start, gridStart.add(Direction.WEST).add(Direction.WEST));
                        else
                            return blurReconstructionHelper(start, gridStart.add(Direction.SOUTH).add(Direction.SOUTH));
                    } else {
                        return Robot.rc.getLocation().directionTo(loc.add(Direction.SOUTHWEST));
                    }
                }
                case NORTHWEST -> {
                    MapLocation loc = (sx == 0 && sy == 1) ? start : gridStart.add(Direction.EAST);
                    if ((passable[(loc.x+1)-1] >> ((loc.y+1)+1)) % 2 == 0) { // can't go directly
                        if ((blurPassable[(loc.x/2+1)-1] >> (loc.y/2+1)) == 1)
                            return blurReconstructionHelper(start, gridStart.add(Direction.WEST).add(Direction.WEST));
                        else
                            return blurReconstructionHelper(start, gridStart.add(Direction.NORTH).add(Direction.NORTH));
                    } else {
                        return Robot.rc.getLocation().directionTo(loc.add(Direction.NORTHWEST));
                    }
                }
            }

            return null;
        }
    }
}

class DirectionStack {
    static int STACK_SIZE = 60;
    int size = 0;
    Direction[] dirs = new Direction[STACK_SIZE];

    final void clear() {
        size = 0;
    }

    final void push(Direction d) {
        dirs[size++] = d;
    }

    final Direction top() {
        return dirs[size - 1];
    }

    /**
     * Returns the top n element of the stack
     * @param n
     * @return
     */
    final Direction top(int n) {
        return dirs[size - n];
    }

    final void pop() {
        size--;
    }

    final void pop(int n) {
        size -= n;
    }
}