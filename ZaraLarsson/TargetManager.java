package ZaraLarsson;

import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class TargetManager {
    static final int CHEESE_BUFFER_SIZE = 12;

    public enum Objective {
        EXPLORATION,
        CHEESE,
        RETURN,
        ATTACK_RAT,
        DANGER,
        RETREAT,
        BUILD_RAT_KING
    }

    static MapLocation[] cheeseTowers = new MapLocation[CHEESE_BUFFER_SIZE];
    static MapLocation curTowerTarget = null;
    static int towerPointer = 0;
    static int towersSeen = 0, rotTower = 0, targetTurns = 0;

    static Objective curObjective;

    static int lastBFSuccess = -Constants.INF;
    static MapLocation lastBFTarget = null;
    static boolean wasBuildingKing = false;


    // called in initTurn()
    static void updateObjective() throws GameActionException {
        targetTurns++;
        if (curObjective == Objective.RETURN && Robot.rc.getRawCheese() == 0) {
            if (Robot.rc.readSharedArray(18) != 0x3FF) {
                curObjective = Objective.BUILD_RAT_KING;
                wasBuildingKing = true;
                return;
            }

            Robot.randomTarget = Util.randomPoint();
            targetTurns = 0;
            curObjective = Objective.EXPLORATION;
            wasBuildingKing = false;
            if (towerPointer > 0) {
//                resetExclusion();
//                curTowerTarget = closestNonExcluded(Robot.rc.getLocation());
                curTowerTarget = turnAlignedCheeseTower();
                curObjective = Objective.CHEESE;
            }
            return;
        }

        if (Cache.enemyCacheSize > 0 && !blockedEnemy()) {
            curObjective = Objective.ATTACK_RAT;
        } else if (Robot.closeCat != null &&
                Robot.closeCat.location.distanceSquaredTo(Robot.rc.getLocation()) <= 16) {
            curObjective = Objective.DANGER;
        } else if (wasBuildingKing && Robot.rc.readSharedArray(18) != 0x3FF) {
            wasBuildingKing = true;
            curObjective = Objective.BUILD_RAT_KING;
        } else if (Robot.rc.getRawCheese() >= (Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 2) {
            wasBuildingKing = false;
            curObjective = Objective.RETURN;
        } else if (towersSeen > 0 && curObjective != Objective.EXPLORATION) {
            wasBuildingKing = false;
            if (curObjective != Objective.CHEESE) {
//                resetExclusion();
//                curTowerTarget = closestNonExcluded(Robot.rc.getLocation());
                curTowerTarget = turnAlignedCheeseTower();
            }
            curObjective = Objective.CHEESE;
        } else {
            wasBuildingKing = false;
            curObjective = Objective.EXPLORATION;
        }
    }

    static void recordCheeseTower(MapLocation ml) {
        for (int i=0; i<CHEESE_BUFFER_SIZE; i++) {
            if (cheeseTowers[(i+towerPointer) % CHEESE_BUFFER_SIZE] != null && ml.distanceSquaredTo(
                    cheeseTowers[(i+towerPointer) % CHEESE_BUFFER_SIZE]
            ) <= 2) return;
        }

        cheeseTowers[towerPointer++] = ml;
        towerPointer %= CHEESE_BUFFER_SIZE;

        if (towersSeen < CHEESE_BUFFER_SIZE) towersSeen++;
    }

    static boolean blockedEnemy() throws GameActionException {
        RobotInfo ri = Cache.closestEnemy();
        if (ri == null) return false;

        MapLocation target = ri.location;
        if (lastBFTarget == null || target.distanceSquaredTo(lastBFTarget) > 2) {
            lastBFTarget = target;
            lastBFSuccess = -Constants.INF;
        }

        Navigation.BellmanFordNavigator.clearInvalids(false, Robot.rc.getLocation());
        if (Robot.rc.getRoundNum() > lastBFSuccess + 3) { // don't reuse previous result
            Navigation.BellmanFordNavigator.navigate(Robot.rc.getLocation(), lastBFTarget);
        }

        return Navigation.BellmanFordNavigator.getBFDist(false, Robot.rc.getLocation()) == Constants.INF;
    }

    static MapLocation closestCheeseTower(MapLocation from) throws GameActionException {
        int closest = -1, dist = Constants.INF;

        for (int i=0; i<CHEESE_BUFFER_SIZE; i++) {
            if (cheeseTowers[i] == null) continue;
            int myDist = cheeseTowers[i].distanceSquaredTo(from);
            if (myDist < dist) {
                closest = i;
                dist = myDist;
            }
        }

        return cheeseTowers[closest];
    }

    static MapLocation turnAlignedCheeseTower() throws GameActionException {
        int turn = Robot.rc.getRoundNum() / 20;
        return cheeseTowers[turn % towersSeen];
    }

    static boolean[] excluded = new boolean[CHEESE_BUFFER_SIZE];
    static void resetExclusion() {
        for (int i=0; i<CHEESE_BUFFER_SIZE; i++){
            excluded[i] &= Robot.rng.nextInt(0, 3) == 0;
        }
    }

    static void excludeTower(MapLocation l) {
        for (int i=0; i<CHEESE_BUFFER_SIZE; i++){
            if (l.equals(cheeseTowers[i])) {
                excluded[i] = true;
                return;
            }
        }
    }

    static MapLocation closestNonExcluded(MapLocation from) {
        MapLocation closest = null;
        for (int i=0; i<CHEESE_BUFFER_SIZE; i++) {
            if (!excluded[i] && cheeseTowers[i] != null && (closest == null
                    || closest.distanceSquaredTo(from) > cheeseTowers[i].distanceSquaredTo(from))
            ) {
                closest = cheeseTowers[i];
            }
        }

        if (closest == null) {
            resetExclusion();
            return closestNonExcluded(from);
        }

        return closest;
    }

    static MapLocation closestRatKingTower(MapLocation from, int myIndex) throws GameActionException {
        boolean[] blocked = new boolean[CHEESE_BUFFER_SIZE];

        for (int i=13; i<18; i++) {
            if (i == myIndex) continue;
            int loc = Robot.rc.readSharedArray(i);
            if (loc == 0x3FF) continue;

            MapLocation decode = Util.decodePosition(loc);
            MapLocation closest = null;
            int bestID = -1;
            for (int j=CHEESE_BUFFER_SIZE-1; j>=0; j--) {
                if (!blocked[j] && cheeseTowers[j] != null &&
                        (closest == null || closest.distanceSquaredTo(decode) > cheeseTowers[j].distanceSquaredTo(decode))
                && cheeseTowers[j].distanceSquaredTo(from) > cheeseTowers[j].distanceSquaredTo(decode)) {
                    closest = cheeseTowers[j];
                    bestID = j;
                }
            }

//            System.out.println(closest);

            if (bestID != -1) blocked[bestID] = true;
        }

        MapLocation closest = null;
        for (int j=CHEESE_BUFFER_SIZE-1; j>=0; j--) {
            if (!blocked[j] && cheeseTowers[j] != null &&
                    (closest == null || closest.distanceSquaredTo(from) > cheeseTowers[j].distanceSquaredTo(from))) {
                closest = cheeseTowers[j];
            }
        }

//        System.out.println(closest);
        if (closest == null) return cheeseTowers[0];
        return closest;
    }

    static MapLocation nextRotatingCheeseTower() {
        if (towersSeen == 0) return null;
        return cheeseTowers[(rotTower = (rotTower+1)%towersSeen)];
    }

    static void displayCheeseTowers() throws GameActionException {
        for (int i=0; i<CHEESE_BUFFER_SIZE; i++) {
            if (cheeseTowers[i] != null)
                Robot.rc.setIndicatorDot(cheeseTowers[i], 255, 0, 255);
        }
    }

    static MapLocation getTarget() throws GameActionException {
        switch (curObjective) {
            case RETREAT -> {
                return Robot.lastRatKingSeen;
            }
            case ATTACK_RAT -> {
                if (Robot.closestSensedEnemy != null) return Robot.closestSensedEnemy.location.add(Robot.closestSensedEnemy.direction.opposite());
                else return Cache.closestEnemy().location;
            }
            case CHEESE -> {
                if (Robot.closestCheese != null) {
                    return Robot.closestCheese;
                } else if (Robot.rc.getLocation().distanceSquaredTo(curTowerTarget) <= 16) {
                    if (Cache.allyCacheSize >= 4) {
                        if (Robot.rng.nextInt(0, 6) != 0) {
                            Robot.randomTarget = Util.randomPoint();
                            targetTurns = 0;
                            curObjective = Objective.EXPLORATION;
                            return Robot.randomTarget;
                        }

//                        excludeTower(curTowerTarget);
//                        curTowerTarget = closestNonExcluded(Robot.rc.getLocation());
                        curTowerTarget = turnAlignedCheeseTower();
                        return curTowerTarget;
                    }

                    return Util.addMultipleDir(
                            curTowerTarget,
                            Constants.directions[Robot.rng.nextInt(0, 8)],
                            2
                    );
                } else return curTowerTarget;
            }
            case DANGER -> {
                if (Robot.roundTarget != null) return Robot.roundTarget;
                return Util.nBehindCat(Robot.closeCat, 4);
            }
            case EXPLORATION -> {
                if (targetTurns >= 60 || Robot.rc.getLocation().distanceSquaredTo(Robot.randomTarget) <= 16) {
                    Robot.randomTarget = Util.randomPoint();
                    targetTurns = 0;
                    if (towerPointer > 0) {
//                        resetExclusion();
//                        curTowerTarget = closestNonExcluded(Robot.rc.getLocation());
                        curTowerTarget = turnAlignedCheeseTower();
                        curObjective = Objective.CHEESE;
                    }
                }

                return Robot.randomTarget;
            }
            case RETURN -> {
                return Robot.lastRatKingSeen;
            }
            case BUILD_RAT_KING -> {
                int val = Robot.rc.readSharedArray(18);
                return new MapLocation((val >> 5) * 2, (val & 0x1F) * 2);
            }
        }

        return null;
    }

    static MapLocation getClosestSpawningTower(MapLocation from) throws GameActionException {
        boolean[] blocked = new boolean[CHEESE_BUFFER_SIZE];
        int numBlocked = 0, numLeft = RatKing.ratKingsAlive;

        for (int i=13; i<18; i++) {
            int loc = Robot.rc.readSharedArray(i);
            if (loc == 0x3FF) continue;

            MapLocation decode = Util.decodePosition(loc);
            if (towersSeen - numBlocked > numLeft) {    // try to block 2 towers if possible
                MapLocation closest = null, closest2 = null;
                int bestID = -1, bestID2 = -1;
                for (int j=CHEESE_BUFFER_SIZE-1; j>=0; j--) {
                    if (!blocked[j] && cheeseTowers[j] != null) {
                        if ((closest == null || closest.distanceSquaredTo(decode) > cheeseTowers[j].distanceSquaredTo(decode))) {
                            closest2 = closest;
                            bestID2 = bestID;

                            closest = cheeseTowers[j];
                            bestID = j;
                        } else if ((closest2 == null || closest2.distanceSquaredTo(decode) > cheeseTowers[j].distanceSquaredTo(decode))) {
                            closest2 = cheeseTowers[j];
                            bestID2 = j;
                        }
                    }
                }

                if (bestID != -1) {
                    blocked[bestID] = true;
                    numBlocked++;
                }

                if (bestID2 != -1) {
                    blocked[bestID2] = true;
                    numBlocked++;
                }
            } else {
                MapLocation closest = null;
                int bestID = -1;
                for (int j=CHEESE_BUFFER_SIZE-1; j>=0; j--) {
                    if (!blocked[j] && cheeseTowers[j] != null &&
                            (closest == null || closest.distanceSquaredTo(decode) > cheeseTowers[j].distanceSquaredTo(decode))) {
                        closest = cheeseTowers[j];
                        bestID = j;
                    }
                }

                if (bestID != -1) {
                    blocked[bestID] = true;
                    numBlocked++;
                }
            }

            numLeft--;
        }

        MapLocation closest = null;
        for (int j=CHEESE_BUFFER_SIZE-1; j>=0; j--) {
            if (!blocked[j] && cheeseTowers[j] != null &&
                    (closest == null || closest.distanceSquaredTo(from) > cheeseTowers[j].distanceSquaredTo(from))) {
                closest = cheeseTowers[j];
            }
        }

        if (closest == null) return cheeseTowers[0];
        return closest;
    }
}
