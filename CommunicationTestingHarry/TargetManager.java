package CommunicationTestingHarry;

import battlecode.common.GameActionException;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;

public class TargetManager {
    public enum Objective {
        EXPLORATION,
        CHEESE,
        RETURN,
        ATTACK_RAT,
        DANGER
    }

    static MapInfo[] cheeseTowers = new MapInfo[8];
    static MapLocation curTowerTarget = null;
    static int towerPointer = 0;
    static int towersSeen = 0;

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
//            if (Robot.lastSeenCat != null && Robot.catTurn < 8 &&
//                Robot.lastSeenCat.location.distanceSquaredTo(Robot.rc.getLocation()) <= 16) {
//            curObjective = Objective.DANGER;
//        } else
            if (Robot.rc.getRawCheese() >= (Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 4) {
            curObjective = Objective.RETURN;
        } else if (towerPointer > 0 && curObjective != Objective.EXPLORATION) {
            curTowerTarget = closestCheeseTower(Robot.rc.getLocation());
            curObjective = Objective.CHEESE;
        } else {
            curObjective = Objective.EXPLORATION;
        }
    }

    static void recordCheeseTower(MapInfo mi) {
        for (int i=0; i<8; i++) {
            if (mi.equals(cheeseTowers[(i+towerPointer) % 8])) return;
        }

        cheeseTowers[towerPointer++] = mi;
        towerPointer %= 8;
        towersSeen++;
    }

    static MapLocation closestCheeseTower(MapLocation from) throws GameActionException {
        int closest = -1, dist = Constants.INF;

        for (int i=0; i<8; i++) {
            if (cheeseTowers[i] == null) continue;
            int myDist = cheeseTowers[i].getMapLocation().distanceSquaredTo(from);
            if (myDist < dist) {
                closest = i;
                dist = myDist;
            }
        }

        return cheeseTowers[closest].getMapLocation();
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
                return Util.addMultipleDir(
                        Robot.rc.getLocation(),
                        Robot.lastSeenCat.location.directionTo(Robot.rc.getLocation()),
                        5
                );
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
