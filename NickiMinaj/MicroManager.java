package NickiMinaj;

import battlecode.common.*;

public class MicroManager {
    static RobotController rc;

    static void attackPlusBait(MapLocation roundTarget) throws GameActionException {
        rc.attack(roundTarget);

        Direction away = roundTarget.directionTo(rc.getLocation());
        if (rc.canMove(away)) rc.move(away);
        else if (rc.canMove(away.rotateLeft())) rc.move(away.rotateLeft());
        else if (rc.canMove(away.rotateRight())) rc.move(away.rotateRight());
    }

    static void tryAttackTrap() throws GameActionException {
        MapLocation roundTarget = Robot.roundTarget;
        rc = Robot.rc;
        MapLocation loc = rc.getLocation();

        if (!rc.canSenseLocation(roundTarget)) {
            if (rc.canTurn()) rc.turn(loc.directionTo(roundTarget));
            else return;
        }

        if (rc.canAttack(roundTarget)) {
            attackPlusBait(roundTarget);

            return;
        }

        if (rc.canAttack(loc.add(rc.getDirection()))) {
            attackPlusBait(loc.add(rc.getDirection()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateLeft()))) {
            attackPlusBait(loc.add(rc.getDirection().rotateLeft()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateRight()))) {
            attackPlusBait(loc.add(rc.getDirection().rotateRight()));
        }

        if ((Robot.rc.getRawCheese() < 30 && Robot.rc.getGlobalCheese() < 500)
                || Robot.rc.getRoundNum() - Robot.placeTrapTurn <= 2)
            return;

        RobotInfo[] nearEnemies = Robot.rc.senseNearbyRobots(-1, Robot.rc.getTeam().opponent());
        for (int i = nearEnemies.length-1; i>=0; i--) {
            RobotInfo info = nearEnemies[i];

            Direction dir = Robot.rc.getLocation().directionTo(info.location);
            for (int j=7; j>=0; j--) {
                if (Robot.rc.canPlaceRatTrap(info.location.add(dir))) {
                    Robot.rc.placeRatTrap(info.location.add(dir));
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    return;
                }

                dir = dir.rotateRight();
            }
        }
    }

    static void tryAttackCat() throws GameActionException {
        RobotInfo cat = Robot.lastSeenCat;
        rc = Robot.rc;
        MapLocation loc = rc.getLocation();

        if (!rc.canSenseLocation(cat.location)) {
            if (rc.canTurn()) rc.turn(loc.directionTo(cat.location));
            else return;
        } else if (!rc.canSenseRobotAtLocation(cat.location))
            return;

        if (rc.canAttack(loc.add(rc.getDirection()))) {
            attackPlusBait(loc.add(rc.getDirection()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateLeft()))) {
            attackPlusBait(loc.add(rc.getDirection().rotateLeft()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateRight()))) {
            attackPlusBait(loc.add(rc.getDirection().rotateRight()));
        }
    }

    static void tryBlockCat(boolean allowDirt) throws GameActionException {
        if (Robot.closestCat != null
                && Robot.rc.getLocation().distanceSquaredTo(Robot.closestCat.location) <= 25
                && Robot.rc.getRoundNum() - Robot.placeTrapTurn > 2) {
            Direction dir = Robot.closestCat.getLocation().directionTo(Robot.rc.getLocation());
            boolean placed = false;
            for (int i=7; i>=0; i--) {
                MapLocation target;
                switch (dir) {
                    case NORTH, EAST, NORTHEAST -> {
                        target = Robot.closestCat.location.add(dir).add(dir);
                    }
                    default -> {
                        target = Robot.closestCat.location.add(dir);
                    }
                }

                if (Robot.rc.canPlaceCatTrap(target)) {
                    Robot.rc.placeCatTrap(target);
                    placed = true;
                } else if (Robot.rc.canPlaceDirt(target) && allowDirt) {
                    Robot.rc.placeDirt(target);
                    placed = true;
                }

                if (placed) {
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    break;
                }

                dir = dir.rotateRight();
            }
        }
    }

    static void tryDirtFillup() throws GameActionException {
        if (Robot.rc.getDirt() > 5 || !Robot.rc.isActionReady()) return;

        Direction dir = Robot.rc.getDirection();
        MapLocation loc = Robot.rc.getLocation();
        if (Robot.rc.canRemoveDirt(loc.add(dir))) {
            Robot.rc.removeDirt(loc.add(dir));
        } else if (Robot.rc.canRemoveDirt(loc.add(dir.rotateRight()))) {
            Robot.rc.removeDirt(loc.add(dir.rotateRight()));
        } else if (Robot.rc.canRemoveDirt(loc.add(dir.rotateLeft()))) {
            Robot.rc.removeDirt(loc.add(dir.rotateLeft()));
        }
    }
}
