package CommunicationTesting;

import battlecode.common.*;
public class Navigation {
    static Robot r;
    static RobotController rc;
    static MapLocation lastTarget = null, lastPosition = null, lastBugNavPos = null;
    static MapLocation target;
    static Direction lastDir = null;

    static int turnsSinceProgress = 0, stuckCnt;
    static int minDistToTarget;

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
            turnsSinceProgress = 0;
            minDistToTarget = rc.getLocation().distanceSquaredTo(target);
        }

        turnsSinceProgress++;
        if (!rc.getLocation().equals(lastPosition)) {
            lastDir = rc.getLocation().directionTo(target);
            lastPosition = rc.getLocation();

            if (minDistToTarget > rc.getLocation().distanceSquaredTo(target)) {
                minDistToTarget = rc.getLocation().distanceSquaredTo(target);
                turnsSinceProgress = 0;
            }
        }

        rc.setIndicatorString("navage" + turnsSinceProgress);
        if (turnsSinceProgress > 2 && rc.getRoundNum() - r.catTurn > 5) {
            rc.setIndicatorString("bugnavving");
            lastDir = BugNav.getMoveDir();
        } else {
            lastDir = evaluateDirs();
        }

        if (lastDir == null)
            return Direction.CENTER;

        return lastDir;
    }

    static Direction evaluateDirs() {
        Direction desiredDir = Direction.CENTER;
        int bestScore = -30 + lastTarget.distanceSquaredTo(rc.getLocation()) * 3;
        if (r.lastSeenCat != null && rc.getRoundNum() - r.catTurn <= 10)
            bestScore -= 5 * r.lastSeenCat.location.distanceSquaredTo(rc.getLocation());

        for (int i=7; i>=0; i--) {
            Direction dir = RobotPlayer.directions[i];
            MapLocation dest = rc.getLocation().add(dir);
            int score = lastTarget.distanceSquaredTo(dest) * 3 +
                    (rc.canSenseLocation(dest) ? (rc.canMove(dir) ? -30 : 30) : 0);

            if (r.lastSeenCat != null && rc.getRoundNum() - r.catTurn <= 10)
                score -= 5 * r.lastSeenCat.location.distanceSquaredTo(dest);

            if (score < bestScore) {
                desiredDir = dir;
                bestScore = score;
            }
        }

        return desiredDir;
    }

    static MapLocation addMultipleDir(MapLocation loc, Direction dir, int dd) {
        return new MapLocation(loc.x + dir.dx * dd, loc.y + dir.dy * dd);
    }













    static class BugNav {
        static DirectionStack dirStack = new DirectionStack();
        static MapLocation prevTarget = null; // previous target
        static int currentTurnDir = (Math.random() > 0.5 ? 1 : 0);
        static int wallHugDir = 0;
        static int brokenWall = 0;
        static MapLocation oldBugNavPos = null;
        static final int MAX_DEPTH = 20;
        static final int BYTECODE_CUTOFF = 6000;

        static Direction turn(Direction dir) {
            return currentTurnDir == 0 ? dir.rotateLeft() : dir.rotateRight();
        }

        static Direction turn(Direction dir, int turnDir) {
            return turnDir == 0 ? dir.rotateLeft() : dir.rotateRight();
        }

        static boolean canSenseDirection(Direction dir) {
            return rc.canSenseLocation(rc.getLocation().add(dir));
        }

        static Direction getMoveDir() throws GameActionException {
            // different target? ==> previous data does not help!
            if (prevTarget == null || target.distanceSquaredTo(prevTarget) > 0) {
                resetPathfinding();
                currentTurnDir = getTurnDir(rc.getLocation().directionTo(target));
            }
            prevTarget = target;
            if (lastBugNavPos == rc.getLocation()) {
                stuckCnt++;
            }

            if (!rc.getLocation().equals(lastBugNavPos)) oldBugNavPos = lastBugNavPos;
            lastBugNavPos = rc.getLocation();

            int wallSensors = 0;
            MapLocation right = rc.getLocation().add(rc.getDirection().rotateRight());
            wallSensors += rc.onTheMap(right) && rc.sensePassability(right) ? 0 : 1;

            MapLocation left = rc.getLocation().add(rc.getDirection().rotateLeft());
            wallSensors += rc.onTheMap(left)  && rc.sensePassability(left) ? 0 : 2;

            if (wallSensors == 1) {
                wallHugDir = 0;
                brokenWall = 5;
            } else if (wallSensors == 2) {
                wallHugDir = 1;
                brokenWall = 5;
            } else if (wallSensors == 0) brokenWall--;

            if (dirStack.size == 0) {
                rc.setIndicatorString(dirStack.size + " " + brokenWall);
                Direction dir = brokenWall <= 0 ? rc.getLocation().directionTo(target) : rc.getDirection();

                if (brokenWall <= 0) {
                    if (canMoveGood(dir)) {
                        return dir;
                    }
                    Direction dirL = dir.rotateLeft();
                    if (canMoveGood(dirL)) {
                        return dirL;
                    }
                    Direction dirR = dir.rotateRight();
                    if (canMoveGood(dirR)) {
                        return dirR;
                    }
                } else dir = turn(dir, 1-wallHugDir);

                Direction startDir = dir;

                // obstacle encountered, rotate and add new dirs to stack
                while (!canMoveGood(dir) && dirStack.size < 8) {
//                    if (!rc.onTheMap(rc.getLocation().add(dir))) {
//                        currentTurnDir ^= 1;
//                        dirStack.clear();
//                        return null; // do not move
//                    }
                    if (rc.onTheMap(rc.getLocation().add(dir))) rc.setIndicatorDot(rc.getLocation().add(dir), 0, 255, 0);

                    if (canSenseDirection(dir)) {
                        dirStack.push(dir);
                    }
                    dir = turn(dir);
                    if (startDir.equals(dir)) break;

                    rc.setIndicatorString("sensing" + rc.canTurn());
                    if (!canSenseDirection(dir)) {
                        System.out.println(dir);
                        if (rc.onTheMap(rc.getLocation().add(dir))) rc.setIndicatorDot(rc.getLocation().add(dir), 255, 0, 0);
                        if (rc.canTurn())
                            rc.turn(turn(turn(turn(rc.getDirection(), wallHugDir), wallHugDir), wallHugDir));
                    }
                }
                if (dirStack.size != 8 && canSenseDirection(dir)) {
                    if (rc.canTurn() && brokenWall <= 0) rc.turn(turn(dir, currentTurnDir));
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
                if (dirStack.size > 1 && canMoveGood(dirStack.top(2))) {
                    dirStack.pop(2);
                }
                while (dirStack.size > 0 && canMoveGood(dirStack.top())) {
                    dirStack.pop();
                }
                if (dirStack.size == 0) {
                    Direction dir = rc.getLocation().directionTo(target);
                    if (canMoveGood(dir)) {
                        return dir;
                    }
                    Direction dirL = dir.rotateLeft();
                    if (canMoveGood(dirL)) {
                        return dirL;
                    }
                    Direction dirR = dir.rotateRight();
                    if (canMoveGood(dirR)) {
                        return dirR;
                    }
                    dirStack.push(dir);
                }
                // keep rotating and adding things to the stack
                Direction curDir;
                int stackSizeLimit = Math.min(DirectionStack.STACK_SIZE, dirStack.size + 8);
                while (dirStack.size > 0 && !canMoveGood(curDir = turn(dirStack.top()))) {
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
                if (canMoveGood(moveDir)) {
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
//            Debug.setIndicatorDot(Debug.PATHFINDING, now, turnDir == 0? 255 : 0, 0, turnDir == 0? 0 : 255);
            return ans + distance(now, target);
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

        // येह बाहुत बाहुत चहा
        public static int distance(MapLocation A, MapLocation B) {
            return Math.max(Math.abs(A.x - B.x), Math.abs(A.y - B.y));
        }

        // clear some of the previous data
        static void resetPathfinding() {
            dirStack.clear();
            stuckCnt = 0;
            lastBugNavPos = null;
        }


        /**
         * Tämä toiminto selvittää, voimmeko liikkua tiettyyn suuntaan hyvällä tavalla.
         * @param dir
         * @return To prawda czy fałsz
         * @throws GameActionException
         */
        static boolean canMoveGood(Direction dir) throws GameActionException {
            if (oldBugNavPos != null && oldBugNavPos.equals(rc.getLocation().add(dir))
                    && stuckCnt < 5) // might need to return down alley
                return false;

            if (!canSenseDirection(dir) || !rc.canMove(dir)) {
                return false;
            }

            return true;
        }

        static boolean canPass(MapLocation loc, Direction targetDir) throws GameActionException {
            MapLocation newLoc = loc.add(targetDir);
            if (!rc.onTheMap(newLoc))
                return false;
            if (rc.canSenseLocation(newLoc)) {
                return rc.sensePassability(newLoc);
            }
            return false;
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
