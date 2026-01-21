package TaylorSwift;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class TargetManager {
    static final int CHEESE_BUFFER_SIZE = 8;

    public enum Objective {
        EXPLORATION,
        CHEESE,
        RETURN,
        ATTACK_RAT,
        DANGER,
        RETREAT
    }

    static MapLocation[] cheeseTowers = new MapLocation[CHEESE_BUFFER_SIZE];
    static MapLocation curTowerTarget = null;
    static int towerPointer = 0;
    static int towersSeen = 0, rotTower = 0;
    static int blockTurn;

    static Objective curObjective;


    // called in initTurn()
    static void updateObjective() throws GameActionException {
        if (curObjective == Objective.RETURN && Robot.rc.getRawCheese() == 0) {
            Robot.randomTarget = Util.randomPoint();
            curObjective = Objective.EXPLORATION;
            if (towerPointer > 0) {
                curTowerTarget = turnAlignedCheeseTower();
                curObjective = Objective.CHEESE;
            }
            return;
        }


        boolean blockEnemy = blockedEnemy();
        if (blockEnemy) blockTurn = Robot.rc.getRoundNum();

        if (Cache.enemyCacheSize > 0 && Robot.rc.getRoundNum() > blockTurn + 3) {
            curObjective = Objective.ATTACK_RAT;
        } else
            if (Robot.closeCat != null &&
                Robot.closeCat.location.distanceSquaredTo(Robot.rc.getLocation()) <= 16) {
            curObjective = Objective.DANGER;
        } else
            if (Robot.rc.getRawCheese() >= (Robot.rc.getMapWidth() + Robot.rc.getMapHeight()) / 2) {
            curObjective = Objective.RETURN;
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

        Direction dir = Robot.rc.getLocation().directionTo(target);

        MapLocation l = Robot.rc.getLocation().add(dir);
        if (Robot.rc.onTheMap(l)
                && !(Robot.rc.canSenseLocation(l) && !Robot.rc.sensePassability(l))
                && Robot.directTiles[l.x][l.y] != -1) return false;

        l = Robot.rc.getLocation().add(dir.rotateRight());
        if (Robot.rc.onTheMap(l)
                && !(Robot.rc.canSenseLocation(l) && !Robot.rc.sensePassability(l))
                && Robot.directTiles[l.x][l.y] != -1) return false;

        l = Robot.rc.getLocation().add(dir.rotateLeft());
        if (Robot.rc.onTheMap(l)
                && !(Robot.rc.canSenseLocation(l) && !Robot.rc.sensePassability(l))
                && Robot.directTiles[l.x][l.y] != -1) return false;

        return true;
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
        }

        return null;
    }
}
