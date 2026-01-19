package LadyGaga;

import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;

public class TargetManager {
    static final int CHEESE_BUFFER_SIZE = 8;

    public enum Objective {
        EXPLORATION,
        CHEESE,
        RETURN,
        ATTACK_RAT,
        DANGER
    }

    static MapLocation[] cheeseTowers = new MapLocation[CHEESE_BUFFER_SIZE];
    static MapLocation curTowerTarget = null;
    static int towerPointer = 0;
    static int towersSeen = 0, rotTower = 0;

    static Objective curObjective;


    // called in initTurn()
    static void updateObjective() throws GameActionException {
        if (curObjective == Objective.RETURN && Robot.rc.getRawCheese() == 0) {
            curObjective = Objective.EXPLORATION;
            return;
        }


        if (Cache.enemyCacheSize > 0) {
            curObjective = Objective.ATTACK_RAT;
        } else
            if (Robot.lastSeenCat != null && Robot.catTurn >= Robot.rc.getRoundNum() - 3 &&
                Robot.lastSeenCat.location.distanceSquaredTo(Robot.rc.getLocation()) <= 16) {
            curObjective = Objective.DANGER;
        } else
            if (Robot.rc.getRawCheese() >= (Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 4) {
            curObjective = Objective.RETURN;
        } else if (towerPointer > 0 && curObjective != Objective.EXPLORATION) {
            curTowerTarget = closestCheeseTower(Robot.rc.getLocation());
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
            case ATTACK_RAT -> {
                if (Robot.closestSensedEnemy != null) return Robot.closestSensedEnemy.location;
                else return Cache.closestEnemy();
            }
            case CHEESE -> {
                MapLocation closestTower = closestCheeseTower(Robot.rc.getLocation());

                if (Robot.closestCheese != null) {
                    return Robot.closestCheese;
                } else if (Robot.rc.getLocation().distanceSquaredTo(closestTower) <= 16) {
                    return Util.addMultipleDir(
                            closestTower,
                            Constants.directions[Robot.rng.nextInt(0, 8)],
                            2
                    );
                } else return closestTower;
            }
            case DANGER -> {
                return Util.nBehindCat(Robot.lastSeenCat, 4);
            }
            case EXPLORATION -> {
                if (RobotPlayer.turnCount % ((Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 2) == 0
                        || Robot.rc.getLocation().distanceSquaredTo(Robot.randomTarget) <= 16) {
                    Robot.randomTarget = Util.randomPoint();
                    if (towerPointer > 0 && Robot.rng.nextInt(0, 2) == 0) curObjective = Objective.CHEESE;
                }

                return Robot.randomTarget;
            }
            case RETURN -> {
                return Robot.lastRatKingSeen;
            }
        }

        return null;
    }
}
