package WhitneyHouston;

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
    static int towersSeen = 0, rotTower = 0;

    static Objective curObjective;

    static int lastBFSuccess = -Constants.INF;
    static MapLocation lastBFTarget = null;


    // called in initTurn()
    static void updateObjective() throws GameActionException {
        if (curObjective == Objective.RETURN && Robot.rc.getRawCheese() == 0) {
            if (Robot.rc.readSharedArray(18) != 0x3FF) {
                curObjective = Objective.BUILD_RAT_KING;
                return;
            }

            Robot.randomTarget = Util.randomPoint();
            curObjective = Objective.EXPLORATION;
            if (towerPointer > 0) {
                curTowerTarget = turnAlignedCheeseTower();
                curObjective = Objective.CHEESE;
            }
            return;
        }

        if (Cache.enemyCacheSize > 0 && !blockedEnemy()) {
            curObjective = Objective.ATTACK_RAT;
        } else
            if (Robot.closeCat != null &&
                Robot.closeCat.location.distanceSquaredTo(Robot.rc.getLocation()) <= 16) {
            curObjective = Objective.DANGER;
        } else
            if (Robot.rc.getRawCheese() >= (Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 2) {
            curObjective = Objective.RETURN;
        } else if (curObjective == Objective.BUILD_RAT_KING && Robot.rc.readSharedArray(18) != 0x3FF) {
            curObjective = Objective.BUILD_RAT_KING;
        } else if (towersSeen > 0 && curObjective != Objective.EXPLORATION) {
            if (curObjective != Objective.CHEESE) curTowerTarget = turnAlignedCheeseTower();
            curObjective = Objective.CHEESE;
        } else {
            curObjective = Objective.EXPLORATION;
        }
    }

    static void recordCheeseTower(MapLocation ml) {
        for (int i=0; i<8; i++) {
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
                        if (Robot.rng.nextInt(0, 4) != 0) {
                            Robot.randomTarget = Util.randomPoint();
                            curObjective = Objective.EXPLORATION;
                            return Robot.randomTarget;
                        }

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
                return Util.nBehindCat(Robot.closeCat, 4);
            }
            case EXPLORATION -> {
                if (RobotPlayer.turnCount % ((Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 2) == 0
                        || Robot.rc.getLocation().distanceSquaredTo(Robot.randomTarget) <= 16) {
                    Robot.randomTarget = Util.randomPoint();
                    if (towerPointer > 0) {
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

    static MapLocation getNthClosestTower(MapLocation from, int n) {
        MapLocation[] tiers = new MapLocation[n];
        for (int i=CHEESE_BUFFER_SIZE-1; i>=0; i--) {
            MapLocation tower = cheeseTowers[i];
            if (tower == null) continue;

            for (int j=0; j<n; j++) {
                if (tiers[j] == null) {
                    tiers[j] = tower;
                    break;
                } else if (tiers[j].distanceSquaredTo(from) > tower.distanceSquaredTo(from)) {
                    MapLocation swap = tiers[j];
                    tiers[j] = tower;
                    tower = swap;
                }
            }
        }

        return tiers[n-1];
    }
}
